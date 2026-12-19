package com.pocketcode.app.data.settings

import com.pocketcode.app.editor.Languages

/** Key-bar definition ported from the `K` table and `kbAria` in `src/app.js`. */
enum class KeyAction { INSERT, SHORTCUTS, TAB, UNDO, REDO, TOGGLE_COMMENT }

data class KeyDef(
    val label: String,
    val insert: String? = null,
    val cursorOffset: Int = 0,
    val action: KeyAction = KeyAction.INSERT,
)

object KeyBarConfig {
    val ALL: List<KeyDef> = listOf(
        KeyDef("\u26A1", action = KeyAction.SHORTCUTS),
        KeyDef("Tab", "  ", action = KeyAction.TAB),
        KeyDef("(", "()", 1),
        KeyDef(")", ")"),
        KeyDef("{", "{}", 1),
        KeyDef("}", "}"),
        KeyDef("[", "[]", 1),
        KeyDef("]", "]"),
        KeyDef("<", "<"),
        KeyDef(">", ">"),
        KeyDef("\"", "\"\"", 1),
        KeyDef("'", "''", 1),
        KeyDef(";", ";"),
        KeyDef("=", "="),
        KeyDef("/", "/"),
        KeyDef("//", action = KeyAction.TOGGLE_COMMENT),
        KeyDef("\u21B6", action = KeyAction.UNDO),
        KeyDef("\u21B7", action = KeyAction.REDO),
    )

    val ALL_LABELS: List<String> = ALL.map { it.label }

    /** Legacy `LG` keys, in the same order the web key-bar settings dropdown uses. */
    val KINDS: List<String> = Languages.KEY_BAR_LANGUAGE_IDS

    fun def(label: String): KeyDef? = ALL.firstOrNull { it.label == label }

    /** Port of `kbAria`. */
    fun aria(label: String): String = when (label) {
        "\u26A1" -> "Shortcuts"
        "\u21B6" -> "Undo"
        "\u21B7" -> "Redo"
        "//" -> "Toggle comment"
        "Tab" -> "Tab key"
        else -> "Insert $label"
    }

    /**
     * Port of `kbGet`: no override → all keys; otherwise keep the global order
     * and only the labels present in the override list.
     */
    fun visibleLabels(overrides: Map<String, List<String>>, kind: String): List<String> {
        val selected = overrides[kind] ?: return ALL_LABELS
        val set = selected.toSet()
        return ALL_LABELS.filter { it in set }
    }

    fun visibleKeys(overrides: Map<String, List<String>>, kind: String): List<KeyDef> =
        visibleLabels(overrides, kind).mapNotNull { def(it) }

    /**
     * Port of the `#kbchips` click handler: toggle a label for [kind], always
     * storing the result in global key order.
     */
    fun toggleKey(overrides: Map<String, List<String>>, kind: String, label: String): Map<String, List<String>> {
        if (label !in ALL_LABELS) return overrides
        val current = visibleLabels(overrides, kind)
        val next = if (label in current) current - label else current + label
        val ordered = ALL_LABELS.filter { it in next }
        return overrides + (kind to ordered)
    }

    /** Port of the reset button (`delete kbStore[kbLang]`). */
    fun resetKind(overrides: Map<String, List<String>>, kind: String): Map<String, List<String>> =
        overrides - kind
}
