package com.regx.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.regx.customization.ColorHex
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.Tag
import com.regx.ui.components.tappable
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import com.regx.ui.theme.hexColor

/** A titled block of settings on a surface card. */
@Composable
fun Group(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = ReGx.colors
    Column(modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(ReGxShapes.lg).background(c.surface).padding(vertical = 10.dp)) {
        Text(title, style = ReGxType.label14.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.text, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        content()
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, description: String? = null, onChange: (Boolean) -> Unit) {
    val c = ReGx.colors
    Row(Modifier.fillMaxWidth().tappable({ onChange(!checked) }).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = ReGxType.label14, color = c.text)
            if (description != null) Text(description, style = ReGxType.body14, color = c.textMuted)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent, uncheckedTrackColor = c.surfaceStrong))
    }
}

/** Slider with a live value label; [format] turns the value into text. */
@Composable
fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, format: (Float) -> String = { "%.2f".format(it) }, onChange: (Float) -> Unit) {
    val c = ReGx.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = ReGxType.label14, color = c.text, modifier = Modifier.weight(1f))
            MonoLabel(format(value), color = c.textMuted)
        }
        Slider(
            value = value.coerceIn(range), onValueChange = onChange, valueRange = range, steps = steps,
            colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surfaceStrong, activeTickColor = c.onAccent, inactiveTickColor = c.textDim),
        )
    }
}

/** One choice out of a few, as chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceRow(label: String, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    val c = ReGx.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(label, style = ReGxType.label14, color = c.text)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o -> Tag(name(o), o == selected) { onSelect(o) } }
        }
    }
}

/** "Some_ENUM" → "Some enum". */
fun pretty(e: Enum<*>): String = e.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

/** A colour setting: swatch + HEX; tap to open the picker. */
@Composable
fun ColorRow(label: String, hex: String, onChange: (String) -> Unit) {
    val c = ReGx.colors
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().tappable({ open = true }).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = ReGxType.label14, color = c.text, modifier = Modifier.weight(1f))
        MonoLabel(hex, color = c.textMuted, style = ReGxType.mono11)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(28.dp).clip(CircleShape).background(hexColor(hex)).border(1.dp, c.borderStrong, CircleShape))
    }
    if (open) ColorPickerDialog(label, hex, onDismiss = { open = false }) { onChange(it); open = false }
}

/** Suggested colours under the picker. */
val Swatches = listOf(
    "#6D6FE3", "#8385EA", "#B06DE3", "#E36DB7", "#FF5E62", "#FF7A59", "#F5A623", "#E8D44D",
    "#3DDC97", "#00E5C3", "#2EC5FF", "#3A86FF", "#EDEDED", "#9A9AA6", "#2A2A3A", "#000000",
)

/** HSV picker: saturation/brightness square, hue bar, HEX field and swatches. */
@Composable
fun ColorPickerDialog(title: String, initial: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val c = ReGx.colors
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(hexColor(initial).toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    var hexText by remember { mutableStateOf(ColorHex.normalize(initial, "#6D6FE3")) }
    fun current() = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    fun syncHex() { hexText = ColorHex.format(current().toArgb()) }
    fun fromHex(h: String) {
        ColorHex.parse(h)?.let { argb -> val f = FloatArray(3); android.graphics.Color.colorToHSV(argb, f); hue = f[0]; sat = f[1]; value = f[2] }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = ReGxShapes.lg,
        title = { Text(title, style = ReGxType.heading, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Saturation (x) / brightness (y) square for the current hue.
                val hueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                Box(
                    Modifier.fillMaxWidth().height(170.dp).clip(ReGxShapes.md)
                        .background(Brush.horizontalGradient(listOf(Color.White, hueColor)))
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        .pointerInput(Unit) {
                            fun set(o: Offset) { sat = (o.x / size.width).coerceIn(0f, 1f); value = 1f - (o.y / size.height).coerceIn(0f, 1f); syncHex() }
                            detectTapGestures { set(it) }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ -> sat = (change.position.x / size.width).coerceIn(0f, 1f); value = 1f - (change.position.y / size.height).coerceIn(0f, 1f); syncHex() }
                        }
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        val p = Offset(sat * size.width, (1f - value) * size.height)
                        drawCircle(Color.White, 9.dp.toPx(), p, style = Stroke(3.dp.toPx()))
                    }
                }
                // Hue bar.
                Box(
                    Modifier.fillMaxWidth().height(22.dp).clip(ReGxShapes.full)
                        .background(Brush.horizontalGradient((0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) }))
                        .pointerInput(Unit) { detectTapGestures { hue = (it.x / size.width * 360f).coerceIn(0f, 359.9f); syncHex() } }
                        .pointerInput(Unit) { detectDragGestures { ch, _ -> hue = (ch.position.x / size.width * 360f).coerceIn(0f, 359.9f); syncHex() } }
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        drawCircle(Color.White, 10.dp.toPx(), Offset(hue / 360f * size.width, size.height / 2), style = Stroke(3.dp.toPx()))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(ReGxShapes.md).background(current()).border(1.dp, c.borderStrong, ReGxShapes.md))
                    OutlinedTextField(
                        hexText, { t -> hexText = t; if (ColorHex.parse(t) != null) fromHex(t) }, singleLine = true, label = { Text("HEX") },
                        shape = ReGxShapes.md, modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.border, cursorColor = c.accent, focusedTextColor = c.text, unfocusedTextColor = c.text, focusedLabelColor = c.accent, unfocusedLabelColor = c.textMuted),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Swatches.chunked(8).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { h ->
                                Box(Modifier.size(26.dp).clip(CircleShape).background(hexColor(h)).border(1.dp, c.borderStrong, CircleShape).tappable({ hexText = h; fromHex(h) }))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(ColorHex.format(current().toArgb())) }) { Text("Apply", color = c.accent, style = ReGxType.label14) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted, style = ReGxType.label14) } },
    )
}
