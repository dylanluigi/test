package com.dylan.thermostat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

enum class Glyph { Home, Flame, Clock, Tune, Thermo, Drop, Sun, Moon, Plus, Minus, Power, Gauge, Link, Alert }

/**
 * Small line icons drawn on a 24×24 grid, so the app needs no icon library.
 */
@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        drawGlyph(glyph, tint, u)
    }
}

private fun p(u: Float, x: Float, y: Float) = Offset(x * u, y * u)

private fun DrawScope.drawGlyph(g: Glyph, c: Color, u: Float) {
    val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(c, p(u, x1, y1), p(u, x2, y2), strokeWidth = 2f * u, cap = StrokeCap.Round)

    when (g) {
        Glyph.Home -> {
            val path = Path().apply {
                moveTo(4.5f * u, 10.5f * u); lineTo(12f * u, 4f * u); lineTo(19.5f * u, 10.5f * u)
                lineTo(19.5f * u, 19.5f * u); lineTo(4.5f * u, 19.5f * u); close()
            }
            drawPath(path, c, style = stroke)
            line(10f, 19.5f, 10f, 14.5f); line(10f, 14.5f, 14f, 14.5f); line(14f, 14.5f, 14f, 19.5f)
        }
        Glyph.Flame -> drawPath(flamePath(u), c)
        Glyph.Drop -> {
            val path = Path().apply {
                moveTo(12f * u, 3f * u)
                cubicTo(12f * u, 3f * u, 18.5f * u, 10f * u, 18.5f * u, 14.5f * u)
                cubicTo(18.5f * u, 18.1f * u, 15.6f * u, 21f * u, 12f * u, 21f * u)
                cubicTo(8.4f * u, 21f * u, 5.5f * u, 18.1f * u, 5.5f * u, 14.5f * u)
                cubicTo(5.5f * u, 10f * u, 12f * u, 3f * u, 12f * u, 3f * u)
                close()
            }
            drawPath(path, c)
        }
        Glyph.Thermo -> {
            drawRoundRect(c, topLeft = p(u, 9.5f, 2.5f), size = Size(5f * u, 13f * u),
                cornerRadius = CornerRadius(2.5f * u), style = Stroke(width = 1.8f * u))
            drawCircle(c, radius = 4f * u, center = p(u, 12f, 17.5f))
            line(12f, 8f, 12f, 15f)
        }
        Glyph.Sun -> {
            drawCircle(c, radius = 4.3f * u, center = p(u, 12f, 12f))
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                line(12f + 7f * cos(a).toFloat(), 12f + 7f * sin(a).toFloat(),
                    12f + 9.5f * cos(a).toFloat(), 12f + 9.5f * sin(a).toFloat())
            }
        }
        Glyph.Moon -> {
            val a = Path().apply { addOval(Rect(p(u, 12f, 12f), 8.5f * u)) }
            val b = Path().apply { addOval(Rect(p(u, 17f, 8f), 7.5f * u)) }
            val m = Path().apply { op(a, b, PathOperation.Difference) }
            drawPath(m, c)
        }
        Glyph.Clock -> {
            drawCircle(c, radius = 8.5f * u, center = p(u, 12f, 12f), style = stroke)
            line(12f, 12f, 12f, 7.5f); line(12f, 12f, 15.5f, 14f)
        }
        Glyph.Tune -> {
            line(4f, 8f, 20f, 8f); line(4f, 16f, 20f, 16f)
            drawCircle(c, radius = 3f * u, center = p(u, 15f, 8f))
            drawCircle(c, radius = 3f * u, center = p(u, 9f, 16f))
        }
        Glyph.Plus -> { line(5f, 12f, 19f, 12f); line(12f, 5f, 12f, 19f) }
        Glyph.Minus -> line(5f, 12f, 19f, 12f)
        Glyph.Power -> {
            drawArc(c, startAngle = -50f, sweepAngle = 280f, useCenter = false,
                topLeft = p(u, 5f, 5.5f), size = Size(14f * u, 14f * u), style = stroke)
            line(12f, 3.5f, 12f, 11f)
        }
        Glyph.Gauge -> {
            drawArc(c, startAngle = 150f, sweepAngle = 240f, useCenter = false,
                topLeft = p(u, 4f, 4f), size = Size(16f * u, 16f * u), style = stroke)
            line(12f, 12f, 15.5f, 8.5f)
        }
        Glyph.Link -> {
            drawCircle(c, radius = 3.2f * u, center = p(u, 6.5f, 12f), style = stroke)
            drawCircle(c, radius = 3.2f * u, center = p(u, 17.5f, 12f), style = stroke)
            line(9.7f, 12f, 14.3f, 12f)
        }
        Glyph.Alert -> {
            val t = Path().apply {
                moveTo(12f * u, 3.5f * u); lineTo(21f * u, 19.5f * u); lineTo(3f * u, 19.5f * u); close()
            }
            drawPath(t, c, style = stroke)
            line(12f, 9.5f, 12f, 13.5f)
            drawCircle(c, radius = 1.2f * u, center = p(u, 12f, 16.8f))
        }
    }
}

private fun flamePath(u: Float) = Path().apply {
    moveTo(12f * u, 2.5f * u)
    cubicTo(13f * u, 6.5f * u, 18.5f * u, 8.5f * u, 18.5f * u, 14f * u)
    cubicTo(18.5f * u, 18f * u, 15.6f * u, 21.5f * u, 12f * u, 21.5f * u)
    cubicTo(8.4f * u, 21.5f * u, 5.5f * u, 18.6f * u, 5.5f * u, 15f * u)
    cubicTo(5.5f * u, 12f * u, 7.2f * u, 10.2f * u, 8.5f * u, 9f * u)
    cubicTo(8.6f * u, 11f * u, 9.5f * u, 12.3f * u, 10.8f * u, 12.8f * u)
    cubicTo(10.2f * u, 9.3f * u, 10.8f * u, 5.5f * u, 12f * u, 2.5f * u)
    close()
}
