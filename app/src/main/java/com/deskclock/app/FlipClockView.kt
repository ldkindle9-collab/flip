package com.deskclock.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.View
import java.util.Calendar

/** Relógio flip HH:MM em Canvas, compatível com API 16. */
class FlipClockView(context: Context) : View(context) {
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(25, 27, 32)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val digitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(245, 245, 245)
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(
            android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.NORMAL
        )
    }
    private val colonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(245, 245, 245)
        textAlign = Paint.Align.CENTER
    }

    private var digits = currentDigits()
    private var previousDigits = digits
    private var animationStart = 0L
    private val handler = Handler(Looper.getMainLooper())

    private fun currentDigits(): String {
        val cal = Calendar.getInstance()
        return String.format(
            "%02d%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }

    fun refresh() {
        val now = currentDigits()
        if (now != digits) {
            previousDigits = digits
            digits = now
            animationStart = System.currentTimeMillis()
            animateFrames()
        }
        invalidate()
    }

    private fun animateFrames() {
        handler.postDelayed(object : Runnable {
            override fun run() {
                invalidate()
                if (System.currentTimeMillis() - animationStart < 350L) {
                    handler.postDelayed(this, 16L)
                }
            }
        }, 16L)
    }

    private fun roundedRectPath(rect: RectF, radius: Float): Path {
        val path = Path()
        path.moveTo(rect.left + radius, rect.top)
        path.lineTo(rect.right - radius, rect.top)
        path.quadTo(rect.right, rect.top, rect.right, rect.top + radius)
        path.lineTo(rect.right, rect.bottom - radius)
        path.quadTo(rect.right, rect.bottom, rect.right - radius, rect.bottom)
        path.lineTo(rect.left + radius, rect.bottom)
        path.quadTo(rect.left, rect.bottom, rect.left, rect.bottom - radius)
        path.lineTo(rect.left, rect.top + radius)
        path.quadTo(rect.left, rect.top, rect.left + radius, rect.top)
        path.close()
        return path
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val spacing = w * 0.014f
        val colonWidth = w * 0.055f
        val plateWidth = (w - colonWidth - spacing * 3f) / 4f
        val plateHeight = h * 0.96f
        val top = (h - plateHeight) / 2f
        val radius = plateWidth * 0.07f
        val fontSize = minOf(plateWidth * 1.38f, plateHeight * 1.18f)
        digitPaint.textSize = fontSize
        colonPaint.textSize = fontSize * 0.42f

        val progress = if (animationStart == 0L) 1f else
            ((System.currentTimeMillis() - animationStart) / 350f).coerceIn(0f, 1f)

        var x = 0f
        for (i in 0 until 4) {
            if (i == 2) {
                val colonY = top + plateHeight / 2f -
                    (colonPaint.descent() + colonPaint.ascent()) / 2f
                canvas.drawText(":", x + colonWidth / 2f, colonY, colonPaint)
                x += colonWidth + spacing
            }
            val rect = RectF(x, top, x + plateWidth, top + plateHeight)
            val path = roundedRectPath(rect, radius)
            canvas.drawPath(path, platePaint)
            canvas.drawPath(path, edgePaint)
            // Linha central sutil da placa flip.
            canvas.drawLine(
                rect.left + radius * 0.4f, rect.centerY(),
                rect.right - radius * 0.4f, rect.centerY(), edgePaint
            )

            val changed = previousDigits[i] != digits[i] && progress < 1f
            val centerY = rect.centerY()
            val baseline = centerY - (digitPaint.descent() + digitPaint.ascent()) / 2f
            if (changed) {
                // Flip vertical: dígito antigo achata, novo expande.
                if (progress < 0.5f) {
                    val scale = 1f - progress * 2f
                    canvas.save()
                    canvas.scale(1f, scale.coerceAtLeast(0.02f), rect.centerX(), centerY)
                    canvas.drawText(
                        previousDigits[i].toString(), rect.centerX(), baseline, digitPaint
                    )
                    canvas.restore()
                } else {
                    val scale = (progress - 0.5f) * 2f
                    canvas.save()
                    canvas.scale(1f, scale.coerceAtLeast(0.02f), rect.centerX(), centerY)
                    canvas.drawText(
                        digits[i].toString(), rect.centerX(), baseline, digitPaint
                    )
                    canvas.restore()
                }
            } else {
                canvas.drawText(digits[i].toString(), rect.centerX(), baseline, digitPaint)
            }
            x += plateWidth + spacing
        }
    }
}
