package com.notevora.notely.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive HSV Color Wheel + Value slider + synchronized HEX and RGB controls.
 */
@Composable
fun InteractiveColorPicker(
    selectedColorArgb: Long,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialHsl = remember { FloatArray(3) }
    val hsv = remember {
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(selectedColorArgb.toInt(), arr)
        arr
    }

    var hue by remember(selectedColorArgb) { mutableFloatStateOf(hsv[0]) }
    var sat by remember(selectedColorArgb) { mutableFloatStateOf(hsv[1]) }
    var value by remember(selectedColorArgb) { mutableFloatStateOf(hsv[2]) }
    var hexText by remember(selectedColorArgb) {
        mutableStateOf(String.format("#%06X", 0xFFFFFF and selectedColorArgb.toInt()))
    }

    LaunchedEffect(selectedColorArgb) {
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(selectedColorArgb.toInt(), arr)
        hue = arr[0]
        sat = arr[1]
        value = arr[2]
        hexText = String.format("#%06X", 0xFFFFFF and selectedColorArgb.toInt())
    }

    fun emitHsv(h: Float, s: Float, v: Float) {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, s.coerceIn(0f, 1f), v.coerceIn(0.05f, 1f)))
        onColorSelected(argb.toLong() and 0xFFFFFFFFL or 0xFF000000L)
    }

    val currentColor = Color(selectedColorArgb)
    val red = (currentColor.red * 255).roundToInt()
    val green = (currentColor.green * 255).roundToInt()
    val blue = (currentColor.blue * 255).roundToInt()

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Color Wheel
        Box(
            modifier = Modifier
                .size(220.dp)
                .semantics { contentDescription = "Interactive color wheel" },
            contentAlignment = Alignment.Center,
        ) {
            val hueColors = remember {
                listOf(
                    Color.Red,
                    Color.Yellow,
                    Color.Green,
                    Color.Cyan,
                    Color.Blue,
                    Color.Magenta,
                    Color.Red,
                )
            }
            Canvas(
                modifier = Modifier
                    .size(210.dp)
                    .pointerInput(value) {
                        fun updateFromOffset(offset: Offset) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.width / 2f
                            val dx = offset.x - center.x
                            val dy = offset.y - center.y
                            val dist = hypot(dx, dy).coerceAtMost(radius)
                            val angleDeg = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0).toFloat()
                            hue = angleDeg
                            sat = (dist / radius).coerceIn(0f, 1f)
                            emitHsv(hue, sat, value)
                        }
                        detectTapGestures { updateFromOffset(it) }
                    }
                    .pointerInput(value) {
                        fun updateFromOffset(offset: Offset) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.width / 2f
                            val dx = offset.x - center.x
                            val dy = offset.y - center.y
                            val dist = hypot(dx, dy).coerceAtMost(radius)
                            val angleDeg = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0).toFloat()
                            hue = angleDeg
                            sat = (dist / radius).coerceIn(0f, 1f)
                            emitHsv(hue, sat, value)
                        }
                        detectDragGestures { change, _ ->
                            change.consume()
                            updateFromOffset(change.position)
                        }
                    },
            ) {
                val radius = size.minDimension / 2f
                drawCircle(brush = Brush.sweepGradient(hueColors), radius = radius)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color.Transparent),
                        radius = radius,
                    ),
                    radius = radius,
                )
                if (value < 0.99f) {
                    drawCircle(color = Color.Black.copy(alpha = 1f - value), radius = radius)
                }
                val rad = Math.toRadians(hue.toDouble())
                val selectorX = center.x + (cos(rad) * sat * radius).toFloat()
                val selectorY = center.y + (sin(rad) * sat * radius).toFloat()
                drawCircle(
                    color = Color.White,
                    radius = 10.dp.toPx(),
                    center = Offset(selectorX, selectorY),
                    style = Stroke(width = 3.dp.toPx()),
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = 12.dp.toPx(),
                    center = Offset(selectorX, selectorY),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }

        // Brightness / Value slider
        Column(modifier = Modifier.fillMaxWidth()) {
            Text("Brightness", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = value,
                onValueChange = {
                    value = it
                    emitHsv(hue, sat, value)
                },
                valueRange = 0.15f..1f,
            )
        }

        // Preview & HEX field
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(currentColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
            )
            OutlinedTextField(
                value = hexText,
                onValueChange = { raw ->
                    val cleaned = raw.uppercase().take(7)
                    hexText = cleaned
                    if (cleaned.matches(Regex("^#[0-9A-F]{6}$"))) {
                        val parsed = android.graphics.Color.parseColor(cleaned)
                        onColorSelected(parsed.toLong() and 0xFFFFFFFFL or 0xFF000000L)
                    }
                },
                label = { Text("HEX (#RRGGBB)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        // RGB Sliders
        RgbChannelSlider(
            label = "R",
            value = red,
            tint = Color(0xFFE53935),
            onValueChange = { newR ->
                val argb = android.graphics.Color.rgb(newR, green, blue)
                onColorSelected(argb.toLong() and 0xFFFFFFFFL or 0xFF000000L)
            },
        )
        RgbChannelSlider(
            label = "G",
            value = green,
            tint = Color(0xFF43A047),
            onValueChange = { newG ->
                val argb = android.graphics.Color.rgb(red, newG, blue)
                onColorSelected(argb.toLong() and 0xFFFFFFFFL or 0xFF000000L)
            },
        )
        RgbChannelSlider(
            label = "B",
            value = blue,
            tint = Color(0xFF1E88E5),
            onValueChange = { newB ->
                val argb = android.graphics.Color.rgb(red, green, newB)
                onColorSelected(argb.toLong() and 0xFFFFFFFFL or 0xFF000000L)
            },
        )
    }
}

@Composable
private fun RgbChannelSlider(
    label: String,
    value: Int,
    tint: Color,
    onValueChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(56.dp),
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(tint),
        )
    }
}
