package com.pocketcode.app.editor

/** Token categories produced by [LineTokenizer] (pure Kotlin, unit-testable). */
enum class TokenType {
    PLAIN, KEYWORD, STRING, NUMBER, COMMENT, FUNCTION, TYPE,
    TAG, ATTRIBUTE, OPERATOR, PROPERTY, HEADING, LINK, META, ANNOTATION,
}

data class Token(val start: Int, val end: Int, val type: TokenType)

/**
 * Sora editor color ids used by token spans. 0..66 are Sora's built-in ids;
 * 100+ are app-specific token colors defined in [PocketColorScheme].
 */
object TokenColorIds {
    const val TEXT_NORMAL = 5
    const val KEYWORD = 21
    const val COMMENT = 22
    const val OPERATOR = 23
    const val FUNCTION_NAME = 27
    const val HTML_TAG = 32
    const val ATTRIBUTE_NAME = 33
    const val ATTRIBUTE_VALUE = 34

    // Custom ids start at 256 (Sora's documented recommendation for custom
    // language colors, leaving built-in ids 0..66 untouched).
    const val STRING = 256
    const val NUMBER = 257
    const val TYPE = 258
    const val PROPERTY = 259
    const val HEADING = 260
    const val LINK = 261
    const val META = 262
    const val ANNOTATION = 263
    const val TAG = 264
}

/**
 * Line-oriented lexer that highlights the 18 legacy language kinds without
 * native libraries or regex-heavy whole-document passes. It is intentionally
 * lightweight: a multi-line state machine for comments/strings/fences, then a
 * single left-to-right pass per line.
 */
class LineTokenizer(private val kind: String) {
    private var blockComment = false
    private var htmlComment = false
    private var htmlCdata = false
    private var htmlInTag = false
    private var htmlQuote = '\u0000'
    private var pyTriple = '\u0000'
    private var mdFence = false
    private var cssDepth = 0

    fun tokenizeLine(line: String): List<Token> {
        val out = ArrayList<Token>()
        when (kind) {
            "txt" -> Unit
            "js" -> scanCLike(line, out, JS_KEYWORDS, JS_TYPES, emptySet(), emptySet(), hashComments = false, backtick = true)
            "java" -> scanCLike(line, out, JAVA_KEYWORDS, JAVA_TYPES, JAVA_DECL_TYPES, emptySet(), hashComments = false, backtick = false)
            "kt" -> scanCLike(line, out, KT_KEYWORDS, KT_TYPES, KT_DECL_TYPES, KT_DECL_FUNCS, hashComments = false, backtick = false)
            "cpp" -> scanCLike(line, out, CPP_KEYWORDS, CPP_TYPES, CPP_DECL_TYPES, emptySet(), hashComments = false, backtick = false)
            "cs" -> scanCLike(line, out, CS_KEYWORDS, CS_TYPES, CS_DECL_TYPES, emptySet(), hashComments = false, backtick = false)
            "rs" -> scanCLike(line, out, RS_KEYWORDS, RS_TYPES, RS_DECL_TYPES, RS_DECL_FUNCS, hashComments = false, backtick = false)
            "go" -> scanCLike(line, out, GO_KEYWORDS, GO_TYPES, GO_DECL_TYPES, emptySet(), hashComments = false, backtick = true)
            "php" -> scanCLike(line, out, PHP_KEYWORDS, PHP_TYPES, emptySet(), emptySet(), hashComments = true, backtick = false)
            "py" -> scanPython(line, out)
            "sql" -> scanSql(line, out)
            "json", "form" -> scanJson(line, out)
            "css" -> scanCss(line, out)
            "yaml" -> scanYaml(line, out)
            "html", "xml" -> scanMarkup(line, out)
            "md" -> scanMarkdown(line, out)
            else -> Unit
        }
        return out
    }

    // ---- shared helpers ----

    private fun emit(out: MutableList<Token>, start: Int, end: Int, type: TokenType) {
        if (end > start) out.add(Token(start, end, type))
    }

    private fun isIdentStart(c: Char): Boolean = c.isLetter() || c == '_'
    private fun isIdentPart(c: Char): Boolean = c.isLetterOrDigit() || c == '_'

    private fun identEnd(s: String, from: Int): Int {
        var i = from + 1
        while (i < s.length && isIdentPart(s[i])) i++
        return i
    }

    /** Reads a quoted literal starting at [start] (the quote char); returns exclusive end. */
    private fun quotedEnd(s: String, start: Int, quote: Char, doubledEscape: Boolean = false): Int {
        var i = start + 1
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                i += 2
                continue
            }
            if (c == quote) {
                if (doubledEscape && i + 1 < s.length && s[i + 1] == quote) {
                    i += 2
                    continue
                }
                return i + 1
            }
            i++
        }
        return s.length
    }

    private fun numberEnd(s: String, from: Int): Int {
        var i = from
        if (i < s.length && (s[i] == '-' || s[i] == '+')) i++
        if (i + 1 < s.length && s[i] == '0' && (s[i + 1] == 'x' || s[i + 1] == 'X' || s[i + 1] == 'b' || s[i + 1] == 'B')) {
            i += 2
            while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '_')) i++
            return i
        }
        while (i < s.length && (s[i].isDigit() || s[i] == '_')) i++
        if (i < s.length && s[i] == '.' && i + 1 < s.length && s[i + 1].isDigit()) {
            i++
            while (i < s.length && (s[i].isDigit() || s[i] == '_')) i++
        }
        if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
            var j = i + 1
            if (j < s.length && (s[j] == '+' || s[j] == '-')) j++
            if (j < s.length && s[j].isDigit()) {
                i = j
                while (i < s.length && s[i].isDigit()) i++
            }
        }
        // numeric suffixes / units (f, L, u, n, ll, etc.)
        while (i < s.length && (s[i].isLetter() || s[i] == '_') && i - from < 24) i++
        return i
    }

    private fun isOperator(c: Char): Boolean = c in "+-*/%=<>!&|^~?:"

    // ---- C-like (js, java, kt, cpp, cs, rs, go, php) ----

    private fun scanCLike(
        line: String,
        out: MutableList<Token>,
        keywords: Set<String>,
        types: Set<String>,
        declTypes: Set<String>,
        declFuncs: Set<String>,
        hashComments: Boolean,
        backtick: Boolean,
    ) {
        val len = line.length
        var i = 0
        if (blockComment) {
            val end = line.indexOf("*/")
            if (end < 0) {
                emit(out, 0, len, TokenType.COMMENT)
                return
            }
            emit(out, 0, end + 2, TokenType.COMMENT)
            blockComment = false
            i = end + 2
        }
        var decl: TokenType? = null
        while (i < len) {
            val c = line[i]
            if (c == ' ' || c == '\t' || c == '\r') {
                i++
                continue
            }
            if (c == '/' && i + 1 < len && line[i + 1] == '/') {
                emit(out, i, len, TokenType.COMMENT)
                break
            }
            if (hashComments && c == '#') {
                emit(out, i, len, TokenType.COMMENT)
                break
            }
            if (c == '/' && i + 1 < len && line[i + 1] == '*') {
                val end = line.indexOf("*/", i + 2)
                if (end < 0) {
                    emit(out, i, len, TokenType.COMMENT)
                    blockComment = true
                    break
                }
                emit(out, i, end + 2, TokenType.COMMENT)
                i = end + 2
                continue
            }
            if (c == '#' && kind == "cpp") {
                // Preprocessor directive
                val end = identEnd(line, i + 1).coerceAtMost(len)
                val directive = line.substring(i + 1, end)
                if (directive == "include" || directive == "import") {
                    emit(out, i, len, TokenType.META)
                    break
                }
                emit(out, i, end, TokenType.KEYWORD)
                i = end
                continue
            }
            if (c == '"' || c == '\'' || (backtick && c == '`')) {
                val end = quotedEnd(line, i, c)
                emit(out, i, end, TokenType.STRING)
                i = end
                decl = null
                continue
            }
            if (c.isDigit() || (c == '.' && i + 1 < len && line[i + 1].isDigit())) {
                val end = numberEnd(line, i)
                emit(out, i, end, TokenType.NUMBER)
                i = end
                decl = null
                continue
            }
            if (c == '@' && (kind == "java" || kind == "kt" || kind == "cs")) {
                val end = if (i + 1 < len && isIdentStart(line[i + 1])) identEnd(line, i + 1) else i + 1
                emit(out, i, end, TokenType.ANNOTATION)
                i = end
                continue
            }
            if (c == '$' && kind == "php" && i + 1 < len && isIdentStart(line[i + 1])) {
                val end = identEnd(line, i + 1)
                emit(out, i, end, TokenType.PROPERTY)
                i = end
                continue
            }
            if (isIdentStart(c)) {
                val end = identEnd(line, i)
                val word = line.substring(i, end)
                when {
                    word in LITERALS -> {
                        emit(out, i, end, TokenType.NUMBER)
                        decl = null
                    }
                    word in keywords -> {
                        emit(out, i, end, TokenType.KEYWORD)
                        decl = when {
                            word in declTypes -> TokenType.TYPE
                            word in declFuncs -> TokenType.FUNCTION
                            else -> null
                        }
                    }
                    word in types -> {
                        emit(out, i, end, TokenType.TYPE)
                        decl = null
                    }
                    decl != null -> {
                        emit(out, i, end, decl)
                        decl = null
                    }
                    else -> {
                        var k = end
                        while (k < len && (line[k] == ' ' || line[k] == '\t')) k++
                        if (k < len && line[k] == '(' && word !in CONTROL_NAMES) {
                            emit(out, i, end, TokenType.FUNCTION)
                        }
                    }
                }
                i = end
                continue
            }
            if (isOperator(c)) {
                var j = i + 1
                while (j < len && isOperator(line[j]) && (line[j] != '/' || (j + 1 < len && line[j + 1] != '/' && line[j + 1] != '*'))) j++
                // Do not swallow a trailing comment start.
                while (j > i + 1 && line[j - 1] == '/') j--
                emit(out, i, j, TokenType.OPERATOR)
                i = j
                continue
            }
            i++
        }
    }

    // ---- Python ----

    private fun scanPython(line: String, out: MutableList<Token>) {
        val len = line.length
        var i = 0
        while (i < len) {
            if (pyTriple != '\u0000') {
                val close = line.indexOf("$pyTriple$pyTriple$pyTriple", i)
                if (close < 0) {
                    emit(out, i, len, TokenType.STRING)
                    return
                }
                emit(out, i, close + 3, TokenType.STRING)
                pyTriple = '\u0000'
                i = close + 3
                continue
            }
            val c = line[i]
            if (c == ' ' || c == '\t' || c == '\r') {
                i++
                continue
            }
            if (c == '#') {
                emit(out, i, len, TokenType.COMMENT)
                break
            }
            if ((c == '"' || c == '\'') && i + 2 < len && line[i + 1] == c && line[i + 2] == c) {
                val close = line.indexOf("$c$c$c", i + 3)
                if (close < 0) {
                    emit(out, i, len, TokenType.STRING)
                    pyTriple = c
                    return
                }
                emit(out, i, close + 3, TokenType.STRING)
                i = close + 3
                continue
            }
            if (c == '"' || c == '\'') {
                val end = quotedEnd(line, i, c)
                emit(out, i, end, TokenType.STRING)
                i = end
                continue
            }
            if (c.isDigit()) {
                val end = numberEnd(line, i)
                emit(out, i, end, TokenType.NUMBER)
                i = end
                continue
            }
            if (c == '@' && i + 1 < len && isIdentStart(line[i + 1])) {
                val end = identEnd(line, i + 1)
                emit(out, i, end, TokenType.ANNOTATION)
                i = end
                continue
            }
            if (isIdentStart(c)) {
                val end = identEnd(line, i)
                val word = line.substring(i, end)
                if (word in PY_LITERALS) {
                    emit(out, i, end, TokenType.NUMBER)
                } else if (word in PY_KEYWORDS) {
                    emit(out, i, end, TokenType.KEYWORD)
                    if (word == "def" || word == "class") {
                        var k = end
                        while (k < len && line[k] == ' ') k++
                        if (k < len && isIdentStart(line[k])) {
                            val e2 = identEnd(line, k)
                            emit(out, k, e2, if (word == "def") TokenType.FUNCTION else TokenType.TYPE)
                            i = e2
                            continue
                        }
                    }
                } else {
                    var k = end
                    while (k < len && line[k] == ' ') k++
                    if (k < len && line[k] == '(') emit(out, i, end, TokenType.FUNCTION)
                }
                i = end
                continue
            }
            if (isOperator(c)) {
                var j = i + 1
                while (j < len && isOperator(line[j])) j++
                emit(out, i, j, TokenType.OPERATOR)
                i = j
                continue
            }
            i++
        }
    }

    // ---- SQL ----

    private fun scanSql(line: String, out: MutableList<Token>) {
        val len = line.length
        var i = 0
        if (blockComment) {
            val end = line.indexOf("*/")
            if (end < 0) {
                emit(out, 0, len, TokenType.COMMENT)
                return
            }
            emit(out, 0, end + 2, TokenType.COMMENT)
            blockComment = false
            i = end + 2
        }
        while (i < len) {
            val c = line[i]
            if (c == '-' && i + 1 < len && line[i + 1] == '-') {
                emit(out, i, len, TokenType.COMMENT)
                break
            }
            if (c == '/' && i + 1 < len && line[i + 1] == '*') {
                val end = line.indexOf("*/", i + 2)
                if (end < 0) {
                    emit(out, i, len, TokenType.COMMENT)
                    blockComment = true
                    break
                }
                emit(out, i, end + 2, TokenType.COMMENT)
                i = end + 2
                continue
            }
            if (c == '\'') {
                val end = quotedEnd(line, i, '\'', doubledEscape = true)
                emit(out, i, end, TokenType.STRING)
                i = end
                continue
            }
            if (c == '"') {
                val end = quotedEnd(line, i, '"', doubledEscape = true)
                emit(out, i, end, TokenType.STRING)
                i = end
                continue
            }
            if (c.isDigit()) {
                val end = numberEnd(line, i)
                emit(out, i, end, TokenType.NUMBER)
                i = end
                continue
            }
            if (isIdentStart(c)) {
                val end = identEnd(line, i)
                val word = line.substring(i, end)
                val upper = word.uppercase()
                if (upper in SQL_KEYWORDS) {
                    emit(out, i, end, TokenType.KEYWORD)
                } else {
                    var k = end
                    while (k < len && line[k] == ' ') k++
                    if (k < len && line[k] == '(') emit(out, i, end, TokenType.FUNCTION)
                }
                i = end
                continue
            }
            if (isOperator(c)) {
                var j = i + 1
                while (j < len && isOperator(line[j])) j++
                emit(out, i, j, TokenType.OPERATOR)
                i = j
                continue
            }
            i++
        }
    }

    // ---- JSON / Swing form ----

    private fun scanJson(line: String, out: MutableList<Token>) {
        val len = line.length
        var i = 0
        while (i < len) {
            val c = line[i]
            if (c == '/' && i + 1 < len && line[i + 1] == '/') {
                emit(out, i, len, TokenType.COMMENT)
                break
            }
            if (c == '"') {
                val end = quotedEnd(line, i, '"')
                var k = end
                while (k < len && (line[k] == ' ' || line[k] == '\t')) k++
                val type = if (k < len && line[k] == ':') TokenType.PROPERTY else TokenType.STRING
                emit(out, i, end, type)
                i = end
                continue
            }
            if (c.isDigit() || (c == '-' && i + 1 < len && line[i + 1].isDigit())) {
                val end = numberEnd(line, i)
                emit(out, i, end, TokenType.NUMBER)
                i = end
                continue
            }
            if (c.isLetter()) {
                val end = identEnd(line, i)
                val word = line.substring(i, end)
                if (word == "true" || word == "false" || word == "null") {
                    emit(out, i, end, TokenType.NUMBER)
                }
                i = end
                continue
            }
            i++
        }
    }

    // ---- CSS ----

    private fun scanCss(line: String, out: MutableList<Token>) {
        val len = line.length
        var i = 0
        if (blockComment) {
            val end = line.indexOf("*/")
            if (end < 0) {
                emit(out, 0, len, TokenType.COMMENT)
                return
            }
            emit(out, 0, end + 2, TokenType.COMMENT)
            blockComment = false
            i = end + 2
        }
        while (i < len) {
            val c = line[i]
            if (c == '/' && i + 1 < len && line[i + 1] == '*') {
                val end = line.indexOf("*/", i + 2)
                if (end < 0) {
                    emit(out, i, len, TokenType.COMMENT)
                    blockComment = true
                    break
                }
                emit(out, i, end + 2, TokenType.COMMENT)
                i = end + 2
                continue
            }
            if (c == '"' || c == '\'') {
                val end = quotedEnd(line, i, c)
                emit(out, i, end, TokenType.STRING)
                i = end
                continue
            }
            if (c == '{') {
                cssDepth++
                i++
                continue
            }
            if (c == '}') {
                if (cssDepth > 0) cssDepth--
                i++
                continue
            }
            if (c == '@' && i + 1 < len && isIdentStart(line[i + 1])) {
                val end = identEnd(line, i + 1)
                emit(out, i, end, TokenType.KEYWORD)
                i = end
                continue
            }
            if (c == '!' && line.regionMatches(i, "!important", 0, 10, ignoreCase = true)) {
                emit(out, i, i + 10, TokenType.KEYWORD)
                i += 10
                continue
            }
            if (c == '#') {
                var j = i + 1
                while (j < len && (line[j].isLetterOrDigit() || line[j] == '_')) j++
                if (j > i + 1 && line.substring(i + 1, j).all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                    emit(out, i, j, TokenType.NUMBER)
                    i = j
                    continue
                }
                i++
                continue
            }
            if (c.isDigit() || (c == '.' && i + 1 < len && line[i + 1].isDigit())) {
                val end = numberEnd(line, i)
                emit(out, i, end, TokenType.NUMBER)
                i = end
                continue
            }
            if (isIdentStart(c) || c == '-') {
                var j = i + 1
                while (j < len && (isIdentPart(line[j]) || line[j] == '-')) j++
                var k = j
                while (k < len && (line[k] == ' ' || line[k] == '\t')) k++
                if (k < len && line[k] == ':' && i + 1 < len && (isIdentStart(c) || c == '-')) {
                    emit(out, i, j, TokenType.PROPERTY)
                }
                i = j
                continue
            }
            i++
        }
    }

    // ---- YAML ----

    private fun scanYaml(line: String, out: MutableList<Token>) {
        val len = line.length
        var i = 0
        while (i < len && (line[i] == ' ' || line[i] == '\t')) i++
        if (i >= len) return
        if (line[i] == '#') {
            emit(out, i, len, TokenType.COMMENT)
            return
        }
        val trimmed = line.substring(i)
        if (trimmed == "---" || trimmed == "...") {
            emit(out, i, len, TokenType.KEYWORD)
            return
        }
        var start = i
        // List item marker
        if (line[start] == '-' && (start + 1 >= len || line[start + 1] == ' ' || line[start + 1] == '\t')) {
            emit(out, start, start + 1, TokenType.KEYWORD)
            start++
            while (start < len && (line[start] == ' ' || line[start] == '\t')) start++
        }
        val colon = line.indexOf(':', start)
        if (colon > start && (colon + 1 >= len || line[colon + 1] == ' ' || line[colon + 1] == '\t')) {
            val key = line.substring(start, colon)
            if ('#' !in key) {
                // A key may itself be quoted; strip quotes for the property range.
                var keyStart = start
                var keyEnd = colon
                while (keyEnd > keyStart && line[keyEnd - 1] == ' ') keyEnd--
                if (key.startsWith("\"") && key.endsWith("\"") && key.length >= 2) {
                    emit(out, keyStart, keyEnd, TokenType.STRING)
                } else {
                    emit(out, keyStart, keyEnd, TokenType.PROPERTY)
                }
                i = colon + 1
            }
        } else {
            i = start
        }
        while (i < len) {
            val c = line[i]
            if (c == ' ' || c == '\t') {
                i++
                continue
            }
            if (c == '#' && (i == 0 || line[i - 1].isWhitespace())) {
                emit(out, i, len, TokenType.COMMENT)
                break
            }
            if (c == '"' || c == '\'') {
                val end = quotedEnd(line, i, c)
                emit(out, i, end, TokenType.STRING)
                i = end
                continue
            }
            if (c.isDigit() || (c == '-' && i + 1 < len && line[i + 1].isDigit())) {
                val end = numberEnd(line, i)
                emit(out, i, end, TokenType.NUMBER)
                i = end
                continue
            }
            if ((c == '&' || c == '*' || c == '!') && i + 1 < len && (isIdentStart(line[i + 1]) || line[i + 1] == '!')) {
                val end = if (line[i + 1] == '!') i + 2 else identEnd(line, i + 1)
                emit(out, i, end, TokenType.KEYWORD)
                i = end
                continue
            }
            if ((c == '|' || c == '>') && (i + 1 >= len || line[i + 1] == ' ' || line[i + 1] == '-' || line[i + 1] == '+')) {
                emit(out, i, i + 1, TokenType.KEYWORD)
                i++
                continue
            }
            if (isIdentStart(c)) {
                val end = identEnd(line, i)
                val word = line.substring(i, end).lowercase()
                if (word in YAML_LITERALS) emit(out, i, end, TokenType.NUMBER)
                i = end
                continue
            }
            i++
        }
    }

    // ---- HTML / XML ----

    private fun scanMarkup(line: String, out: MutableList<Token>) {
        val len = line.length
        var i = 0
        while (i < len) {
            if (htmlComment) {
                val end = line.indexOf("-->", i)
                if (end < 0) {
                    emit(out, i, len, TokenType.COMMENT)
                    return
                }
                emit(out, i, end + 3, TokenType.COMMENT)
                htmlComment = false
                i = end + 3
                continue
            }
            if (htmlCdata) {
                val end = line.indexOf("]]>", i)
                if (end < 0) {
                    emit(out, i, len, TokenType.STRING)
                    return
                }
                emit(out, i, end + 3, TokenType.STRING)
                htmlCdata = false
                i = end + 3
                continue
            }
            if (htmlQuote != '\u0000') {
                val q = htmlQuote
                val end = quotedEnd(line, i, q)
                emit(out, i, end, TokenType.STRING)
                if (end >= len && (end == 0 || line[end - 1] != q)) {
                    // Unterminated on this line: continue on next line.
                    return
                }
                htmlQuote = '\u0000'
                i = end
                continue
            }
            if (htmlInTag) {
                val c = line[i]
                if (c == ' ' || c == '\t' || c == '\r') {
                    i++
                    continue
                }
                if (c == '>') {
                    emit(out, i, i + 1, TokenType.TAG)
                    htmlInTag = false
                    i++
                    continue
                }
                if (c == '/' && i + 1 < len && line[i + 1] == '>') {
                    emit(out, i, i + 2, TokenType.TAG)
                    htmlInTag = false
                    i += 2
                    continue
                }
                if (c == '=') {
                    emit(out, i, i + 1, TokenType.OPERATOR)
                    i++
                    continue
                }
                if (c == '"' || c == '\'') {
                    val end = quotedEnd(line, i, c)
                    emit(out, i, end, TokenType.STRING)
                    if (end >= len && line[end - 1] != c) {
                        htmlQuote = c
                        return
                    }
                    i = end
                    continue
                }
                if (c.isLetter() || c == '_' || c == '@') {
                    var j = i + 1
                    while (j < len && (isIdentPart(line[j]) || line[j] == '-' || line[j] == ':' || line[j] == '.')) j++
                    emit(out, i, j, TokenType.ATTRIBUTE)
                    i = j
                    continue
                }
                i++
                continue
            }
            val lt = line.indexOf('<', i)
            if (lt < 0) break
            if (line.startsWith("<!--", lt)) {
                emit(out, lt, lt + 4, TokenType.COMMENT)
                htmlComment = true
                i = lt + 4
                continue
            }
            if (line.startsWith("<![CDATA[", lt)) {
                emit(out, lt, lt + 9, TokenType.STRING)
                htmlCdata = true
                i = lt + 9
                continue
            }
            if (lt + 1 < len && line[lt + 1] == '!') {
                val end = line.indexOf('>', lt)
                if (end < 0) {
                    emit(out, lt, len, TokenType.META)
                    i = len
                } else {
                    emit(out, lt, end + 1, TokenType.META)
                    i = end + 1
                }
                continue
            }
            var j = lt + 1
            if (j < len && line[j] == '/') j++
            if (j < len && line[j].isLetter()) {
                val nameStart = j
                while (j < len && (line[j].isLetterOrDigit() || line[j] == '-' || line[j] == ':' || line[j] == '_')) j++
                emit(out, lt, j, if (line[lt + 1] == '/') TokenType.TAG else TokenType.TAG)
                htmlInTag = true
                i = j
                continue
            }
            i = lt + 1
        }
    }

    // ---- Markdown ----

    private fun scanMarkdown(line: String, out: MutableList<Token>) {
        val len = line.length
        var indent = 0
        while (indent < len && (line[indent] == ' ' || line[indent] == '\t')) indent++
        val trimmed = line.substring(indent)
        if (mdFence) {
            emit(out, 0, len, TokenType.STRING)
            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) mdFence = false
            return
        }
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            mdFence = true
            emit(out, indent, len, TokenType.STRING)
            return
        }
        if (trimmed.isEmpty()) return
        // Heading
        var hashes = 0
        while (hashes < trimmed.length && trimmed[hashes] == '#') hashes++
        if (hashes in 1..6 && (hashes == trimmed.length || trimmed[hashes] == ' ')) {
            emit(out, indent, len, TokenType.HEADING)
            return
        }
        // Horizontal rule
        if (trimmed.length >= 3 && trimmed.all { it == '-' || it == '*' || it == '_' || it == ' ' } &&
            trimmed.count { it == '-' || it == '*' || it == '_' } >= 3 && trimmed[0] != ' '
        ) {
            emit(out, indent, len, TokenType.KEYWORD)
            return
        }
        var pos = indent
        if (trimmed.startsWith(">")) {
            emit(out, pos, pos + 1, TokenType.KEYWORD)
            pos++
            while (pos < len && line[pos] == ' ') pos++
        } else if (trimmed.length >= 2 && (trimmed[0] == '-' || trimmed[0] == '*' || trimmed[0] == '+') && trimmed[1] == ' ') {
            emit(out, pos, pos + 1, TokenType.KEYWORD)
            pos += 2
        } else {
            var d = 0
            while (d < trimmed.length && trimmed[d].isDigit()) d++
            if (d in 1..9 && d + 1 < trimmed.length && (trimmed[d] == '.' || trimmed[d] == ')') && trimmed[d + 1] == ' ') {
                emit(out, pos, pos + d + 1, TokenType.KEYWORD)
                pos += d + 2
            }
        }
        var i = pos
        while (i < len) {
            val c = line[i]
            if (c == '`') {
                val end = line.indexOf('`', i + 1)
                if (end < 0) {
                    emit(out, i, len, TokenType.STRING)
                    break
                }
                emit(out, i, end + 1, TokenType.STRING)
                i = end + 1
                continue
            }
            if (c == '[' || (c == '!' && i + 1 < len && line[i + 1] == '[')) {
                val open = if (c == '!') i + 1 else i
                val mid = line.indexOf("](", open + 1)
                if (mid >= 0) {
                    val close = line.indexOf(')', mid + 2)
                    if (close >= 0) {
                        emit(out, i, close + 1, TokenType.LINK)
                        i = close + 1
                        continue
                    }
                }
            }
            i++
        }
    }

    companion object {
        private val LITERALS = setOf(
            "true", "false", "null", "nil", "undefined", "NaN", "Infinity",
        )
        private val CONTROL_NAMES = setOf("if", "for", "while", "switch", "catch", "return", "sizeof", "typeof")

        private val JS_KEYWORDS = setOf(
            "break", "case", "catch", "class", "const", "continue", "debugger", "default", "delete",
            "do", "else", "export", "extends", "finally", "for", "function", "if", "import", "in",
            "instanceof", "let", "new", "return", "super", "switch", "this", "throw", "try", "typeof",
            "var", "void", "while", "with", "yield", "async", "await", "of", "static", "get", "set",
            "interface", "type", "enum", "implements", "public", "private", "protected", "readonly",
            "as", "declare", "namespace", "abstract",
        )
        private val JS_TYPES = setOf(
            "String", "Number", "Boolean", "Object", "Array", "Promise", "Map", "Set", "Date", "RegExp", "Error", "any", "string", "number", "boolean", "void",
        )

        private val JAVA_KEYWORDS = setOf(
            "abstract", "assert", "break", "case", "catch", "class", "const", "continue", "default", "do",
            "else", "enum", "extends", "final", "finally", "for", "goto", "if", "implements", "import",
            "instanceof", "interface", "native", "new", "package", "private", "protected", "public",
            "return", "static", "strictfp", "super", "switch", "synchronized", "this", "throw", "throws",
            "transient", "try", "volatile", "while", "var", "record", "sealed", "permits", "yield",
        )
        private val JAVA_TYPES = setOf(
            "boolean", "byte", "char", "short", "int", "long", "float", "double", "void",
            "String", "Object", "Integer", "Long", "Double", "Float", "Boolean", "Character", "Byte", "Short",
            "List", "Map", "Set", "ArrayList", "HashMap", "HashSet", "LinkedList", "StringBuilder", "Scanner",
            "Exception", "RuntimeException", "Override", "Test",
        )
        private val JAVA_DECL_TYPES = setOf("class", "interface", "enum", "record")

        private val KT_KEYWORDS = setOf(
            "package", "import", "class", "interface", "object", "fun", "val", "var", "if", "else", "when",
            "for", "while", "do", "return", "break", "continue", "try", "catch", "finally", "throw", "is",
            "in", "as", "by", "constructor", "init", "this", "super", "override", "open", "abstract",
            "sealed", "data", "enum", "companion", "suspend", "inline", "lateinit", "const", "vararg",
            "private", "public", "protected", "internal", "typealias", "out", "reified", "operator",
            "infix", "tailrec", "external", "annotation", "crossinline", "noinline", "where",
        )
        private val KT_TYPES = setOf(
            "Int", "Long", "Short", "Byte", "Float", "Double", "Boolean", "Char", "String", "Unit", "Any",
            "Nothing", "List", "MutableList", "Map", "MutableMap", "Set", "MutableSet", "Array", "Pair", "Triple",
        )
        private val KT_DECL_TYPES = setOf("class", "interface", "object", "typealias")
        private val KT_DECL_FUNCS = setOf("fun")

        private val CPP_KEYWORDS = setOf(
            "alignas", "alignof", "and", "asm", "auto", "break", "case", "catch", "class", "const",
            "constexpr", "continue", "default", "delete", "do", "else", "enum", "explicit", "export",
            "extern", "for", "friend", "goto", "if", "inline", "mutable", "namespace", "new", "noexcept",
            "operator", "private", "protected", "public", "register", "return", "sizeof", "static",
            "struct", "switch", "template", "this", "throw", "try", "typedef", "typename", "union",
            "using", "virtual", "volatile", "while", "override", "final", "nullptr", "true", "false",
            "include", "define", "ifdef", "ifndef", "endif", "pragma",
        )
        private val CPP_TYPES = setOf(
            "bool", "char", "double", "float", "int", "long", "short", "signed", "unsigned", "void", "size_t",
            "string", "vector", "map", "set", "std", "unique_ptr", "shared_ptr", "int8_t", "int16_t", "int32_t", "int64_t",
            "uint8_t", "uint16_t", "uint32_t", "uint64_t",
        )
        private val CPP_DECL_TYPES = setOf("class", "struct", "enum", "union", "namespace")

        private val CS_KEYWORDS = setOf(
            "using", "namespace", "class", "struct", "interface", "public", "private", "protected", "internal",
            "static", "readonly", "const", "void", "new", "return", "if", "else", "for", "foreach", "while",
            "do", "switch", "case", "break", "continue", "try", "catch", "finally", "throw", "async", "await",
            "task", "task<>", "override", "virtual", "abstract", "sealed", "record", "get", "set", "in", "out",
            "ref", "params", "is", "as", "var", "lock", "yield", "this", "base",
        )
        private val CS_TYPES = setOf(
            "bool", "byte", "sbyte", "char", "decimal", "double", "float", "int", "uint", "long", "ulong",
            "short", "ushort", "string", "object", "var", "Task", "List", "Dictionary", "Exception", "Console",
        )
        private val CS_DECL_TYPES = setOf("class", "struct", "interface", "enum", "record")

        private val RS_KEYWORDS = setOf(
            "as", "break", "const", "continue", "crate", "else", "enum", "extern", "fn", "for", "if", "impl",
            "in", "let", "loop", "match", "mod", "move", "mut", "pub", "ref", "return", "self", "Self", "static",
            "struct", "super", "trait", "type", "unsafe", "use", "where", "while", "async", "await", "dyn",
        )
        private val RS_TYPES = setOf(
            "i8", "i16", "i32", "i64", "i128", "isize", "u8", "u16", "u32", "u64", "u128", "usize", "f32", "f64",
            "bool", "char", "str", "String", "Vec", "Option", "Result", "Box", "HashMap", "Some", "None", "Ok", "Err",
        )
        private val RS_DECL_TYPES = setOf("struct", "enum", "trait", "type")
        private val RS_DECL_FUNCS = setOf("fn")

        private val GO_KEYWORDS = setOf(
            "break", "default", "func", "interface", "select", "case", "defer", "go", "map", "struct", "chan",
            "else", "goto", "package", "switch", "const", "fallthrough", "if", "range", "type", "continue",
            "for", "import", "return", "var",
        )
        private val GO_TYPES = setOf(
            "bool", "byte", "complex64", "complex128", "error", "float32", "float64", "int", "int8", "int16",
            "int32", "int64", "rune", "string", "uint", "uint8", "uint16", "uint32", "uint64", "uintptr", "any",
        )
        private val GO_DECL_TYPES = setOf("type")

        private val PHP_KEYWORDS = setOf(
            "abstract", "and", "array", "as", "break", "callable", "case", "catch", "class", "clone", "const",
            "continue", "declare", "default", "do", "echo", "else", "elseif", "empty", "enddeclare", "endfor",
            "endforeach", "endif", "endswitch", "endwhile", "enum", "eval", "exit", "extends", "final", "finally",
            "fn", "for", "foreach", "function", "global", "goto", "if", "implements", "include", "include_once",
            "instanceof", "insteadof", "interface", "isset", "list", "match", "namespace", "new", "or", "print",
            "private", "protected", "public", "readonly", "require", "require_once", "return", "static", "switch",
            "throw", "trait", "try", "unset", "use", "var", "while", "xor", "yield",
        )
        private val PHP_TYPES = setOf("int", "float", "string", "bool", "array", "object", "mixed", "void", "self", "parent", "static")

        private val PY_KEYWORDS = setOf(
            "and", "as", "assert", "async", "await", "break", "class", "continue", "def", "del", "elif", "else",
            "except", "finally", "for", "from", "global", "if", "import", "in", "is", "lambda", "nonlocal", "not",
            "or", "pass", "raise", "return", "try", "while", "with", "yield", "match", "case",
        )
        private val PY_LITERALS = setOf("True", "False", "None")

        private val SQL_KEYWORDS = setOf(
            "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE", "CREATE", "TABLE",
            "ALTER", "DROP", "INDEX", "JOIN", "INNER", "LEFT", "RIGHT", "OUTER", "FULL", "ON", "GROUP", "BY",
            "ORDER", "LIMIT", "OFFSET", "AS", "AND", "OR", "NOT", "NULL", "IS", "IN", "LIKE", "BETWEEN",
            "DISTINCT", "UNION", "ALL", "CASE", "WHEN", "THEN", "ELSE", "END", "PRIMARY", "KEY", "FOREIGN",
            "REFERENCES", "INT", "INTEGER", "VARCHAR", "TEXT", "DATE", "TIMESTAMP", "DEFAULT", "COUNT", "SUM",
            "AVG", "MIN", "MAX", "HAVING", "EXISTS", "TRUNCATE", "ADD", "COLUMN", "IF", "ASC", "DESC", "VIEW",
            "DATABASE", "TRUE", "FALSE", "AUTO_INCREMENT", "CONSTRAINT", "UNIQUE", "CHECK",
        )

        private val YAML_LITERALS = setOf("true", "false", "null", "yes", "no", "on", "off", "~")
    }
}
