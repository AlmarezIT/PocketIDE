package com.pocketcode.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketcode.app.data.workspace.CssTools
import com.pocketcode.app.ui.MainUiState
import com.pocketcode.app.ui.MainViewModel
import com.pocketcode.app.ui.Overlay
import com.pocketcode.app.ui.dialogs.OverlayFrame
import com.pocketcode.app.ui.theme.LocalMonoFontFamily
import com.pocketcode.app.ui.theme.LocalPocketColors
import com.pocketcode.app.ui.theme.PocketButton
import com.pocketcode.app.ui.theme.PocketIcons
import com.pocketcode.app.ui.theme.PocketTextField
import com.pocketcode.app.ui.theme.PocketToggleChip

private enum class CssToolTab(val label: String, val icon: String) {
    COLOR("Color", "🎨"),
    GRADIENT("Gradient", "🌈"),
    SHADOW("Shadow", "🌫️"),
    RADIUS("Radius", "⬜"),
    FLEXBOX("Flexbox", "📐"),
    VARIABLES("Variables", "🔢"),
}

/** CSS tools overlay: color, gradient, shadow, radius, flexbox, variables. */
@Composable
fun CssToolsOverlay(vm: MainViewModel, state: MainUiState) {
    val colors = LocalPocketColors.current
    var tab by remember { mutableStateOf(CssToolTab.COLOR) }

    OverlayFrame(title = "CSS Tools", onClose = { vm.closeOverlay() }, maxWidth = 640.dp) {
        Column(Modifier.fillMaxWidth()) {
            // Tab bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (t in CssToolTab.values()) {
                    val selected = tab == t
                    PocketToggleChip(
                        label = "${t.icon} ${t.label}",
                        selected = selected,
                        onClick = { tab = t },
                        
                    )
                }
            }

            when (tab) {
                CssToolTab.COLOR -> ColorPickerTab(vm)
                CssToolTab.GRADIENT -> GradientTab(vm)
                CssToolTab.SHADOW -> ShadowTab(vm)
                CssToolTab.RADIUS -> RadiusTab(vm)
                CssToolTab.FLEXBOX -> FlexboxTab(vm)
                CssToolTab.VARIABLES -> VariablesTab(vm)
            }
        }
    }
}

// ------------------------------------------------------------------
// Color tab
// ------------------------------------------------------------------

@Composable
private fun ColorPickerTab(vm: MainViewModel) {
    val colors = LocalPocketColors.current
    var hex by remember { mutableStateOf("#3574f0") }
    var opacity by remember { mutableStateOf(1f) }
    val css = CssTools.colorCss(hex, opacity)

    Column(Modifier.padding(16.dp).fillMaxWidth()) {
        PocketTextField(
            value = hex,
            onValueChange = { hex = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "#rrggbb",
            leadingIcon = PocketIcons.FileCode,
        )
        // Opacity chips
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Opacity", color = colors.dm, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(8.dp))
            for (op in listOf(1f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f, 0.4f, 0.3f, 0.2f, 0.1f, 0f)) {
                val selected = Math.abs(opacity - op) < 0.001f
                PocketToggleChip(
                    label = "%.0f%%".format(op * 100),
                    selected = selected,
                    onClick = { opacity = op },
                    modifier = Modifier.widthIn(min = 40.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        // Preview box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp, max = 100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(previewColor(hex, opacity)),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "CSS: $css",
            color = colors.dm,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = LocalMonoFontFamily.current,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            PocketButton(
                text = "Insert",
                onClick = { vm.insertCssAtCursor(css) },
                primary = true,
                height = 44.dp,
            )
        }
    }
}

// ------------------------------------------------------------------
// Gradient tab
// ------------------------------------------------------------------

@Composable
private fun GradientTab(vm: MainViewModel) {
    val colors = LocalPocketColors.current
    var direction by remember { mutableStateOf("to right") }
    var from by remember { mutableStateOf("#ff5733") }
    var to by remember { mutableStateOf("#33ff57") }
    val css = CssTools.linearGradientCss(direction, from, to)

    Column(Modifier.padding(16.dp).fillMaxWidth()) {
        cssField("Direction", direction, { direction = it }, "to right")
        cssField("From color", from, { from = it }, "#ff5733")
        cssField("To color", to, { to = it }, "#33ff57")
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp, max = 100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(previewColor(from, 1f)),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "CSS: $css",
            color = colors.dm,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = LocalMonoFontFamily.current,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            PocketButton(
                text = "Insert",
                onClick = { vm.insertCssAtCursor(css) },
                primary = true,
                height = 44.dp,
            )
        }
    }
}

// ------------------------------------------------------------------
// Shadow tab
// ------------------------------------------------------------------

@Composable
private fun ShadowTab(vm: MainViewModel) {
    val colors = LocalPocketColors.current
    var x by remember { mutableStateOf(0) }
    var y by remember { mutableStateOf(0) }
    var blur by remember { mutableStateOf(10) }
    var spread by remember { mutableStateOf(0) }
    var color by remember { mutableStateOf("#000000") }
    val css = CssTools.boxShadowCss(x, y, blur, spread, color)

    Column(Modifier.padding(16.dp).fillMaxWidth()) {
        intField("X", x, { x = it })
        intField("Y", y, { y = it })
        intField("Blur", blur, { blur = it })
        intField("Spread", spread, { spread = it })
        cssField("Color", color, { color = it }, "#000000")
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp, max = 100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.bg),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "CSS: $css",
            color = colors.dm,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = LocalMonoFontFamily.current,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            PocketButton(
                text = "Insert",
                onClick = { vm.insertCssAtCursor(css) },
                primary = true,
                height = 44.dp,
            )
        }
    }
}

// ------------------------------------------------------------------
// Radius tab
// ------------------------------------------------------------------

@Composable
private fun RadiusTab(vm: MainViewModel) {
    val colors = LocalPocketColors.current
    var all by remember { mutableStateOf("8px") }
    var tl by remember { mutableStateOf("") }
    var tr by remember { mutableStateOf("") }
    var br by remember { mutableStateOf("") }
    var bl by remember { mutableStateOf("") }
    val css = CssTools.borderRadiusCss(all.takeIf { it.isNotBlank() }, tl, tr, br, bl)

    Column(Modifier.padding(16.dp).fillMaxWidth()) {
        Text("All corners", color = colors.dm, style = MaterialTheme.typography.bodySmall)
        cssField("", all, { all = it }, "8px")
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            individualField("TL", tl, { tl = it })
            individualField("TR", tr, { tr = it })
            individualField("BR", br, { br = it })
            individualField("BL", bl, { bl = it })
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp, max = 100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.bg),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "CSS: $css",
            color = colors.dm,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = LocalMonoFontFamily.current,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            PocketButton(
                text = "Insert",
                onClick = { vm.insertCssAtCursor(css) },
                primary = true,
                height = 44.dp,
            )
        }
    }
}

// ------------------------------------------------------------------
// Flexbox tab
// ------------------------------------------------------------------

@Composable
private fun FlexboxTab(vm: MainViewModel) {
    val colors = LocalPocketColors.current
    var direction by remember { mutableStateOf("row") }
    var justify by remember { mutableStateOf("center") }
    var align by remember { mutableStateOf("center") }
    val css = CssTools.flexCss(direction, justify, align)

    Column(Modifier.padding(16.dp).fillMaxWidth()) {
        choiceRow("Direction", direction, { direction = it },
            listOf("row", "row-reverse", "column", "column-reverse"))
        choiceRow("Justify", justify, { justify = it },
            listOf("flex-start", "center", "flex-end", "space-between", "space-around", "space-evenly"))
        choiceRow("Align", align, { align = it },
            listOf("stretch", "center", "flex-start", "flex-end", "baseline"))
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 80.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.bg),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "CSS: $css",
            color = colors.dm,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = LocalMonoFontFamily.current,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            PocketButton(
                text = "Insert",
                onClick = { vm.insertCssAtCursor(css) },
                primary = true,
                height = 44.dp,
            )
        }
    }
}

// ------------------------------------------------------------------
// Variables tab
// ------------------------------------------------------------------

@Composable
private fun VariablesTab(vm: MainViewModel) {
    val colors = LocalPocketColors.current
    data class CssVar(val name: String, val value: String)
    var vars by remember { mutableStateOf(listOf(
        CssVar("--primary", "#3574f0"),
        CssVar("--secondary", "#2f65d9"),
        CssVar("--bg", "#1e1f22"),
        CssVar("--text", "#e8eaed"),
    )) }
    var newName by remember { mutableStateOf("") }
    var newValue by remember { mutableStateOf("") }

    Column(Modifier.padding(16.dp).fillMaxWidth()) {
        Text("CSS custom properties", color = colors.dm, style = MaterialTheme.typography.bodySmall)
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
        ) {
            itemsIndexed(items = vars, key = { index, v -> v.name }) { index, v ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PocketTextField(
                        value = v.name,
                        onValueChange = { vars = vars.mapIndexed { i, v2 -> if (i == index) v2.copy(name = it) else v2 } },
                        
                        placeholder = "--name",
                    )
                    Spacer(Modifier.width(4.dp))
                    PocketTextField(
                        value = v.value,
                        onValueChange = { vars = vars.mapIndexed { i, v2 -> if (i == index) v2.copy(value = it) else v2 } },
                        
                        placeholder = "value",
                    )
                    Spacer(Modifier.width(4.dp))
                    PocketButton(
                        text = "×",
                        onClick = { vars = vars.filterIndexed { i, _ -> i != index } },
                        height = 36.dp,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PocketTextField(
                value = newName,
                onValueChange = { newName = it },
                
                placeholder = "--name",
            )
            Spacer(Modifier.width(4.dp))
            PocketTextField(
                value = newValue,
                onValueChange = { newValue = it },
                
                placeholder = "value",
            )
            Spacer(Modifier.width(4.dp))
            PocketButton(
                text = "Add",
                onClick = {
                    if (newName.isNotBlank() && newValue.isNotBlank()) {
                        vars = vars + CssVar(newName.trim(), newValue.trim())
                        newName = ""
                        newValue = ""
                    }
                },
                height = 36.dp,
            )
        }
        Spacer(Modifier.height(12.dp))
        val firstVar = vars.firstOrNull()
        val css = if (firstVar != null) CssTools.varCss(firstVar.name) else ""
        Text(
            text = if (css.isNotEmpty()) "CSS: $css" else "Add a variable to insert var(--name)",
            color = colors.dm,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = LocalMonoFontFamily.current,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            PocketButton(
                text = "Insert",
                onClick = { if (css.isNotEmpty()) vm.insertCssAtCursor(css) },
                primary = true,
                enabled = css.isNotEmpty(),
                height = 44.dp,
            )
        }
    }
}

// ------------------------------------------------------------------
// Shared helpers
// ------------------------------------------------------------------

@Composable
private fun cssField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
) {
    val colors = LocalPocketColors.current
    Text(label, color = colors.dm, style = MaterialTheme.typography.bodySmall)
    PocketTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = placeholder,
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun intField(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
) {
    val colors = LocalPocketColors.current
    Text(label, color = colors.dm, style = MaterialTheme.typography.bodySmall)
    PocketTextField(
        value = value.toString(),
        onValueChange = { onChange(it.toIntOrNull() ?: value) },
        modifier = Modifier.widthIn(min = 60.dp),
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun individualField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
) {
    val colors = LocalPocketColors.current
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = colors.dm, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
        PocketTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = "0px",
        )
    }
}

@Composable
private fun choiceRow(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    options: List<String>,
) {
    val colors = LocalPocketColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = colors.dm, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(8.dp))
        for (opt in options) {
            val selected = value == opt
            PocketToggleChip(
                label = opt,
                selected = selected,
                onClick = { onChange(opt) },
                modifier = Modifier.widthIn(min = 56.dp),
            )
        }
    }
}

private fun previewColor(hex: String, opacity: Float): Color {
    val rgb = CssTools.parseHex(hex)
    val r = (rgb?.get(0) ?: 0) / 255f
    val g = (rgb?.get(1) ?: 0) / 255f
    val b = (rgb?.get(2) ?: 0) / 255f
    val a = opacity.coerceIn(0f, 1f)
    return Color(r, g, b, a)
}
