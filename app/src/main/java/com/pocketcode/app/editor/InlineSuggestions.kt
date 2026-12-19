package com.pocketcode.app.editor

/**
 * Inline suggestions ported from `src/sug.mjs`: finish half-typed syntax using
 * regex rules per legacy language kind. Cursor placeholder `¦`, tabs and
 * newlines are expanded by [Abbreviations.expand].
 *
 * The pure [suggest] function is unit tested; [EditorController] applies the
 * returned replacement and shows a ghost hint with Tab-to-accept.
 */
object InlineSuggestions {
    data class Suggestion(
        /** First column to replace on the current line. */
        val from: Int,
        /** Column after the last replaced character (exclusive). */
        val to: Int,
        /** Replacement text after indentation expansion. */
        val text: String,
        /** Cursor offset inside [text]. */
        val cursorOffset: Int,
    )

    private const val B = "{\n\t\u00A6\n}"

    private val VOID_TAGS = setOf(
        "br", "img", "input", "meta", "link", "hr", "area", "base", "col",
        "embed", "source", "track", "wbr",
    )

    private val MOD = """(?:(?:public|private|protected|internal|static|final|abstract|virtual|override|async|inline|open|suspend|pub)\s+)*"""
    private val NOT = """(?!(?:return|new|else|throw|await|delete|using|case|yield|echo|print)\b)"""

    private class Rule(
        val kinds: Set<String>,
        val regex: Regex,
        val replacePrefix: Boolean,
        val handler: (MatchResult, String, String, String, String) -> String?,
    )

    private fun rule(
        kinds: String,
        pattern: String,
        replacePrefix: Boolean = false,
        ignoreCase: Boolean = false,
        handler: (MatchResult, String, String, String, String) -> String?,
    ) = Rule(
        kinds.split(' ').toSet(),
        Regex(pattern, if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()),
        replacePrefix,
        handler,
    )

    private fun fixed(kinds: String, pattern: String, replacement: String, replacePrefix: Boolean = false, ignoreCase: Boolean = false) =
        rule(kinds, pattern, replacePrefix, ignoreCase) { _, _, _, _, _ -> replacement }

    // ---- helpers (same semantics as sug.mjs) ----
    private fun sp(p: String): String = if (p.isNotEmpty() && p.last().isWhitespace()) "" else " "

    private fun op(p: String): Int = p.count { it == '(' } - p.count { it == ')' }

    private fun cb(p: String): String = ")".repeat(maxOf(op(p), 0))

    private val FIN_STOP = Regex("""[:,(\[{=<>+\-*/&|!%.]$|\b(and|or|not|in|is)$""")

    private fun fin(p: String): Boolean = !FIN_STOP.containsMatchIn(p)

    private fun ctl(p: String): String? {
        val o = op(p)
        return when {
            o > 0 -> cb(p) + " " + B
            o == 0 && p.endsWith(")") -> sp(p) + B
            else -> null
        }
    }

    private val DCL_END = Regex("""\)(\s*:\s*[\w<>?,.\[\]]+)?$""")

    private fun dcl(p: String): String? {
        val o = op(p)
        return when {
            o > 0 -> cb(p) + " " + B
            DCL_END.containsMatchIn(p) -> sp(p) + B
            else -> null
        }
    }

    private fun bl(p: String): String? = if (fin(p)) sp(p) + B else null

    private fun pb(p: String): String? {
        val o = op(p)
        return when {
            o > 0 -> cb(p) + ":\n\t\u00A6"
            fin(p) -> ":\n\t\u00A6"
            else -> null
        }
    }

    private val CL = "js java cs cpp php kt"

    private val CATCH_NAME = mapOf(
        "js" to "err",
        "java" to "Exception e",
        "cs" to "Exception ex",
        "cpp" to "const std::exception& e",
        "php" to "Exception \$e",
        "kt" to "e: Exception",
    )

    private val RULES: List<Rule> = listOf(
        rule("js java cs cpp php", """^for\s*\((?:(?:let|var|const|int|long|size_t|auto)\s+)?\$?(\w+)\s*=\s*\d+;?$""") { m, p, k, _, _ ->
            val v = (if (k == "php") "$" else "") + m.groupValues[1]
            (if (p.endsWith(";")) " " else "; ") + "$v < n; $v++) " + B
        },
        rule("js java cs cpp php", """^for\s*\($""") { _, _, k, _, _ ->
            val init = if (k == "php") "\$i = 0; \$i < \$n; \$i++" else (if (k == "js") "let" else "int") + " i = 0; i < n; i++"
            "$init) $B"
        },
        fixed("cs", """^foreach\s*\($""", "var item in items) $B"),
        fixed("php", """^foreach\s*\($""", "\$items as \$item) $B"),
        fixed("kt", """^for\s*\($""", "i in 0 until n) $B"),
        rule("kt", """^when\s*\(""") { _, p, _, _, _ -> cb(p) + " {\n\t\u00A6 ->\n\telse ->\n}" },
        rule(CL, """^(?:\}\s*)?(?:else\s+)?(?:if|while|switch|for|foreach|catch)\s*\(""") { _, p, _, _, _ -> ctl(p) },
        rule(CL, """^(?:\}\s*)?else$""") { _, p, _, _, _ -> sp(p) + B },
        rule(CL, """^try$""") { _, p, k, _, _ -> sp(p) + "{\n\t\u00A6\n} catch (" + CATCH_NAME[k] + ") {\n\t\n}" },
        rule(CL, """^(?:(?:export|default|public|private|protected|internal|abstract|final|sealed|open|static|partial|data)\s+)*(?:class|interface|enum|object|struct|namespace)\s+\w+(?:\s*(?:extends|implements|:)\s*[\w<>,.\s]+)?$""") { _, p, k, _, _ ->
            if (k == "kt" && p.startsWith("data")) null
            else sp(p) + (if (k == "cpp") "{\n\t\u00A6\n};" else B)
        },
        fixed("java", """^(?:public\s+)?static\s+void\s+main\($""", "String[] args) $B"),
        fixed("java", """^(?:public\s+)?static\s+void\s+main$""", "(String[] args) $B"),
        fixed("cs", """^(?:public\s+)?static\s+void\s+Main\($""", "string[] args) $B"),
        fixed("cpp", """^int\s+main\($""", ") {\n\t\u00A6\n\treturn 0;\n}"),
        rule("js", """^(?:export\s+)?(?:default\s+)?(?:async\s+)?function\b""") { _, p, _, _, _ ->
            if (Regex("""function\s*\*?\s*\w+$""").containsMatchIn(p)) "(\u00A6) {\n\t\n}" else dcl(p)
        },
        rule("js", """=>$""") { _, p, _, _, post -> sp(p) + B + post },
        rule("js", """^(?:const|let)\s+(\w+)\s*=\s*await\s+fetch\(""") { m, p, _, _, _ ->
            val t = ";\nconst data = await " + m.groupValues[1] + ".json();\u00A6"
            when {
                op(p) > 0 -> cb(p) + t
                p.endsWith(")") -> t
                else -> null
            }
        },
        fixed("js", """\.addEventListener\($""", "\"click\", () => {\n\t\u00A6\n});"),
        fixed("js", """^console\.$""", "log(\u00A6);"),
        fixed("js", """^console\.log\($""", "\u00A6);"),
        fixed("java", """^System\.$""", "out.println(\u00A6);"),
        fixed("java", """^System\.out\.println\($""", "\"\u00A6\");"),
        fixed("cs", """^Console\.$""", "WriteLine(\u00A6);"),
        fixed("cs", """^Console\.WriteLine\($""", "\"\u00A6\");"),
        fixed("cpp", """^(?:std::)?cout\s*<<$""", " \"\u00A6\" << std::endl;"),
        fixed("cpp", """^printf\($""", "\"\u00A6\\n\");"),
        fixed("php", """^echo$""", " \"\u00A6\";"),
        fixed("kt", """^println\($""", "\"\u00A6\")"),
        fixed("kt php", """^$MOD(?:fun|function)\s+\w+$""", "(\u00A6) $B"),
        rule("kt php", """^$MOD(?:fun|function)\s+\w*\s*\(""") { _, p, _, _, _ -> dcl(p) },
        rule("java cs cpp", """^$MOD$NOT[\w<>\[\]:*&?,.]+\s+\w+\s*\(""") { _, p, _, _, _ -> dcl(p) },
        fixed("py", """^(?:async\s+)?def\s+\w+$""", "(\u00A6):\n\t"),
        rule("py", """^(?:async\s+)?def\s+\w+\s*\(""") { _, p, _, _, _ ->
            val o = op(p)
            when {
                o > 0 -> cb(p) + ":\n\t\u00A6"
                Regex("""\)(\s*->\s*[\w\[\], .|]+)?$""").containsMatchIn(p) -> ":\n\t\u00A6"
                else -> null
            }
        },
        rule("py", """^class\s+\w+""") { _, p, _, _, _ -> pb(p) },
        rule("py", """^(?:if|elif|while)\s+\S""") { _, p, _, _, _ -> pb(p) },
        fixed("py", """^else$""", ":\n\t\u00A6"),
        fixed("py", """^for\s+\w+$""", " in range(\u00A6):\n\t"),
        fixed("py", """^for\s+[\w,\s]+\s+in$""", " \u00A6:\n\t"),
        rule("py", """^for\s+[\w,\s]+\s+in\s+\S""") { _, p, _, _, _ -> pb(p) },
        fixed("py", """^try$""", ":\n\t\u00A6\nexcept Exception as e:\n\tpass"),
        fixed("py", """^except$""", " Exception as e:\n\t\u00A6"),
        fixed("py", """^except\s+\w+(?:\s+as\s+\w+)?$""", ":\n\t\u00A6"),
        rule("py", """^with\s+\S""") { _, p, _, _, _ ->
            when {
                Regex("""\bas\s+\w+$""").containsMatchIn(p) -> ":\n\t\u00A6"
                op(p) > 0 -> cb(p) + " as f:\n\t\u00A6"
                p.endsWith(")") -> " as f:\n\t\u00A6"
                else -> null
            }
        },
        fixed("rs", """^(?:pub\s+)?(?:async\s+)?fn\s+\w+$""", "(\u00A6) $B"),
        rule("rs", """^(?:pub\s+)?(?:async\s+)?fn\s+\w+\s*[(<]""") { _, p, _, _, _ ->
            val o = op(p)
            when {
                o > 0 -> cb(p) + " " + B
                Regex("""\)(\s*->\s*[\w<>&:\[\]' ,()]+)?$""").containsMatchIn(p) -> sp(p) + B
                else -> null
            }
        },
        rule("rs", """^match\s+\S""") { _, p, _, _, _ -> if (fin(p)) sp(p) + "{\n\t\u00A6 => ,\n}" else null },
        rule("rs", """^(?:if|while)\s+\S""") { _, p, _, _, _ -> bl(p) },
        fixed("rs", """^for\s+\w+$""", " in \u00A6 {\n\t\n}"),
        fixed("rs", """^for\s+\w+\s+in$""", " \u00A6 {\n\t\n}"),
        rule("rs", """^for\s+\w+\s+in\s+\S""") { _, p, _, _, _ -> bl(p) },
        rule("rs", """^(?:pub\s+)?(?:struct|enum|trait)\s+\w+(?:<.*>)?$""") { _, p, _, _, _ -> sp(p) + B },
        rule("rs", """^impl\b.*\S$""") { _, p, _, _, _ -> bl(p) },
        rule("rs", """^(?:loop|else)$""") { _, p, _, _, _ -> sp(p) + B },
        fixed("rs", """^let\s+(?:mut\s+)?\w+\s*=\s*(?:Vec|String|HashMap)$""", "::new();"),
        fixed("rs", """^println!\($""", "\"\u00A6\");"),
        fixed("go", """^func\s+\w+$""", "(\u00A6) $B"),
        rule("go", """^func\b""") { _, p, _, _, _ ->
            val o = op(p)
            when {
                o > 0 -> cb(p) + " " + B
                Regex("""\)(\s+[\w*\[\].]+)?$""").containsMatchIn(p) -> sp(p) + B
                else -> null
            }
        },
        fixed("go", """^if err != nil$""", " {\n\treturn \u00A6err\n}"),
        rule("go", """^for\s+(\w+)\s*:=\s*0;?$""") { m, p, _, _, _ ->
            val v = m.groupValues[1]
            (if (p.endsWith(";")) " " else "; ") + "$v < n; $v++ " + B
        },
        rule("go", """^(?:if|for|switch)\s+\S""") { _, p, _, _, _ -> bl(p) },
        fixed("go", """^for$""", " \u00A6 {\n\t\n}"),
        rule("go", """^(?:\}\s*)?else$""") { _, p, _, _, _ -> sp(p) + B },
        rule("go", """^type\s+\w+\s+(?:struct|interface)$""") { _, p, _, _, _ -> sp(p) + B },
        fixed("go", """^fmt\.$""", "Println(\u00A6)"),
        fixed("go", """^fmt\.Println\($""", "\"\u00A6\")"),
        fixed("sql", """^select$""", " * FROM \u00A6table;", ignoreCase = true),
        fixed("sql", """^select\s+.+\bfrom\s+\w+$""", "\nWHERE \u00A6condition;", ignoreCase = true),
        fixed("sql", """^select\s+(?!.*\bfrom\b).*[\w*)]$""", "\nFROM \u00A6table;", ignoreCase = true),
        fixed("sql", """^from\s+\w+$""", "\nWHERE \u00A6condition;", ignoreCase = true),
        fixed("sql", """^insert\s+into\s+\w+$""", " (\u00A6columns)\nVALUES (values);", ignoreCase = true),
        fixed("sql", """^create\s+table\s+\w+$""", " (\n\tid INT PRIMARY KEY,\n\t\u00A6\n);", ignoreCase = true),
        fixed("sql", """^update\s+\w+$""", "\nSET \u00A6column = value\nWHERE condition;", ignoreCase = true),
        fixed("sql", """^delete\s+from\s+\w+$""", "\nWHERE \u00A6condition;", ignoreCase = true),
        fixed("yaml", """^(?:ports|volumes|steps|dependencies|args|command)\s*:$""", "\n\t- \u00A6"),
        fixed("yaml", """^(?:services|jobs|env|environment|with|on)\s*:$""", "\n\t\u00A6"),
        rule("html xml", """^<([A-Za-z][\w:-]*)(?:\s[^<>]*)?>$""") { m, p, k, _, _ ->
            if (p.endsWith("/>") || (k == "html" && m.groupValues[1].lowercase() in VOID_TAGS)) null
            else "\u00A6</" + m.groupValues[1] + ">"
        },
        rule("html", """^(?:div|span|h[1-6]|section|article|header|footer|nav|main|li|label|button|pre|code)$""", replacePrefix = true) { m, _, _, _, _ ->
            "<${m.value}>\u00A6</${m.value}>"
        },
        rule("html", """^([a-z][a-z0-9]*)?((?:[.#][\w-]+)+)$""", replacePrefix = true) { m, _, _, _, _ ->
            val id = Regex("""#([\w-]+)""").find(m.groupValues[2])?.groupValues?.get(1)
            val classes = Regex("""\.([\w-]+)""").findAll(m.groupValues[2]).map { it.groupValues[1] }.toList()
            val tag = m.groupValues[1].ifEmpty { "div" }
            val idPart = if (id != null) " id=\"$id\"" else ""
            val classPart = if (classes.isNotEmpty()) " class=\"${classes.joinToString(" ")}\"" else ""
            "<$tag$idPart$classPart>\u00A6</$tag>"
        },
        fixed("css", """^[^{};]+\{$""", "\n\t\u00A6\n}"),
        rule("css", """^[\w-]+:\s*[^;{}]+$""") { _, p, _, ind, _ -> if (ind.isNotEmpty() && fin(p)) ";" else null },
    )

    private val NEXT_LINE_BRACE = Regex("""^\s*\{""")
    private val ALLOWED_POST = Regex("""^[)\]}"'`]*$""")

    /**
     * Port of `sug()` for a single line.
     *
     * @param lineText full text of the cursor line (without newline)
     * @param cursorColumn cursor column in [lineText]
     * @param kind legacy language kind (`js`, `py`, ...)
     * @param nextLine text of the following line, or null when on the last line
     */
    fun suggest(lineText: String, cursorColumn: Int, kind: String, nextLine: String? = null): Suggestion? {
        val col = cursorColumn.coerceIn(0, lineText.length)
        val pre = lineText.substring(0, col)
        val post = lineText.substring(col)
        val p = pre.trim()
        if (p.length < 2) return null
        if (nextLine != null && NEXT_LINE_BRACE.containsMatchIn(nextLine)) return null
        val ind = pre.takeWhile { it.isWhitespace() }

        // 1) Abbreviation templates (only when the rest of the line is empty).
        if (post.isEmpty() && pre.endsWith(p)) {
            val key = if (kind == "sql") p.lowercase() else p
            val tpl = Abbreviations.template(kind, key)
            if (tpl != null) {
                val exp = Abbreviations.expand(tpl, kind, ind)
                return Suggestion(from = col - p.length, to = lineText.length, text = exp.text, cursorOffset = exp.cursor)
            }
        }

        if (!ALLOWED_POST.matches(post)) return null

        for (rule in RULES) {
            if (kind !in rule.kinds) continue
            val m = rule.regex.find(p) ?: continue
            val s = rule.handler(m, p, kind, ind, post) ?: continue
            val exp = Abbreviations.expand(s, kind, ind)
            val from = if (rule.replacePrefix) col - p.length else col
            return Suggestion(from = from, to = lineText.length, text = exp.text, cursorOffset = exp.cursor)
        }
        return null
    }
}
