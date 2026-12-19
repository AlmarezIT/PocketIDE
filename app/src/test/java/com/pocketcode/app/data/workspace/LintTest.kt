package com.pocketcode.app.data.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LintTest {

    private fun linesOf(kind: String, text: String): List<LintDiagnostic> = Lint.lint(kind, text)

    @Test
    fun unknownKindReturnsEmpty() {
        assertTrue(linesOf("txt", "anything").isEmpty())
        assertTrue(linesOf("foo", "bar").isEmpty())
    }

    // ------------------------------------------------------------------
    // JavaScript
    // ------------------------------------------------------------------

    @Test
    fun jsUnusedVariable() {
        val d = linesOf("js", "const x = 1;\nconsole.log(2);")
        assertEquals(1, d.count { it.message.startsWith("Unused variable") })
        assertEquals("Unused variable: x", d.first { it.message.startsWith("Unused variable") }.message)
        assertEquals(1, d.first { it.message.startsWith("Unused variable") }.line)
    }

    @Test
    fun jsUsedVariableIsNotUnused() {
        val d = linesOf("js", "const x = 1;\nconsole.log(x);")
        assertTrue(d.none { it.message.startsWith("Unused variable") })
    }

    @Test
    fun jsMissingSemicolon() {
        val d = linesOf("js", "let a = 1\nlet b = 2;")
        assertTrue(d.any { it.message == "Missing semicolon" && it.line == 1 })
    }

    @Test
    fun jsNoSemicolonAfterBlock() {
        // `if (...) {}` line ends with `}` so no semicolon warning.
        val d = linesOf("js", "if (x) {\n}\nlet y = 1")
        assertTrue(d.none { it.message == "Missing semicolon" && it.line == 1 })
        // line 3 `let y = 1` has no semicolon -> warning.
        assertTrue(d.any { it.message == "Missing semicolon" && it.line == 3 })
    }

    // ------------------------------------------------------------------
    // Python
    // ------------------------------------------------------------------

    @Test
    fun pyMissingColon() {
        val d = linesOf("py", "def foo\n    pass")
        assertTrue(d.any { it.message == "Missing colon (:)" && it.line == 1 && it.severity == LintSeverity.ERROR })
    }

    @Test
    fun pyInconsistentIndent() {
        val d = linesOf("py", "if x:\n    pass\n  more")
        // line 3 has indent 2, expected 4, 2%4 != 0 -> warning.
        assertTrue(d.any { it.message.contains("Inconsistent indentation") && it.line == 3 })
    }

    // ------------------------------------------------------------------
    // Java
    // ------------------------------------------------------------------

    @Test
    fun javaUnbalancedBraces() {
        val d = linesOf("java", "class Foo {\n    void bar() {\n    }\n")
        assertTrue(d.any { it.message.startsWith("Unbalanced braces") && it.severity == LintSeverity.ERROR })
    }

    @Test
    fun javaBalancedNoError() {
        val d = linesOf("java", "class Foo { void bar() {} }")
        assertTrue(d.none { it.message.startsWith("Unbalanced braces") })
    }

    // ------------------------------------------------------------------
    // HTML
    // ------------------------------------------------------------------

    @Test
    fun htmlUnclosedTag() {
        val d = linesOf("html", "<div><p>hi</div>")
        assertTrue(d.any { it.message.startsWith("Unclosed tag") })
    }

    @Test
    fun htmlUnexpectedClosing() {
        val d = linesOf("html", "<p></div>")
        assertTrue(d.any { it.message.startsWith("Unexpected closing tag") })
    }

    @Test
    fun htmlMissingAlt() {
        val d = linesOf("html", "<img src=\"x\">")
        assertTrue(d.any { it.message.startsWith("Missing alt attribute") })
    }

    @Test
    fun htmlImgWithAltNoWarning() {
        val d = linesOf("html", "<img src=\"x\" alt=\"y\">")
        assertTrue(d.none { it.message.startsWith("Missing alt attribute") })
    }

    // ------------------------------------------------------------------
    // CSS
    // ------------------------------------------------------------------

    @Test
    fun cssUnknownProperty() {
        val d = linesOf("css", ".card { frotz: 1px; }")
        assertTrue(d.any { it.message == "Unknown CSS property: frotz" })
    }

    @Test
    fun cssKnownPropertyOk() {
        val d = linesOf("css", ".card { color: red; }")
        assertTrue(d.none { it.message.startsWith("Unknown CSS property") })
    }

    @Test
    fun cssMissingSemicolon() {
        val d = linesOf("css", ".card { color: red\n}")
        assertTrue(d.any { it.message == "Missing semicolon" })
    }

    // ------------------------------------------------------------------
    // JSON
    // ------------------------------------------------------------------

    @Test
    fun jsonUnexpectedCloseBrace() {
        val d = linesOf("json", "{ } }")
        assertTrue(d.any { it.message == "Unexpected }" && it.severity == LintSeverity.ERROR })
    }

    @Test
    fun jsonBalancedOk() {
        val d = linesOf("json", "{\"a\": 1}")
        assertTrue(d.none { it.severity == LintSeverity.ERROR })
    }

    // ------------------------------------------------------------------
    // SQL
    // ------------------------------------------------------------------

    @Test
    fun sqlMissingSemicolon() {
        // A line that does not start with a keyword and lacks ';' gets a warning.
        val d = linesOf("sql", "from users where id = 1\n")
        assertTrue(d.any { it.message == "Consider ending with semicolon" })
    }

    @Test
    fun sqlSelectKeywordNoWarning() {
        val d = linesOf("sql", "SELECT id FROM users")
        assertTrue(d.none { it.message == "Consider ending with semicolon" })
    }

    // ------------------------------------------------------------------
    // Markdown
    // ------------------------------------------------------------------

    @Test
    fun mdEmptyLink() {
        val d = linesOf("md", "text [link]() more")
        assertTrue(d.any { it.message == "Empty link destination" })
    }

    @Test
    fun mdLinkWithDestOk() {
        val d = linesOf("md", "[link](https://example.com)")
        assertTrue(d.none { it.message == "Empty link destination" })
    }

    // ------------------------------------------------------------------
    // YAML
    // ------------------------------------------------------------------

    @Test
    fun yamlOddIndent() {
        val d = linesOf("yaml", "ports:\n  - x\n   - y")
        // line 3 indent 3, odd -> warning.
        assertTrue(d.any { it.message.contains("multiples of 2") && it.line == 3 })
    }

    @Test
    fun yamlEvenIndentOk() {
        val d = linesOf("yaml", "ports:\n  - x\n    - y")
        assertTrue(d.none { it.message.contains("multiples of 2") })
    }

    // ------------------------------------------------------------------
    // XML
    // ------------------------------------------------------------------

    @Test
    fun xmlUnclosedTag() {
        val d = linesOf("xml", "<item><name>x</item>")
        assertTrue(d.any { it.message.startsWith("Unclosed tag") })
    }

    // ------------------------------------------------------------------
    // Severity checks
    // ------------------------------------------------------------------

    @Test
    fun severitiesAreCorrect() {
        val d = linesOf("py", "def foo\n    pass")
        val colonErr = d.first { it.message == "Missing colon (:)" }
        assertEquals(LintSeverity.ERROR, colonErr.severity)
    }

    @Test
    fun resultsSortedByLineThenCol() {
        val d = linesOf("js", "const a = 1\nconst b = 2\n")
        val unused = d.filter { it.message.startsWith("Unused variable") }
        assertEquals(listOf(1, 2), unused.map { it.line })
    }
}
