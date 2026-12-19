package com.pocketcode.app.data.workspace

import org.junit.Assert.assertEquals
import org.junit.Test

class CssToolsTest {

    // ------------------------------------------------------------------
    // Color
    // ------------------------------------------------------------------

    @Test
    fun colorHexFullOpacityReturnsHex() {
        assertEquals("#ff5733", CssTools.colorCss("#ff5733", 1f))
        assertEquals("#000000", CssTools.colorCss("#000", 1f))
    }

    @Test
    fun colorHexWithOpacityReturnsRgba() {
        assertEquals("rgba(255, 87, 51, 0.5)", CssTools.colorCss("#ff5733", 0.5f))
    }

    @Test
    fun colorShortHexExpands() {
        assertEquals("#112233", CssTools.colorCss("#123", 1f))
        assertEquals("rgba(17, 34, 51, 0.5)", CssTools.colorCss("#123", 0.5f))
    }

    @Test
    fun colorInvalidHexReturnsAsIs() {
        assertEquals("not-a-color", CssTools.colorCss("not-a-color", 0.5f))
        assertEquals("#ggg", CssTools.colorCss("#ggg", 0.5f))
    }

    @Test
    fun rgbaCssBuildsString() {
        assertEquals("rgba(255, 0, 0, 1)", CssTools.rgbaCss(255, 0, 0, 1f))
        assertEquals("rgba(0, 128, 255, 0.75)", CssTools.rgbaCss(0, 128, 255, 0.75f))
        // Values are clamped (300 -> 255, -1 -> 0).
        assertEquals("rgba(0, 255, 255, 0)", CssTools.rgbaCss(-1, 300, 999, -0.5f))
    }

    @Test
    fun varCssPrefixesDoubleDash() {
        assertEquals("var(--primary)", CssTools.varCss("--primary"))
        assertEquals("var(--my-var)", CssTools.varCss("my-var"))
    }

    // ------------------------------------------------------------------
    // Gradient
    // ------------------------------------------------------------------

    @Test
    fun linearGradientCssBuildsString() {
        assertEquals(
            "linear-gradient(to right, #ff5733, #33ff57)",
            CssTools.linearGradientCss("to right", "#ff5733", "#33ff57"),
        )
        assertEquals(
            "linear-gradient(45deg, red, blue)",
            CssTools.linearGradientCss("45deg", "red", "blue"),
        )
    }

    // ------------------------------------------------------------------
    // Box shadow
    // ------------------------------------------------------------------

    @Test
    fun boxShadowCssBuildsString() {
        assertEquals(
            "2px 4px 6px 1px #000000",
            CssTools.boxShadowCss(2, 4, 6, 1, "#000000"),
        )
        assertEquals(
            "0px 0px 10px 0px rgba(255,0,0,0.5)",
            CssTools.boxShadowCss(0, 0, 10, 0, "rgba(255,0,0,0.5)"),
        )
    }

    // ------------------------------------------------------------------
    // Border radius
    // ------------------------------------------------------------------

    @Test
    fun borderRadiusCssAll() {
        assertEquals("8px", CssTools.borderRadiusCss(all = "8px"))
        assertEquals("4px", CssTools.borderRadiusCss(all = "4px"))
    }

    @Test
    fun borderRadiusCssCorners() {
        assertEquals(
            "4px 8px 4px 8px",
            CssTools.borderRadiusCss(tl = "4px", tr = "8px", br = "4px", bl = "8px"),
        )
        assertEquals(
            "0px 0px 0px 0px",
            CssTools.borderRadiusCss(),
        )
        assertEquals(
            "4px 0px 0px 0px",
            CssTools.borderRadiusCss(tl = "4px"),
        )
    }

    // ------------------------------------------------------------------
    // Flexbox
    // ------------------------------------------------------------------

    @Test
    fun flexCssBuildsString() {
        assertEquals(
            "display:flex;flex-direction:row;justify-content:center;align-items:center",
            CssTools.flexCss("row", "center", "center"),
        )
        assertEquals(
            "display:flex;flex-direction:column;justify-content:space-between;align-items:flex-start",
            CssTools.flexCss("column", "space-between", "flex-start"),
        )
    }
}
