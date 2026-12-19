package com.pocketcode.app.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Locks the native registry to `src/languages.mjs` + the legacy `EXT`/`LG` maps. */
class LanguageRegistryTest {

    @Test
    fun registryMatchesLanguagesModule() {
        val expectedIds = listOf(
            "js", "ts", "jsx", "tsx", "py", "html", "css", "json", "md", "java", "kt",
            "c", "cpp", "cs", "rs", "go", "php", "sql", "yaml", "xml", "txt", "form",
        )
        assertEquals(expectedIds, Languages.ALL.map { it.id })
        assertEquals(22, Languages.ALL.size)

        assertEquals("JavaScript", Languages.get("js").name)
        assertEquals(listOf("js", "mjs", "cjs"), Languages.get("js").extensions)
        assertEquals("TypeScript", Languages.get("ts").name)
        assertEquals("C++", Languages.get("cpp").name)
        assertEquals("Swing Form", Languages.get("form").name)
        assertEquals(0xFF7F52FF, Languages.get("kt").iconColor)
        assertEquals("{}", Languages.get("json").iconLabel)
        assertEquals(listOf("psvm", "sout", "class", "fori", "ifn"), Languages.get("java").snippetPrefixes)
        assertEquals(listOf("build.gradle.kts", "settings.gradle.kts"), Languages.get("kt").projectFiles)
    }

    @Test
    fun everyLanguageMapsToALegacyKind() {
        for (language in Languages.ALL) {
            assertTrue(
                "missing legacy kind for ${language.id}",
                language.legacyKind in Languages.LEGACY_KIND_NAMES,
            )
            assertEquals(
                language.legacyKind,
                Languages.legacyKindForLanguage(language.id),
            )
        }
        assertEquals(18, Languages.KEY_BAR_LANGUAGE_IDS.size)
        assertEquals(Languages.LEGACY_KIND_NAMES.keys.toList(), Languages.KEY_BAR_LANGUAGE_IDS)
        assertEquals("Plain text", Languages.legacyKindName("txt"))
        assertEquals("Plain text", Languages.legacyKindName("nope"))
    }

    @Test
    fun extensionMapResolvesCaseInsensitively() {
        assertEquals("js", Languages.languageForExtension("js"))
        assertEquals("js", Languages.languageForExtension("JS"))
        assertEquals("js", Languages.languageForExtension(".mjs"))
        assertEquals("ts", Languages.languageForExtension("mts"))
        assertEquals("py", Languages.languageForExtension("pyw"))
        assertEquals("yaml", Languages.languageForExtension("YML"))
        assertEquals("xml", Languages.languageForExtension("svg"))
        assertEquals("form", Languages.languageForExtension("form.json"))
        assertEquals("txt", Languages.languageForExtension(""))
        assertEquals("txt", Languages.languageForExtension("unknown"))
    }

    @Test
    fun pathResolutionUsesLastExtension() {
        assertEquals("js", Languages.languageForPath("src/app.js"))
        assertEquals("js", Languages.languageForPath("C:\\work\\APP.MJS"))
        assertEquals("ts", Languages.languageForPath("a.ts"))
        assertEquals("html", Languages.languageForPath("index.HTM"))
        assertEquals("md", Languages.languageForPath("docs/README.markdown"))
        assertEquals("txt", Languages.languageForPath("README"))
        assertEquals("txt", Languages.languageForPath("foo."))
        assertEquals("txt", Languages.languageForPath(".gitignore"))
        assertEquals("txt", Languages.languageForPath(""))
        assertEquals("txt", Languages.languageForPath(null))
        assertEquals("form", Languages.languageForPath("layout.form.json"))
        assertTrue(Languages.isFormFile("A.FORM.JSON"))
        assertFalse(Languages.isFormFile("layout.json"))
    }

    @Test
    fun legacyExtMapMatchesAppJs() {
        assertEquals(28, Languages.LEGACY_EXT_MAP.size)
        for ((ext, kind) in Languages.LEGACY_EXT_MAP) {
            assertEquals(
                "legacy kind for .$ext",
                kind,
                Languages.legacyKindForPath("dir/file.$ext"),
            )
            assertEquals(
                "registry kind for .$ext",
                kind,
                Languages.legacyKindForLanguage(Languages.languageForPath("dir/file.$ext")),
            )
        }
        assertEquals("form", Languages.legacyKindForPath("x.form.json"))
        assertEquals("txt", Languages.legacyKindForPath("x.txt"))
        assertEquals("txt", Languages.legacyKindForPath("x.mts"))
        assertEquals("txt", Languages.legacyKindForPath(null))
    }

    @Test
    fun capabilitiesMatchRegistry() {
        assertTrue(Languages.isRunnable("js"))
        assertTrue(Languages.isRunnable("jsx"))
        assertTrue(Languages.isRunnable("html"))
        assertFalse(Languages.isRunnable("ts"))
        assertFalse(Languages.isRunnable("py"))

        assertTrue(Languages.hasFormat("py"))
        assertTrue(Languages.hasFormat("ts"))
        assertFalse(Languages.hasFormat("form"))
        assertFalse(Languages.hasFormat("txt"))

        val form = Languages.get("form")
        assertTrue(form.canEdit)
        assertTrue(form.canAnalyze)
        assertFalse(form.canRun)
        assertFalse(form.canFormat)

        val txt = Languages.get("txt")
        assertTrue(txt.canEdit)
        assertFalse(txt.canAnalyze)
        assertFalse(txt.canRun)
        assertFalse(txt.canFormat)
    }

    @Test
    fun highlightKindsFallBackToTxt() {
        assertEquals("js", Languages.highlightKindForLanguage("js"))
        assertEquals("js", Languages.highlightKindForLanguage("ts"))
        assertEquals("js", Languages.highlightKindForLanguage("tsx"))
        assertEquals("cpp", Languages.highlightKindForLanguage("c"))
        assertEquals("form", Languages.highlightKindForLanguage("form"))
        assertEquals("txt", Languages.highlightKindForLanguage("txt"))
        assertEquals("txt", Languages.highlightKindForLanguage("unknown"))
    }

    @Test
    fun commentTokensMatchLegacyBehaviour() {
        assertEquals("//", Languages.lineComment("js"))
        assertEquals("//", Languages.lineComment("php"))
        assertEquals("#", Languages.lineComment("py"))
        assertEquals("--", Languages.lineComment("sql"))
        assertEquals("#", Languages.lineComment("yaml"))
        assertNull(Languages.lineComment("html"))
        assertNull(Languages.lineComment("css"))
        assertNull(Languages.lineComment("txt"))

        assertEquals("<!--" to "-->", Languages.blockComment("html"))
        assertEquals("<!--" to "-->", Languages.blockComment("xml"))
        assertEquals("/*" to "*/", Languages.blockComment("css"))
        assertNull(Languages.blockComment("js"))
    }

    @Test
    fun lookupHelpersAreSafe() {
        assertEquals("txt", Languages.get("missing").id)
        assertNull(Languages.byIdOrNull(null))
        assertNull(Languages.byIdOrNull("missing"))
        assertNotNull(Languages.byIdOrNull("kt"))
        assertEquals(emptyList<String>(), Languages.snippetPrefixesForLanguage("json"))
        assertEquals(emptyList<String>(), Languages.snippetPrefixesForLanguage("missing"))
    }
}
