package com.pocketcode.app.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Locks abbreviation tables and `expand()` to `src/snip.mjs`. */
class AbbreviationsTest {

    @Test
    fun aliasesShareTheSameTemplate() {
        assertEquals("console.log(\u00A6);", Abbreviations.template("js", "clg"))
        assertEquals(Abbreviations.template("js", "clg"), Abbreviations.template("js", "log"))
        assertEquals(Abbreviations.template("java", "psvm"), Abbreviations.template("java", "main"))
        assertEquals(Abbreviations.template("kt", "pl"), Abbreviations.template("kt", "sout"))
        assertEquals(Abbreviations.template("py", "main"), Abbreviations.template("py", "ifmain"))
        assertEquals(Abbreviations.template("html", "html5"), Abbreviations.template("html", "doc"))
        assertTrue(Abbreviations.hasAbbreviation("sql", "sel"))
        assertFalse(Abbreviations.hasAbbreviation("sql", "nope"))
        assertNull(Abbreviations.template("txt", "if"))
        assertNull(Abbreviations.template("missing", "if"))
    }

    @Test
    fun representativeTemplatesMatchLegacy() {
        assertEquals("if (\u00A6) {\n\t\n}", Abbreviations.template("js", "if"))
        assertEquals("if (\u00A6) {\n\t\n} else {\n\t\n}", Abbreviations.template("cs", "ife"))
        assertEquals("switch (\u00A6) {\n\tcase x:\n\t\tbreak;\n\tdefault:\n\t\tbreak;\n}", Abbreviations.template("php", "sw"))
        assertEquals("fun main() {\n\t\u00A6\n}", Abbreviations.template("kt", "main"))
        assertEquals("public static void main(String[] args) {\n\t\u00A6\n}", Abbreviations.template("java", "psvm"))
        assertEquals("SELECT * FROM \u00A6;", Abbreviations.template("sql", "sel"))
        assertEquals("{\n\t\"name\": \"\u00A6\",\n\t\"version\": \"1.0.0\",\n\t\"scripts\": {\n\t\t\"start\": \"\"\n\t}\n}", Abbreviations.template("json", "pkg"))
        assertEquals("```\n\u00A6\n```", Abbreviations.template("md", "code"))
        assertEquals("$\u00A6 = [];", Abbreviations.template("php", "arr"))
        assertEquals("<LinearLayout\n\tandroid:layout_width=\"match_parent\"", Abbreviations.template("xml", "ll")?.lineSequence()?.take(2)?.joinToString("\n"))
    }

    @Test
    fun templatesExistForEveryKeyBarKindTheyTarget() {
        // 16 kinds have snippet tables in snip.mjs (not ts/jsx/tsx/c/form/txt).
        assertEquals(16, Abbreviations.templatesByKind.size)
        for (kind in Abbreviations.templatesByKind.keys) {
            assertTrue(kind, kind in Languages.KEY_BAR_LANGUAGE_IDS)
        }
        for ((kind, aliases) in Abbreviations.templatesByKind) {
            assertTrue("$kind has no aliases", aliases.isNotEmpty())
            for ((alias, template) in aliases) {
                assertTrue("empty alias in $kind", alias.isNotEmpty())
                assertTrue("empty template for $kind/$alias", template.isNotEmpty())
            }
        }
    }

    @Test
    fun indentUnitMatchesLegacyU() {
        assertEquals("    ", Abbreviations.indentUnit("py"))
        assertEquals("    ", Abbreviations.indentUnit("java"))
        assertEquals("    ", Abbreviations.indentUnit("kt"))
        assertEquals("    ", Abbreviations.indentUnit("cs"))
        assertEquals("    ", Abbreviations.indentUnit("rs"))
        assertEquals("    ", Abbreviations.indentUnit("php"))
        assertEquals("    ", Abbreviations.indentUnit("cpp"))
        assertEquals("\t", Abbreviations.indentUnit("go"))
        assertEquals("  ", Abbreviations.indentUnit("js"))
        assertEquals("  ", Abbreviations.indentUnit("unknown"))
    }

    @Test
    fun expandPrefixesNewlinesAndTabs() {
        val expanded = Abbreviations.expand("a\n\tb\u00A6c", "py", "  ")
        assertEquals("a\n      bc", expanded.text)
        assertEquals(9, expanded.cursor)
    }

    @Test
    fun expandWithoutMarkerPutsCursorAtEnd() {
        val expanded = Abbreviations.expand("hello", "js", "")
        assertEquals("hello", expanded.text)
        assertEquals(5, expanded.cursor)
    }

    @Test
    fun expandOnlyRemovesTheFirstMarker() {
        val expanded = Abbreviations.expand("\u00A6\u00A6", "js", "")
        assertEquals("\u00A6", expanded.text)
        assertEquals(0, expanded.cursor)
    }

    @Test
    fun realTemplateExpandsWithCurrentIndent() {
        val template = Abbreviations.template("js", "if")!!
        val expanded = Abbreviations.expand(template, "js", "    ")
        assertEquals("if () {\n      \n    }", expanded.text)
        assertEquals(4, expanded.cursor)
    }
}
