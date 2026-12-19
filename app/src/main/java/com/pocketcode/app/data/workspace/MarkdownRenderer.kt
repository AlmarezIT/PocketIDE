package com.pocketcode.app.data.workspace

/**
 * Pure-Kotlin markdown-to-HTML renderer.
 *
 * Handles the CommonMark subset used by README files and notes:
 * headings, emphasis (bold/italic), code spans, fenced code blocks,
 * links, lists (unordered/ordered), blockquotes, horizontal rules,
 * tables, and paragraphs.
 *
 * No external dependencies — fully unit testable on the JVM.
 */
object MarkdownRenderer {

    private val ATX_HEADING = Regex("^#{1,6}\\s+(.*)$")
    private val BOLD = Regex("\\*\\*(.+?)\\*\\*")
    private val ITALIC = Regex("\\*(.+?)\\*")
    private val CODE_SPAN = Regex("`([^`]+)`")
    private val FENCED_BLOCK_START = Regex("^```(\\w*)\\s*$")
    private val LINK = Regex("\\[([^\\]]+)\\]\\(([^\\)]+)\\)")
    private val UNORDERED_LIST = Regex("^[-*+]\\s+(.*)$")
    private val ORDERED_LIST = Regex("^\\d+\\.\\s+(.*)$")
    private val BLOCKQUOTE = Regex("^>\\s?(.*)$")
    private val HORIZONTAL_RULE = Regex("^[-*_]{3,}\\s*$")
    private val TABLE_SEPARATOR = Regex("^\\|?\\s*:?-+\\s*:?\\s*(\\|\\s*:?-+\\s*:?\\s*)*\\|?\\s*$")
    private val TABLE_ROW = Regex("^\\|(.+)\\|?$")

    /**
     * Render [markdown] to a complete HTML document.
     *
     * @param markdown the markdown source text
     * @return HTML string (full document with basic styling)
     */
    fun render(markdown: String): String {
        if (markdown.isBlank()) {
            return ""
        }
        val body = buildBlock(markdown.lines())
        return wrapHtml(body)
    }

    private fun buildBlock(lines: List<String>): String {
        val sb = StringBuilder()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            // Fenced code block
            val fence = FENCED_BLOCK_START.find(line)
            if (fence != null) {
                val lang = fence.groupValues[1]
                i++
                val codeLines = mutableListOf<String>()
                while (i < lines.size && lines[i] !="```") {
                    codeLines.add(lines[i])
                    i++
                }
                i++ // skip closing ```
                sb.append("<pre><code class=\"lang-$lang\">")
                sb.append(escapeHtml(codeLines.joinToString("\n")))
                sb.append("</code></pre>\n")
                continue
            }
            // Horizontal rule
            if (HORIZONTAL_RULE.find(line) != null) {
                sb.append("<hr>\n")
                i++
                continue
            }
            // Heading
            val heading = ATX_HEADING.find(line)
            if (heading != null) {
                val level = line.takeWhile { it == '#' }.length
                val text = inline(heading.groupValues[1])
                sb.append("<h$level>$text</h$level>\n")
                i++
                continue
            }
            // Blockquote
            val bq = BLOCKQUOTE.find(line)
            if (bq != null) {
                val bqLines = mutableListOf<String>()
                while (i < lines.size && BLOCKQUOTE.find(lines[i]) != null) {
                    bqLines.add(BLOCKQUOTE.find(lines[i])!!.groupValues[1])
                    i++
                }
                val inner = buildBlock(bqLines)
                sb.append("<blockquote>$inner</blockquote>\n")
                continue
            }
            // Table
            if (TABLE_ROW.find(line) != null && i + 1 < lines.size && TABLE_SEPARATOR.find(lines[i + 1]) != null) {
                val tableLines = mutableListOf<String>()
                while (i < lines.size && TABLE_ROW.find(lines[i]) != null) {
                    tableLines.add(lines[i])
                    i++
                }
                sb.append(buildTable(tableLines))
                continue
            }
            // Unordered list
            val ul = UNORDERED_LIST.find(line)
            if (ul != null) {
                val listItems = mutableListOf<String>()
                while (i < lines.size && UNORDERED_LIST.find(lines[i]) != null) {
                    listItems.add(UNORDERED_LIST.find(lines[i])!!.groupValues[1])
                    i++
                }
                sb.append("<ul>")
                for (item in listItems) {
                    sb.append("<li>${inline(item)}</li>")
                }
                sb.append("</ul>\n")
                continue
            }
            // Ordered list
            val ol = ORDERED_LIST.find(line)
            if (ol != null) {
                val listItems = mutableListOf<String>()
                while (i < lines.size && ORDERED_LIST.find(lines[i]) != null) {
                    listItems.add(ORDERED_LIST.find(lines[i])!!.groupValues[1])
                    i++
                }
                sb.append("<ol>")
                for (item in listItems) {
                    sb.append("<li>${inline(item)}</li>")
                }
                sb.append("</ol>\n")
                continue
            }
            // Blank line -> paragraph break
            if (line.isBlank()) {
                sb.append("\n")
                i++
                continue
            }
            // Paragraph (consume consecutive non-blank lines)
            val paraLines = mutableListOf<String>()
            while (i < lines.size && lines[i].isNotEmpty() &&
                ATX_HEADING.find(lines[i]) == null &&
                FENCED_BLOCK_START.find(lines[i]) == null &&
                HORIZONTAL_RULE.find(lines[i]) == null &&
                BLOCKQUOTE.find(lines[i]) == null &&
                UNORDERED_LIST.find(lines[i]) == null &&
                ORDERED_LIST.find(lines[i]) == null) {
                paraLines.add(lines[i])
                i++
            }
            if (paraLines.isNotEmpty()) {
                sb.append("<p>${inline(paraLines.joinToString(" "))}</p>\n")
            }
        }
        return sb.toString()
    }

    private fun buildTable(lines: List<String>): String {
        val sb = StringBuilder("<table>\n")
        var isHeader = true
        for (line in lines) {
            val row = TABLE_ROW.find(line) ?: continue
            val cells = row.groupValues[1].split("\\|".toRegex()).map { it.trim() }
            if (isHeader) {
                sb.append("  <tr>")
                for (cell in cells) {
                    sb.append("<th>${inline(cell)}</th>")
                }
                sb.append("</tr>\n")
                isHeader = false
            } else {
                sb.append("  <tr>")
                for (cell in cells) {
                    sb.append("<td>${inline(cell)}</td>")
                }
                sb.append("</tr>\n")
            }
        }
        sb.append("</table>\n")
        return sb.toString()
    }

    private fun inline(text: String): String {
        var result = text
        // Code spans first (protect content from other inline parsing)
        result = CODE_SPAN.replace(result) { "<code>${escapeHtml(it.groupValues[1])}</code>" }
        // Bold
        result = BOLD.replace(result) { "<strong>${it.groupValues[1]}</strong>" }
        // Italic
        result = ITALIC.replace(result) { "<em>${it.groupValues[1]}</em>" }
        // Links
        result = LINK.replace(result) { "<a href=\"${escapeHtml(it.groupValues[2])}\">${it.groupValues[1]}</a>" }
        return result
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    private fun wrapHtml(body: String): String {
        return """<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>
body {
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
  font-size: 16px;
  line-height: 1.6;
  color: #333;
  padding: 16px;
  background: #fff;
}
code {
  font-family: "SFMono-Regular", Consolas, "Liberation Mono", Menlo, monospace;
  font-size: 0.9em;
  background: #f6f8fa;
  padding: 0.2em 0.4em;
  border-radius: 3px;
}
pre {
  background: #f6f8fa;
  padding: 16px;
  border-radius: 6px;
  overflow: auto;
}
pre code {
  background: transparent;
  padding: 0;
}
a {
  color: #0366d6;
  text-decoration: none;
}
a:hover {
  text-decoration: underline;
}
h1, h2, h3, h4, h5, h6 {
  margin-top: 24px;
  margin-bottom: 16px;
  font-weight: 600;
}
h1 { font-size: 2em; border-bottom: 1px solid #eaecef; padding-bottom: 0.3em; }
h2 { font-size: 1.5em; border-bottom: 1px solid #eaecef; padding-bottom: 0.3em; }
h3 { font-size: 1.25em; }
h4 { font-size: 1em; }
h5 { font-size: 0.875em; }
h6 { font-size: 0.85em; color: #666; }
p {
  margin-top: 0;
  margin-bottom: 16px;
}
ul, ol {
  padding-left: 2em;
  margin-top: 0;
  margin-bottom: 16px;
}
li {
  margin-bottom: 0.25em;
}
blockquote {
  margin: 0;
  padding: 0 1em;
  color: #6a737d;
  border-left: 0.25em solid #dfe2e5;
}
table {
  border-collapse: collapse;
  width: 100%;
  margin-bottom: 16px;
}
table th {
  font-weight: 600;
  background: #f6f8fa;
  border: 1px solid #dfe2e5;
  padding: 6px 13px;
}
table td {
  border: 1px solid #dfe2e5;
  padding: 6px 13px;
}
table tr:nth-child(2n) {
  background: #f6f8fa;
}
hr {
  height: 0.25em;
  border: 0;
  margin: 24px 0;
  background-color: #eaecef;
}
img {
  max-width: 100%;
  box-sizing: border-box;
}
</style>
</head>
<body>
$body
</body>
</html>"""
    }
}
