package com.pocketcode.app.editor

/**
 * Pure line-based text operations behind keyboard shortcuts and toolbar
 * actions. Kept free of Sora types so they can be unit tested on the JVM.
 */
object EditorTextOps {
    /**
     * A replacement of the inclusive region between (startLine, startCol) and
     * (endLine, endColExclusive), plus the selection/caret afterwards.
     */
    data class LineEdit(
        val startLine: Int,
        val startCol: Int,
        val endLine: Int,
        val endCol: Int,
        val replacement: String,
        val newCursorLine: Int,
        val newCursorCol: Int,
    )

    private fun lineText(lineCount: Int, lineAt: (Int) -> String, line: Int): String =
        if (line in 0 until lineCount) lineAt(line) else ""

    // ---- toggle comment ----

    fun toggleComment(
        lineCount: Int,
        lineAt: (Int) -> String,
        startLine: Int,
        endLine: Int,
        kind: String,
        cursorLine: Int = startLine,
        cursorCol: Int = 0,
    ): LineEdit? {
        if (lineCount <= 0) return null
        val from = startLine.coerceIn(0, lineCount - 1)
        val to = endLine.coerceIn(from, lineCount - 1)
        val lines = (from..to).map { lineText(lineCount, lineAt, it) }
        val originalCursorText = lineText(lineCount, lineAt, cursorLine)
        val originalCursorCol = cursorCol.coerceIn(0, originalCursorText.length)

        val lineToken = Languages.lineComment(kind)
        val block = Languages.blockComment(kind)
        if (lineToken == null && block == null) return null

        val transformed: List<String> = when {
            lineToken != null -> toggleLineComments(lines, lineToken)
            block != null -> toggleBlockComments(lines, block.first, block.second)
            else -> return null
        }

        if (transformed == lines) return null
        val replacement = transformed.joinToString("\n")
        val relCursorLine = (cursorLine - from).coerceIn(0, transformed.size - 1)
        // Keep the cursor on the same line, shifted by the comment delta of that line.
        val delta = transformed[relCursorLine].length - lines[relCursorLine].length
        val newCursorCol = (originalCursorCol + delta).coerceIn(0, transformed[relCursorLine].length)
        return LineEdit(
            startLine = from,
            startCol = 0,
            endLine = to,
            endCol = lines.last().length,
            replacement = replacement,
            newCursorLine = cursorLine.coerceIn(from, to),
            newCursorCol = newCursorCol,
        )
    }

    private fun toggleLineComments(lines: List<String>, token: String): List<String> {
        val nonEmpty = lines.indices.filter { lines[it].isNotBlank() }
        if (nonEmpty.isEmpty()) return lines
        val allCommented = nonEmpty.all { i ->
            val t = lines[i].trimStart()
            t.startsWith(token) && (t.length == token.length || t[token.length] == ' ' || t[token.length] == '\t')
        }
        return lines.mapIndexed { i, line ->
            if (line.isBlank()) return@mapIndexed line
            val indentEnd = line.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) line.length else it }
            val indent = line.substring(0, indentEnd)
            val rest = line.substring(indentEnd)
            if (allCommented) {
                var after = rest.removePrefix(token)
                if (after.startsWith(" ")) after = after.substring(1)
                indent + after
            } else {
                "$indent$token $rest"
            }
        }
    }

    private fun toggleBlockComments(lines: List<String>, open: String, close: String): List<String> {
        val nonEmpty = lines.indices.filter { lines[it].isNotBlank() }
        if (nonEmpty.isEmpty()) return lines
        val allWrapped = nonEmpty.all { i ->
            val t = lines[i].trim()
            t.startsWith(open) && t.endsWith(close) && t.length >= open.length + close.length
        }
        return lines.mapIndexed { i, line ->
            if (line.isBlank()) return@mapIndexed line
            val indentEnd = line.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) line.length else it }
            val indent = line.substring(0, indentEnd)
            val rest = line.substring(indentEnd)
            if (allWrapped) {
                var inner = rest.removePrefix(open).removeSuffix(close)
                if (inner.startsWith(" ")) inner = inner.substring(1)
                if (inner.endsWith(" ")) inner = inner.dropLast(1)
                indent + inner
            } else {
                "$indent$open $rest $close"
            }
        }
    }

    // ---- move / duplicate lines ----

    fun moveLineUp(
        lineCount: Int,
        lineAt: (Int) -> String,
        startLine: Int,
        endLine: Int,
        cursorCol: Int,
    ): LineEdit? {
        if (lineCount <= 1) return null
        val from = startLine.coerceIn(0, lineCount - 1)
        val to = endLine.coerceIn(from, lineCount - 1)
        if (from == 0) return null
        val prev = lineText(lineCount, lineAt, from - 1)
        val block = (from..to).map { lineText(lineCount, lineAt, it) }
        val lastLen = lineText(lineCount, lineAt, to).length
        val replacement = (block + prev).joinToString("\n")
        return LineEdit(
            startLine = from - 1,
            startCol = 0,
            endLine = to,
            endCol = lastLen,
            replacement = replacement,
            newCursorLine = from - 1,
            newCursorCol = cursorCol,
        )
    }

    fun moveLineDown(
        lineCount: Int,
        lineAt: (Int) -> String,
        startLine: Int,
        endLine: Int,
        cursorCol: Int,
    ): LineEdit? {
        if (lineCount <= 1) return null
        val from = startLine.coerceIn(0, lineCount - 1)
        val to = endLine.coerceIn(from, lineCount - 1)
        if (to >= lineCount - 1) return null
        val next = lineText(lineCount, lineAt, to + 1)
        val block = (from..to).map { lineText(lineCount, lineAt, it) }
        val lastLen = lineText(lineCount, lineAt, to).length
        val replacement = (listOf(next) + block).joinToString("\n")
        return LineEdit(
            startLine = from,
            startCol = 0,
            endLine = to + 1,
            endCol = next.length,
            replacement = replacement,
            newCursorLine = from + 1,
            newCursorCol = cursorCol,
        )
    }

    fun duplicateLineDown(
        lineCount: Int,
        lineAt: (Int) -> String,
        startLine: Int,
        endLine: Int,
        cursorCol: Int,
    ): LineEdit? {
        if (lineCount <= 0) return null
        val from = startLine.coerceIn(0, lineCount - 1)
        val to = endLine.coerceIn(from, lineCount - 1)
        val block = (from..to).map { lineText(lineCount, lineAt, it) }.joinToString("\n")
        val lastLen = lineText(lineCount, lineAt, to).length
        return LineEdit(
            startLine = to,
            startCol = lastLen,
            endLine = to,
            endCol = lastLen,
            replacement = "\n" + block,
            newCursorLine = from + (to - from) + 1,
            newCursorCol = cursorCol,
        )
    }
}

/** Pure find / replace helpers used by the find-in-file bar. */
object TextSearch {
    data class Match(val start: Int, val end: Int)

    private fun pattern(query: String, caseSensitive: Boolean, regex: Boolean): Regex? {
        if (query.isEmpty()) return null
        val source = if (regex) query else Regex.escape(query)
        val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        return try {
            Regex(source, options)
        } catch (_: Exception) {
            null
        }
    }

    fun findAll(text: String, query: String, caseSensitive: Boolean = false, regex: Boolean = false): List<Match> {
        val re = pattern(query, caseSensitive, regex) ?: return emptyList()
        val result = ArrayList<Match>()
        var index = 0
        while (index <= text.length) {
            val m = re.find(text, index) ?: break
            if (m.value.isEmpty()) {
                // Avoid infinite loop on empty regex matches.
                if (m.range.first >= text.length) break
                index = m.range.first + 1
                continue
            }
            result.add(Match(m.range.first, m.range.last + 1))
            index = m.range.last + 1
        }
        return result
    }

    fun replaceAll(text: String, query: String, replacement: String, caseSensitive: Boolean = false, regex: Boolean = false): String? {
        if (query.isEmpty()) return null
        val re = pattern(query, caseSensitive, regex) ?: return null
        return try {
            if (regex) {
                re.replace(text, replacement)
            } else {
                // Literal replacement: treat `$` and `\` literally.
                val literal = Regex.escapeReplacement(replacement)
                re.replace(text, literal)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun replaceFirst(text: String, match: Match, replacement: String): String =
        text.substring(0, match.start) + replacement + text.substring(match.end)

    /** Converts a character offset to (line, column) for 0-based offsets. */
    fun offsetToLineCol(text: String, offset: Int): Pair<Int, Int> {
        val safe = offset.coerceIn(0, text.length)
        var line = 0
        var lineStart = 0
        for (i in 0 until safe) {
            if (text[i] == '\n') {
                line++
                lineStart = i + 1
            }
        }
        return line to (safe - lineStart)
    }
}
