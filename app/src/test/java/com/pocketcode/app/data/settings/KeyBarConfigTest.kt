package com.pocketcode.app.data.settings

import com.pocketcode.app.editor.Languages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyBarConfigTest {

    @Test
    fun allKeysMatchLegacyTableInOrder() {
        assertEquals(
            listOf(
                "\u26A1", "Tab", "(", ")", "{", "}", "[", "]", "<", ">",
                "\"", "'", ";", "=", "/", "//", "\u21B6", "\u21B7",
            ),
            KeyBarConfig.ALL_LABELS,
        )
        assertEquals(18, KeyBarConfig.ALL.size)
        assertEquals(KeyBarConfig.ALL_LABELS, KeyBarConfig.ALL.map { it.label })

        val openParen = KeyBarConfig.def("(")
        assertNotNull(openParen)
        assertEquals("()", openParen!!.insert)
        assertEquals(1, openParen.cursorOffset)
        assertEquals(KeyAction.INSERT, openParen.action)
        assertEquals("  ", KeyBarConfig.def("Tab")?.insert)
        assertEquals(KeyAction.TAB, KeyBarConfig.def("Tab")?.action)
        assertEquals(KeyAction.SHORTCUTS, KeyBarConfig.def("\u26A1")?.action)
        assertEquals(KeyAction.TOGGLE_COMMENT, KeyBarConfig.def("//")?.action)
        assertEquals(KeyAction.UNDO, KeyBarConfig.def("\u21B6")?.action)
        assertEquals(KeyAction.REDO, KeyBarConfig.def("\u21B7")?.action)
        assertEquals(")", KeyBarConfig.def(")")?.insert)
        assertNull(KeyBarConfig.def("???"))
    }

    @Test
    fun ariaLabelsMatchLegacy() {
        assertEquals("Shortcuts", KeyBarConfig.aria("\u26A1"))
        assertEquals("Undo", KeyBarConfig.aria("\u21B6"))
        assertEquals("Redo", KeyBarConfig.aria("\u21B7"))
        assertEquals("Toggle comment", KeyBarConfig.aria("//"))
        assertEquals("Tab key", KeyBarConfig.aria("Tab"))
        assertEquals("Insert (", KeyBarConfig.aria("("))
        assertEquals("Insert x", KeyBarConfig.aria("x"))
    }

    @Test
    fun kindsAreTheEighteenLegacyLanguages() {
        assertEquals(18, KeyBarConfig.KINDS.size)
        assertEquals(Languages.KEY_BAR_LANGUAGE_IDS, KeyBarConfig.KINDS)
        assertEquals("js", KeyBarConfig.KINDS.first())
        assertEquals("txt", KeyBarConfig.KINDS.last())
    }

    @Test
    fun visibleLabelsDefaultToAllAndRespectGlobalOrder() {
        val empty = emptyMap<String, List<String>>()
        assertEquals(KeyBarConfig.ALL_LABELS, KeyBarConfig.visibleLabels(empty, "js"))
        assertEquals(KeyBarConfig.ALL_LABELS, KeyBarConfig.visibleKeys(empty, "js").map { it.label })

        val overrides = mapOf("js" to listOf("//", "(", "Tab", "not-a-key"))
        assertEquals(listOf("Tab", "(", "//"), KeyBarConfig.visibleLabels(overrides, "js"))
        assertEquals(KeyBarConfig.ALL_LABELS, KeyBarConfig.visibleLabels(overrides, "py"))

        val keys = KeyBarConfig.visibleKeys(overrides, "js")
        assertEquals(listOf(KeyAction.TAB, KeyAction.INSERT, KeyAction.TOGGLE_COMMENT), keys.map { it.action })
    }

    @Test
    fun toggleKeyAddsRemovesAndKeepsGlobalOrder() {
        val all = KeyBarConfig.ALL_LABELS
        var overrides = emptyMap<String, List<String>>()

        // Default is all keys on; the first chip click hides that key (web behaviour).
        overrides = KeyBarConfig.toggleKey(overrides, "js", "//")
        assertEquals(all - "//", overrides["js"])

        overrides = KeyBarConfig.toggleKey(overrides, "js", "//")
        assertEquals(all, overrides["js"])

        overrides = KeyBarConfig.toggleKey(overrides, "js", "(")
        assertEquals(all - "(", overrides["js"])
        overrides = KeyBarConfig.toggleKey(overrides, "js", "(")
        assertEquals(all, overrides["js"])

        // Toggling is per-language and ignores unknown labels.
        overrides = KeyBarConfig.toggleKey(overrides, "py", "Tab")
        assertEquals(all - "Tab", overrides["py"])
        assertEquals(all, overrides["js"])
        overrides = KeyBarConfig.toggleKey(overrides, "py", "bogus")
        assertEquals(all - "Tab", overrides["py"])

        // Reset removes the override, so the language falls back to all keys.
        overrides = KeyBarConfig.resetKind(overrides, "js")
        assertTrue("js" !in overrides)
        assertEquals(all - "Tab", overrides["py"])
    }

    @Test
    fun togglingFromSubsetKeepsLegacyOrder() {
        var overrides = mapOf("js" to listOf("//", "(", "Tab"))
        overrides = KeyBarConfig.toggleKey(overrides, "js", "//")
        assertEquals(listOf("Tab", "("), overrides["js"])
        overrides = KeyBarConfig.toggleKey(overrides, "js", "//")
        assertEquals(listOf("Tab", "(", "//"), overrides["js"])
    }

    @Test
    fun toggleCanRemoveEveryKey() {
        var overrides = mapOf("txt" to listOf("Tab"))
        overrides = KeyBarConfig.toggleKey(overrides, "txt", "Tab")
        assertEquals(emptyList<String>(), overrides["txt"])
        assertEquals(emptyList<String>(), KeyBarConfig.visibleLabels(overrides, "txt"))
        assertTrue(KeyBarConfig.visibleKeys(overrides, "txt").isEmpty())

        overrides = KeyBarConfig.resetKind(overrides, "txt")
        assertEquals(KeyBarConfig.ALL_LABELS, KeyBarConfig.visibleLabels(overrides, "txt"))
    }
}
