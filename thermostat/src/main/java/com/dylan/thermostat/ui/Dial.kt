package com.dylan.thermostat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val START = 150f   // degrees, clockwise from 3 o'clock (bottom-left)
private const val SWEEP = 240f   // arc length; the 120° gap sits at the bottom

/**
 * Drag-to-set temperature arc.
 * Angle → value: θ ∈ [START, START+SWEEP] maps linearly onto [min, max], snapped to `step`.
 * Touches in the bottom gap clamp to the nearer end.
 */
@Composable
fun TemperatureDial(
    target: Float?,
    room: Float?,
    active: Boolean,
    enabled: Boolean,
    onSet: (Float) -> Unit,
    modifier: Modifier = Modifier,
    min: Float = 10f,
    max: Float = 26f,
    step: Float = 0.5f,
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: target
    val haptics = LocalHapticFeedback.current
    val onSetLatest by rememberUpdatedState(onSet)
    val enabledLatest by rememberUpdatedState(enabled)

    fun valueAt(pos: Offset, w: Float, h: Float): Float {
        val a = Math.toDegrees(atan2((pos.y - h / 2f).toDouble(), (pos.x - w / 2f).toDouble())).toFloat()
        val rel = ((a - START) % 360f + 360f) % 360f
        val frac = when {
            rel <= SWEEP -> rel / SWEEP
            rel < SWEEP + (360f - SWEEP) / 2f -> 1f
            else -> 0f
        }
        val raw = min + frac * (max - min)
        return ((raw / step).roundToInt() * step).coerceIn(min, max)
    }

    val arcColor = if (active) Palette.Accent else Palette.Muted

    Box(modifier.fillMaxWidth().aspectRatio(1.08f), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.08f)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            if (enabledLatest) drag = valueAt(pos, size.width.toFloat(), size.height.toFloat())
                        },
                        onDragEnd = { drag?.let { onSetLatest(it) }; drag = null },
                        onDragCancel = { drag = null },
                    ) { change, _ ->
                        if (!enabledLatest) return@detectDragGestures
                        change.consume()
                        val v = valueAt(change.position, size.width.toFloat(), size.height.toFloat())
                        if (v != drag) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        drag = v
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        if (enabledLatest) onSetLatest(valueAt(pos, size.width.toFloat(), size.height.toFloat()))
                    }
                },
        ) {
            val strokeW = 18.dp.toPx()
            val r = size.minDimension / 2f - 34.dp.toPx()
            val c = Offset(size.width / 2f, size.height / 2f)
            val topLeft = Offset(c.x - r, c.y - r)
            val arcSize = Size(2 * r, 2 * r)

            // tick marks, one per °C
            val ticks = (max - min).toInt()
            for (i in 0..ticks) {
                val ang = Math.toRadians((START + SWEEP * i / ticks).toDouble())
                val major = i % 2 == 0
                val r1 = r + strokeW / 2 + 8.dp.toPx()
                val r2 = r1 + (if (major) 8.dp else 4.dp).toPx()
                drawLine(
                    Palette.Line,
                    Offset(c.x + r1 * cos(ang).toFloat(), c.y + r1 * sin(ang).toFloat()),
                    Offset(c.x + r2 * cos(ang).toFloat(), c.y + r2 * sin(ang).toFloat()),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
                )
            }

            drawArc(Palette.Bg, START, SWEEP, false, topLeft, arcSize, style = Stroke(strokeW, cap = StrokeCap.Round))

            if (shown != null) {
                val frac = ((shown - min) / (max - min)).coerceIn(0f, 1f)
                val sweep = SWEEP * frac
                drawArc(
                    brush = Brush.linearGradient(listOf(arcColor.copy(alpha = 0.55f), arcColor)),
                    startAngle = START, sweepAngle = sweep.coerceAtLeast(0.1f), useCenter = false,
                    topLeft = topLeft, size = arcSize, style = Stroke(strokeW, cap = StrokeCap.Round),
                )
                val ang = Math.toRadians((START + sweep).toDouble())
                val knob = Offset(c.x + r * cos(ang).toFloat(), c.y + r * sin(ang).toFloat())
                drawCircle(Color.Black.copy(alpha = 0.08f), radius = 19.dp.toPx(), center = knob + Offset(0f, 2.dp.toPx()))
                drawCircle(Color.White, radius = 17.dp.toPx(), center = knob)
                drawCircle(arcColor, radius = 8.dp.toPx(), center = knob)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("TARGET", style = Type.Sub.copy(fontSize = 12.sp, letterSpacing = 1.5.sp))
            Text(
                shown?.let { String.format(Locale.US, "%.1f°", it) } ?: "--",
                fontSize = 64.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.Thermo, Palette.Muted, size = 16.dp)
                Spacer(Modifier.width(4.dp))
                Text("Room ${room.deg()}C", style = Type.Sub.copy(fontSize = 15.sp))
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
            Text("${min.toInt()}°", style = Type.Sub, modifier = Modifier.weight(1f).padding(start = 40.dp))
            Text("${max.toInt()}°", style = Type.Sub, modifier = Modifier.padding(end = 40.dp))
        }
    }
}
