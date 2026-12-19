package com.pocketcode.app.data.projects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplatesTest {

    @Test
    fun allTemplatesHaveIdsAndFiles() {
        assertTrue(Templates.ALL.isNotEmpty())
        for (tpl in Templates.ALL) {
            assertNotNull("id for ${tpl.name}", tpl.id)
            assertNotNull("name for ${tpl.id}", tpl.name)
            assertNotNull("group for ${tpl.id}", tpl.group)
            assertNotNull("desc for ${tpl.id}", tpl.desc)
            assertNotNull("main for ${tpl.id}", tpl.main)
            assertNotNull("run for ${tpl.id}", tpl.run)
            assertTrue("files for ${tpl.id}", tpl.files.isNotEmpty())
            assertTrue("main file present for ${tpl.id}", tpl.files.containsKey(tpl.main))
        }
    }

    @Test
    fun templateLookupById() {
        val html = Templates.template("html")!!
        assertNotNull(html)
        assertEquals("HTML website", html.name)
        assertEquals("index.html", html.main)

        val py = Templates.template("python")!!
        assertNotNull(py)
        assertEquals("main.py", py.main)

        assertNull(Templates.template("nonexistent"))
    }

    @Test
    fun suggestedNameDefaults() {
        assertEquals("my-website", Templates.suggestedName("html"))
        assertEquals("my-python-app", Templates.suggestedName("python"))
        assertEquals("my-project", Templates.suggestedName("unknown"))
    }

    @Test
    fun htmlTemplateHasLinkedAssets() {
        val html = Templates.template("html")!!
        assertTrue(html.files["index.html"]!!.contains("<link rel=\"stylesheet\" href=\"css/style.css\">"))
        assertTrue(html.files["index.html"]!!.contains("<script src=\"js/script.js\"></script>"))
        assertTrue(html.files.containsKey("css/style.css"))
        assertTrue(html.files.containsKey("js/script.js"))
    }

    @Test
    fun javaTemplateHasMavenLayout() {
        val java = Templates.template("java")!!
        assertTrue(java.files.containsKey("pom.xml"))
        assertTrue(java.files.containsKey("src/main/java/com/example/Main.java"))
        assertTrue(java.files.containsKey("src/test/java/com/example/MainTest.java"))
        assertTrue(java.files["pom.xml"]!!.contains("maven.compiler.release>17</maven.compiler.release>"))
    }

    @Test
    fun kotlinTemplateHasGradle() {
        val kt = Templates.template("kotlin")!!
        assertTrue(kt.files.containsKey("build.gradle.kts"))
        assertTrue(kt.files.containsKey("settings.gradle.kts"))
        assertTrue(kt.files.containsKey("src/main/kotlin/com/example/Main.kt"))
        assertTrue(kt.files["build.gradle.kts"]!!.contains("kotlin(\"jvm\")"))
    }

    @Test
    fun rustTemplateHasCargo() {
        val rust = Templates.template("rust")!!
        assertTrue(rust.files.containsKey("Cargo.toml"))
        assertTrue(rust.files.containsKey("src/main.rs"))
    }

    @Test
    fun goTemplateHasGoMod() {
        val go = Templates.template("go")!!
        assertTrue(go.files.containsKey("go.mod"))
        assertTrue(go.files.containsKey("main.go"))
    }

    @Test
    fun cppTemplateHasMakefile() {
        val cpp = Templates.template("cpp")!!
        assertTrue(cpp.files.containsKey("main.cpp"))
        assertTrue(cpp.files.containsKey("Makefile"))
        assertTrue(cpp.files["Makefile"]!!.contains("\t\$(CXX)")) // tab-indented recipe
    }

    @Test
    fun readmeAddedWhenMissing() {
        val swing = Templates.template("swing")!!
        val files = Templates.filesFor(swing, "My Swing App")
        // Swing template already has README.md, so it should be preserved.
        assertTrue(files.containsKey("README.md"))
        assertTrue(files["README.md"]!!.contains("Java Swing GUI"))
    }

    @Test
    fun readmeGeneratedForTemplateWithoutReadme() {
        val text = Templates.template("text")!!
        assertFalse(text.files.containsKey("README.md"))
        val files = Templates.filesFor(text, "My Notes")
        assertTrue(files.containsKey("README.md"))
        val readme = files["README.md"]!!
        assertTrue(readme.startsWith("# My Notes"))
        assertTrue(readme.contains("A simple notes.txt file."))
        assertTrue(readme.contains("## Build and run"))
        assertTrue(readme.contains("Open notes.txt and start writing."))
    }

    @Test
    fun templateGroupsCovered() {
        val groups = Templates.ALL.map { it.group }.toSortedSet()
        assertTrue(groups.contains("Web"))
        assertTrue(groups.contains("Scripts"))
        assertTrue(groups.contains("JVM"))
        assertTrue(groups.contains("Compiled"))
        assertTrue(groups.contains("Data"))
    }

    @Test
    fun templateCountMatchesLegacy() {
        // 19 templates ported from src/templates.js
        assertEquals(19, Templates.ALL.size)
        assertEquals(
            listOf("html", "node", "typescript", "python", "php", "java", "swing", "kotlin",
                "c", "cpp", "csharp", "rust", "go", "sql", "markdown", "json", "yaml", "xml", "text"),
            Templates.ALL.map { it.id }
        )
    }
}
