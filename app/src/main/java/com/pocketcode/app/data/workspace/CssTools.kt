package com.pocketcode.app.data.workspace

/**
 * Pure CSS generator functions ported from the legacy web app's CSS tools panel.
 *
 * All functions are side-effect free and return CSS strings ready to be inserted
 * at the cursor in a CSS file. Unit testable on the JVM without Android APIs.
 */
object CssTools {

    // ------------------------------------------------------------------
    // Color
    // ------------------------------------------------------------------

    /** Parse a hex color like `#rrggbb` or `#rgb` into (r,g,b). Returns null if invalid. */
    fun parseHex(hex: String): IntArray? {
        val h = hex.trim().removePrefix("#")
        return when {
            h.length == 3 -> {
                try {
                    intArrayOf(
                        Integer.parseInt(h.substring(0, 1) + h.substring(0, 1), 16),
                        Integer.parseInt(h.substring(1, 2) + h.substring(1, 2), 16),
                        Integer.parseInt(h.substring(2, 3) + h.substring(2, 3), 16),
                    )
                } catch (_: Exception) {
                    null
                }
            }
            h.length == 6 -> {
                try {
                    intArrayOf(
                        Integer.parseInt(h.substring(0, 2), 16),
                        Integer.parseInt(h.substring(2, 4), 16),
                        Integer.parseInt(h.substring(4, 6), 16),
                    )
                } catch (_: Exception) {
                    null
                }
            }
            else -> null
        }
    }

    /** Hex -> rgba string. If opacity is 1, returns plain hex; otherwise rgba(). */
    fun colorCss(hex: String, opacity: Float): String {
        val rgb = parseHex(hex) ?: return hex
        val a = opacity.coerceIn(0f, 1f)
        return if (a >= 0.999f) {
            "#${rgb[0].toString(16).padStart(2, '0')}${rgb[1].toString(16).padStart(2, '0')}${rgb[2].toString(16).padStart(2, '0')}"
        } else {
            "rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, ${a.formatOpacity()})"
        }
    }

    /** rgba() string from components. */
    fun rgbaCss(r: Int, g: Int, b: Int, opacity: Float): String {
        return "rgba(${r.coerceIn(0, 255)}, ${g.coerceIn(0, 255)}, ${b.coerceIn(0, 255)}, ${opacity.coerceIn(0f, 1f).formatOpacity()})"
    }

    /** Var reference: var(--name). */
    fun varCss(name: String): String {
        val n = name.trim()
        return "var(${if (n.startsWith("--")) n else "--$n"})"
    }

    // ------------------------------------------------------------------
    // Gradient
    // ------------------------------------------------------------------

    fun linearGradientCss(direction: String, from: String, to: String): String {
        return "linear-gradient(${direction.trim()}, ${from.trim()}, ${to.trim()})"
    }

    // ------------------------------------------------------------------
    // Box shadow
    // ------------------------------------------------------------------

    fun boxShadowCss(x: Int, y: Int, blur: Int, spread: Int, color: String): String {
        return "${x}px ${y}px ${blur}px ${spread}px ${color.trim()}"
    }

    // ------------------------------------------------------------------
    // Border radius
    // ------------------------------------------------------------------

    fun borderRadiusCss(all: String? = null, tl: String? = null, tr: String? = null, br: String? = null, bl: String? = null): String {
        if (all != null && all.isNotBlank()) {
            return all.trim()
        }
        val parts = listOf(tl, tr, br, bl).map { it ?: "0px" }.joinToString(" ")
        return parts
    }

    // ------------------------------------------------------------------
    // Flexbox
    // ------------------------------------------------------------------

    fun flexCss(direction: String, justifyContent: String, alignItems: String): String {
        return "display:flex;flex-direction:${direction.trim()};justify-content:${justifyContent.trim()};align-items:${alignItems.trim()}"
    }

    // ------------------------------------------------------------------
    // internal helpers
    // ------------------------------------------------------------------

    private fun Float.formatOpacity(): String {
        val a = this.coerceIn(0f, 1f)
        return when {
            a >= 0.9995f -> "1"
            a <= 0.0005f -> "0"
            else -> a.toString()
        }
    }
}
