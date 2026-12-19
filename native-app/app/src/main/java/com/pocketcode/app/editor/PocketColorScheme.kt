package com.pocketcode.app.editor

import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/**
 * Sora color scheme built from the web theme tokens (`www/index.html` CSS
 * variables). Two palettes exist: Darcula (dark, default) and IntelliJ Light.
 *
 * Note: [EditorColorScheme] calls `applyDefault()` from its constructor before
 * subclass fields are initialized, so this class does NOT override
 * `applyDefault()`. Initial colors are applied in [applyPalette] after
 * construction via [create].
 */
class PocketColorScheme(isDark: Boolean) : EditorColorScheme(isDark) {
    data class Palette(
        val isDark: Boolean,
        val remote: String,
        val editorBackground: Int,
        val panelBackground: Int,
        val panelAlt: Int,
        val border: Int,
        val foreground: Int,
        val dim: Int,
        val accent: Int,
        val lineNumber: Int,
        val gutter: Int,
        val currentLine: Int,
        val selection: Int,
        val matched: Int,
        val keyword: Int,
        val string: Int,
        val number: Int,
        val comment: Int,
        val function: Int,
        val tag: Int,
        val property: Int,
        val operator: Int,
        val heading: Int,
        val link: Int,
        val meta: Int,
        val annotation: Int,
        val type: Int,
        val danger: Int,
        val ok: Int,
    ) {
        companion object {
            /** IntelliJ Light tokens from www/index.html :root. */
            val LIGHT = Palette(
                isDark = false,
                remote = "light",
                editorBackground = 0xFFFFFFFF.toInt(),
                panelBackground = 0xFFF0F1F4.toInt(),
                panelAlt = 0xFFE4E6EC.toInt(),
                border = 0xFFD0D4DD.toInt(),
                foreground = 0xFF1A1D23.toInt(),
                dim = 0xFF6E7380.toInt(),
                accent = 0xFF3A6BFF.toInt(),
                lineNumber = 0xFF8A8FA6.toInt(),
                gutter = 0xFF8A8FA6.toInt(),
                currentLine = 0xFFE8EDF7.toInt(),
                selection = 0xFFD6E4FF.toInt(),
                matched = 0xFFB8D0FF.toInt(),
                keyword = 0xFF0044CC.toInt(),
                string = 0xFF0A7B1E.toInt(),
                number = 0xFF1A55E8.toInt(),
                comment = 0xFF8E8E96.toInt(),
                function = 0xFF005A8A.toInt(),
                tag = 0xFF0044CC.toInt(),
                property = 0xFF8B0A9E.toInt(),
                operator = 0xFF1A1D23.toInt(),
                heading = 0xFF0044CC.toInt(),
                link = 0xFF005A8A.toInt(),
                meta = 0xFF8B0A9E.toInt(),
                annotation = 0xFF8B0A9E.toInt(),
                type = 0xFF0A6E7A.toInt(),
                danger = 0xFFE04040.toInt(),
                ok = 0xFF2E8B40.toInt(),
            )

            /** Darcula tokens from :root[data-theme="dark"]. */
            val DARK = Palette(
                isDark = true,
                remote = "dark",
                editorBackground = 0xFF121318.toInt(),
                panelBackground = 0xFF20222B.toInt(),
                panelAlt = 0xFF272A34.toInt(),
                border = 0xFF343743.toInt(),
                foreground = 0xFFE4E6EB.toInt(),
                dim = 0xFF9DA0A8.toInt(),
                accent = 0xFF6C9CFF.toInt(),
                lineNumber = 0xFF7A7D8A.toInt(),
                gutter = 0xFF7A7D8A.toInt(),
                currentLine = 0xFF1D202B.toInt(),
                selection = 0xFF2C3350.toInt(),
                matched = 0xFF2D3A5E.toInt(),
                keyword = 0xFF8AB4FF.toInt(),
                string = 0xFF7FC960.toInt(),
                number = 0xFF44C8FF.toInt(),
                comment = 0xFF8B8F9A.toInt(),
                function = 0xFF7CC8FF.toInt(),
                tag = 0xFF9BB8FF.toInt(),
                property = 0xFFD08FFF.toInt(),
                operator = 0xFFE4E6EB.toInt(),
                heading = 0xFF8AB4FF.toInt(),
                link = 0xFF6C9CFF.toInt(),
                meta = 0xFFD08FFF.toInt(),
                annotation = 0xFFD08FFF.toInt(),
                type = 0xFF56C8D8.toInt(),
                danger = 0xFFF2C94C.toInt(),
                ok = 0xFF7FC960.toInt(),
            )
        }
    }

    fun applyPalette(p: Palette) {
        // Base defaults already applied by the superclass constructor.
        setColor(WHOLE_BACKGROUND, p.editorBackground)
        setColor(TEXT_NORMAL, p.foreground)
        setColor(LINE_NUMBER_BACKGROUND, p.editorBackground)
        setColor(LINE_NUMBER, p.lineNumber)
        setColor(LINE_NUMBER_CURRENT, p.accent)
        setColor(LINE_DIVIDER, p.panelBackground)
        setColor(CURRENT_LINE, p.currentLine)
        setColor(SELECTED_TEXT_BACKGROUND, p.selection)
        setColor(TEXT_SELECTED, p.foreground)
        setColor(SELECTION_INSERT, p.accent)
        setColor(SELECTION_HANDLE, p.accent)
        setColor(HIGHLIGHTED_DELIMITERS_FOREGROUND, p.accent)
        setColor(HIGHLIGHTED_DELIMITERS_BACKGROUND, p.matched)
        setColor(HIGHLIGHTED_DELIMITERS_UNDERLINE, p.accent)
        setColor(MATCHED_TEXT_BACKGROUND, p.matched)
        setColor(BLOCK_LINE, p.panelAlt)
        setColor(BLOCK_LINE_CURRENT, p.selection)
        setColor(SCROLL_BAR_THUMB, p.gutter)
        setColor(SCROLL_BAR_THUMB_PRESSED, p.accent)
        setColor(SCROLL_BAR_TRACK, p.editorBackground)
        setColor(COMPLETION_WND_BACKGROUND, p.panelBackground)
        setColor(COMPLETION_WND_CORNER, p.border)
        setColor(COMPLETION_WND_TEXT_PRIMARY, p.foreground)
        setColor(COMPLETION_WND_TEXT_SECONDARY, p.dim)
        setColor(COMPLETION_WND_ITEM_CURRENT, p.selection)
        setColor(TEXT_ACTION_WINDOW_BACKGROUND, p.panelBackground)
        setColor(TEXT_ACTION_WINDOW_ICON_COLOR, p.foreground)
        setColor(UNDERLINE, p.accent)
        setColor(NON_PRINTABLE_CHAR, p.dim)
        setColor(PROBLEM_ERROR, p.danger)
        setColor(PROBLEM_WARNING, p.danger)
        setColor(PROBLEM_TYPO, p.accent)

        // Token colors (custom ids 256+, see TokenColorIds)
        setColor(TokenColorIds.KEYWORD, p.keyword)
        setColor(TokenColorIds.COMMENT, p.comment)
        setColor(TokenColorIds.OPERATOR, p.operator)
        setColor(TokenColorIds.FUNCTION_NAME, p.function)
        setColor(TokenColorIds.HTML_TAG, p.tag)
        setColor(TokenColorIds.ATTRIBUTE_NAME, p.property)
        setColor(TokenColorIds.ATTRIBUTE_VALUE, p.string)
        setColor(TokenColorIds.STRING, p.string)
        setColor(TokenColorIds.NUMBER, p.number)
        setColor(TokenColorIds.TYPE, p.type)
        setColor(TokenColorIds.PROPERTY, p.property)
        setColor(TokenColorIds.HEADING, p.heading)
        setColor(TokenColorIds.LINK, p.link)
        setColor(TokenColorIds.META, p.meta)
        setColor(TokenColorIds.ANNOTATION, p.annotation)
        setColor(TokenColorIds.TAG, p.tag)
    }

    companion object {
        fun create(palette: Palette): PocketColorScheme =
            PocketColorScheme(palette.isDark).also { it.applyPalette(palette) }

        fun dark(): PocketColorScheme = create(Palette.DARK)
        fun light(): PocketColorScheme = create(Palette.LIGHT)
    }
}
