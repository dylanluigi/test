package com.dylan.thermostat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dylan.thermostat.data.Limits
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val START = 135f   // degrees, clockwise from 3 o'clock
private const val SWEEP = 270f

private fun valueToAngle(v: Float): Float =
    START + (v - Limits.MIN) / (Limits.MAX - Limits.MIN) * SWEEP

private fun angleToValue(deg: Float): Float {
    var rel = ((deg - START) % 360f + 360f) % 360f
    if (rel > SWEEP) rel = if (rel > SWEEP + (360f - SWEEP) / 2f) 0f else SWEEP
    return Limits.clamp(Limits.MIN + rel / SWEEP * (Limits.MAX - Limits.MIN))
}

/**
 * Sweep gradients start at 3 o'clock; the dial runs from 135° to 405°. Place the colour stops so
 * the colour goes [first] → [last] along the dial's own 270° arc.
 */
private fun arcGradient(first: Color, last: Color, center: Offset): Brush {
    fun at(angleDeg: Float): Color {
        val t = (((angleDeg - START) % 360f + 360f) % 360f / SWEEP).coerceIn(0f, 1f)
        return lerp(first, last, t)
    }
    return Brush.sweepGradient(
        0f to at(360f),
        0.125f to last,          // 45°  = end of the dial
        0.374f to last,          // dead zone at the bottom (never drawn)
        0.375f to first,         // 135° = start of the dial
        0.75f to at(270f),
        1f to at(360f),
        center = center,
    )
}

/**
 * Big round thermostat dial. Drag (or tap) on the ring to choose a temperature;
 * [onCommit] fires when the finger lifts.
 */
@Composable
fun Dial(
    target: Float?,
    room: Float?,
    heating: Boolean,
    enabled: Boolean,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging ?: target
    val first = Palette.Accent
    val last = if (heating) Palette.Warm else Color(0xFF7B8CF7)

    Box(modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    fun valueAt(p: Offset): Float {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val deg = Math.toDegrees(atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble())).toFloat()
                        return angleToValue(deg)
                    }
                    detectDragGestures(
                        onDragStart = { dragging = valueAt(it) },
                        onDragEnd = { dragging?.let(onCommit); dragging = null },
                        onDragCancel = { dragging = null },
                        onDrag = { change, _ -> dragging = valueAt(change.position) },
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { p ->
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val deg = Math.toDegrees(atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble())).toFloat()
                        onCommit(angleToValue(deg))
                    }
                }
        ) {
            val stroke = size.minDimension * 0.075f
            val inset = stroke * 1.4f
            val d = min(size.width, size.height) - inset * 2
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val arcSize = Size(d, d)

            // soft inner disc
            drawCircle(Color(0xFFF7F8FC), radius = d / 2f - stroke * 1.1f)
            drawCircle(Color.White, radius = d / 2f - stroke * 1.9f)

            // tick marks
            val r = d / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            for (i in 0..30) {
                val a = Math.toRadians((START + SWEEP * i / 30f).toDouble())
                val r1 = r - stroke * 1.25f
                val r2 = r1 - if (i % 5 == 0) stroke * 0.55f else stroke * 0.3f
                drawLine(
                    color = Palette.Line,
                    start = Offset(center.x + (r1 * cos(a)).toFloat(), center.y + (r1 * sin(a)).toFloat()),
                    end = Offset(center.x + (r2 * cos(a)).toFloat(), center.y + (r2 * sin(a)).toFloat()),
                    strokeWidth = stroke * 0.12f,
                    cap = StrokeCap.Round,
                )
            }

            // track
            drawArc(Palette.Line, START, SWEEP, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))

            // progress up to the target
            shown?.let { v ->
                val sweep = valueToAngle(v) - START
                drawArc(
                    brush = arcGradient(first, last, center),
                    startAngle = START, sweepAngle = sweep.coerceAtLeast(0.5f), useCenter = false,
                    topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                )
                // knob
                val a = Math.toRadians(valueToAngle(v).toDouble())
                val k = Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
                drawCircle(Color(0x22000000), radius = stroke * 0.95f, center = k + Offset(0f, 3f))
                drawCircle(Color.White, radius = stroke * 0.9f, center = k)
                drawCircle(if (heating) Palette.Warm else Palette.Accent, radius = stroke * 0.42f, center = k)
            }

            // current room temperature marker
            room?.let { rt ->
                if (rt in Limits.MIN..Limits.MAX) {
                    val a = Math.toRadians(valueToAngle(rt).toDouble())
                    val m = Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
                    drawCircle(Palette.Ink.copy(alpha = 0.55f), radius = stroke * 0.22f, center = m)
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (dragging != null) "Set to" else "Target",
                fontSize = 13.sp, color = Palette.Muted, fontWeight = FontWeight.Medium,
            )
            Text(
                shown?.let { "%.1f°".format(it) } ?: "--",
                fontSize = 56.sp, fontWeight = FontWeight.Light, color = Palette.Ink,
            )
            Text(
                room?.let { "Room %.1f°".format(it) } ?: "Room --",
                fontSize = 14.sp, color = Palette.Muted,
            )
        }
    }
}
