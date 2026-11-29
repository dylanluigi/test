package com.dylan.rhythmclicker.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/**
 * Hollow box marking the region watched for the pulse. Only the border is drawn
 * so the captured interior is the app's own pixels; [interiorInsetPx] tells the
 * capture code how far inside the border to start sampling.
 */
class SenseBoxView(context: Context, private val borderPx: Float) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = borderPx; color = Color.MAGENTA
    }
    val interiorInsetPx: Int get() = (borderPx * 2).toInt() + 2

    override fun onDraw(canvas: Canvas) {
        val h = borderPx / 2
        canvas.drawRect(h, h, width - h, height - h, paint)
    }
}

/** Crosshair marking where taps are injected (its centre). */
class TapTargetView(context: Context, private val strokePx: Float) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = strokePx; color = Color.CYAN
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - strokePx
        canvas.drawCircle(cx, cy, r, paint)
        canvas.drawLine(cx - r, cy, cx + r, cy, paint)
        canvas.drawLine(cx, cy - r, cx, cy + r, paint)
    }

    private fun min(a: Float, b: Float) = if (a < b) a else b
}

/** Makes an overlay window draggable by touching [handle]. */
@SuppressLint("ClickableViewAccessibility")
fun makeDraggable(
    wm: WindowManager,
    window: View,
    lp: WindowManager.LayoutParams,
    handle: View = window,
) {
    var startX = 0; var startY = 0
    var downX = 0f; var downY = 0f
    handle.setOnTouchListener { _, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = lp.x; startY = lp.y; downX = e.rawX; downY = e.rawY
                true
            }
            MotionEvent.ACTION_MOVE -> {
                lp.x = startX + (e.rawX - downX).toInt()
                lp.y = startY + (e.rawY - downY).toInt()
                wm.updateViewLayout(window, lp)
                true
            }
            else -> true
        }
    }
}
