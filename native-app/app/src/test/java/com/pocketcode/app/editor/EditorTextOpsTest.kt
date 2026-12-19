package com.pocketcode.app.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EditorTextOpsTest {

    private fun lines(vararg values: String): (Int) -> String = { i -> values.getOrElse(i) { "" } }

    @Test
    fun toggleLineCommentAddsAndRemovesPrefix() {
        val add = EditorTextOps.toggleComment(
            lineCount = 1, lineAt = lines("const a = 1;"),
            startLine = 0, endLine = 0, kind = "js", cursorLine = 0, cursorCol = 2,
        )
        assertNotNull(add)
        assertEquals("// const a = 1;", add!!.replacement)
        assertEquals(0, add.startLine)
        assertEquals(12, add.endCol)
        assertEquals(5, add.newCursorCol)

        val remove = EditorTextOps.toggleComment(
            lineCount = 1, lineAt = lines("// const a = 1;"),
            startLine = 0, endLine = 0, kind = "js", cursorLine = 0, cursorCol = 5,
        )
        assertEquals("const a = 1;", remove?.replacement)
        assertEquals(2, remove?.newCursorCol)
    }

    @Test
    fun toggleLineCommentKeepsBlankLinesAndIndentation() {
        val add = EditorTextOps.toggleComment(
            lineCount = 3, lineAt = lines("  a", "", "  b"),
            startLine = 0, endLine = 2, kind = "js", cursorLine = 1, cursorCol = 0,
        )
        assertEquals("  // a\n\n  // b", add?.replacement)
        assertEquals(0, add?.startLine)
        assertEquals(2, add?.endLine)
        assertEquals(3, add?.endCol) // endCol is the original last line length

        val remove = EditorTextOps.toggleComment(
            lineCount = 3, lineAt = lines("  // a", "", "  // b"),
            startLine = 0, endLine = 2, kind = "js", cursorLine = 0, cursorCol = 5,
        )
        assertEquals("  a\n\n  b", remove?.replacement)
        assertEquals(2, remove?.newCursorCol)
    }

    @Test
    fun toggleCommentUsesLanguageToken() {
        val py = EditorTextOps.toggleComment(1, lines("x = 1"), 0, 0, "py")
        assertEquals("# x = 1", py?.replacement)
        val sql = EditorTextOps.toggleComment(1, lines("SELECT 1"), 0, 0, "sql")
        assertEquals("-- SELECT 1", sql?.replacement)
        val none = EditorTextOps.toggleComment(1, lines("plain"), 0, 0, "txt")
        assertNull(none)
        val css = EditorTextOps.toggleComment(1, lines("color: red;"), 0, 0, "css")
        assertEquals("/* color: red; */", css?.replacement)
    }

    @Test
    fun toggleBlockCommentWrapsAndUnwrapsHtml() {
        val add = EditorTextOps.toggleComment(
            lineCount = 2, lineAt = lines("<div>", "</div>"),
            startLine = 0, endLine = 1, kind = "html",
        )
        assertEquals("<!-- <div> -->\n<!-- </div> -->", add?.replacement)

        val remove = EditorTextOps.toggleComment(
            lineCount = 2, lineAt = lines("<!-- <div> -->", "<!-- </div> -->"),
            startLine = 0, endLine = 1, kind = "html",
        )
        assertEquals("<div>\n</div>", remove?.replacement)
    }

    @Test
    fun toggleCommentHandlesEmptyInput() {
        assertNull(EditorTextOps.toggleComment(0, lines(), 0, 0, "js"))
        val blank = EditorTextOps.toggleComment(2, lines("", "  "), 0, 1, "js")
        assertNull(blank)
    }

    @Test
    fun moveLineUpSwapsWithPreviousLine() {
        val one = EditorTextOps.moveLineUp(3, lines("a", "b", "c"), 1, 1, 1)
        assertEquals("b\na", one?.replacement)
        assertEquals(0, one?.startLine)
        assertEquals(1, one?.endLine)
        assertEquals(1, one?.endCol)
        assertEquals(0, one?.newCursorLine)
        assertEquals(1, one?.newCursorCol)

        val block = EditorTextOps.moveLineUp(4, lines("a", "b", "c", "d"), 1, 2, 3)
        assertEquals("b\nc\na", block?.replacement)
        assertEquals(0, block?.startLine)
        assertEquals(2, block?.endLine)
        assertEquals(1, block?.endCol)
        assertEquals(0, block?.newCursorLine)

        assertNull(EditorTextOps.moveLineUp(1, lines("only"), 0, 0, 0))
        assertNull(EditorTextOps.moveLineUp(3, lines("a", "b", "c"), 0, 0, 0))
    }

    @Test
    fun moveLineDownSwapsWithNextLine() {
        val one = EditorTextOps.moveLineDown(3, lines("a", "b", "c"), 0, 0, 1)
        assertEquals("b\na", one?.replacement)
        assertEquals(0, one?.startLine)
        assertEquals(1, one?.endLine)
        assertEquals(1, one?.endCol)
        assertEquals(1, one?.newCursorLine)
        assertEquals(1, one?.newCursorCol)

        val block = EditorTextOps.moveLineDown(4, lines("a", "b", "c", "d"), 1, 2, 3)
        assertEquals("d\nb\nc", block?.replacement)
        assertEquals(1, block?.startLine)
        assertEquals(3, block?.endLine)
        assertEquals(1, block?.endCol)
        assertEquals(2, block?.newCursorLine)

        assertNull(EditorTextOps.moveLineDown(1, lines("only"), 0, 0, 0))
        assertNull(EditorTextOps.moveLineDown(3, lines("a", "b", "c"), 2, 2, 0))
    }

    @Test
    fun duplicateLineDownDuplicatesSelection() {
        val one = EditorTextOps.duplicateLineDown(2, lines("a", "b"), 0, 0, 1)
        assertEquals("\na", one?.replacement)
        assertEquals(0, one?.startLine)
        assertEquals(0, one?.endLine)
        assertEquals(1, one?.endCol)
        assertEquals(1, one?.newCursorLine)
        assertEquals(1, one?.newCursorCol)

        val block = EditorTextOps.duplicateLineDown(3, lines("a", "b", "c"), 0, 1, 2)
        assertEquals("\na\nb", block?.replacement)
        assertEquals(1, block?.startLine)
        assertEquals(1, block?.endLine)
        assertEquals(2, block?.newCursorLine)
        assertEquals(2, block?.newCursorCol)

        assertNull(EditorTextOps.duplicateLineDown(0, lines(), 0, 0, 0))
    }

    @Test
    fun textSearchFindAllLiteralAndRegex() {
        assertEquals(
            listOf(TextSearch.Match(0, 5), TextSearch.Match(6, 11)),
            TextSearch.findAll("Hello hello", "hello"),
        )
        assertEquals(
            listOf(TextSearch.Match(6, 11)),
            TextSearch.findAll("Hello hello", "hello", caseSensitive = true),
        )
        assertEquals(
            emptyList<TextSearch.Match>(),
            TextSearch.findAll("abc", "[", regex = true),
        )
        assertEquals(
            listOf(TextSearch.Match(1, 2), TextSearch.Match(3, 5), TextSearch.Match(6, 7)),
            TextSearch.findAll("a1b22c3", "\\d+", regex = true),
        )
        assertEquals(
            listOf(TextSearch.Match(1, 2)),
            TextSearch.findAll("abc", "b*", regex = true),
        )
        assertEquals(emptyList<TextSearch.Match>(), TextSearch.findAll("abc", "x*", regex = true))
        assertEquals(emptyList<TextSearch.Match>(), TextSearch.findAll("abc", ""))
    }

    @Test
    fun textSearchReplaceAllHandlesLiteralAndRegex() {
        assertEquals("a$1b", TextSearch.replaceAll("a.b", ".", "$1"))
        assertEquals("a<1>b", TextSearch.replaceAll("a1b", "(\\d)", "<$1>", regex = true))
        assertEquals("X-X", TextSearch.replaceAll("x-x", "x", "X", caseSensitive = true))
        assertEquals("A=A", TextSearch.replaceAll("A=a", "a", "A", caseSensitive = false))
        assertNull(TextSearch.replaceAll("abc", "", "x"))
        assertNull(TextSearch.replaceAll("abc", "[", "x", regex = true))
    }

    @Test
    fun textSearchReplaceFirstAndOffsets() {
        val match = TextSearch.findAll("one two one", "one").last()
        assertEquals("one two X", TextSearch.replaceFirst("one two one", match, "X"))

        val text = "ab\ncd\nef"
        assertEquals(0 to 0, TextSearch.offsetToLineCol(text, 0))
        assertEquals(0 to 2, TextSearch.offsetToLineCol(text, 2))
        assertEquals(1 to 0, TextSearch.offsetToLineCol(text, 3))
        assertEquals(1 to 2, TextSearch.offsetToLineCol(text, 5))
        assertEquals(2 to 0, TextSearch.offsetToLineCol(text, 6))
        assertEquals(2 to 2, TextSearch.offsetToLineCol(text, 8))
        assertEquals(2 to 2, TextSearch.offsetToLineCol(text, 999))
        assertEquals(0 to 0, TextSearch.offsetToLineCol(text, -5))
    }
}
