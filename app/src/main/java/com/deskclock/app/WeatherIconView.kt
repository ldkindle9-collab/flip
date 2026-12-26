package com.deskclock.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/** Ícone meteorológico minimalista em Canvas, compatível com API 16. */
class WeatherIconView(context: Context) : View(context) {
    var kind: WeatherKind = WeatherKind.CLOUDY
        set(value) {
            field = value
            invalidate()
        }

    private val gold = Color.rgb(232, 189, 114)
    private val grey = Color.rgb(163, 163, 163)
    private val rain = Color.rgb(143, 166, 184)

    private fun paint(color: Int, stroke: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val stroke = (w * 0.045f).coerceAtLeast(1.2f)

        fun sun(cx: Float, cy: Float, r: Float) {
            val p = paint(gold, stroke)
            canvas.drawCircle(cx, cy, r, p)
            for (i in 0 until 8) {
                val angle = Math.toRadians((i * 45).toDouble())
                canvas.drawLine(
                    cx + (r * 1.35f * cos(angle)).toFloat(),
                    cy + (r * 1.35f * sin(angle)).toFloat(),
                    cx + (r * 1.8f * cos(angle)).toFloat(),
                    cy + (r * 1.8f * sin(angle)).toFloat(), p
                )
            }
        }

        fun cloud(cx: Float, cy: Float, scale: Float, color: Int) {
            val path = Path()
            path.moveTo(cx - 0.34f * scale, cy + 0.16f * scale)
            path.arcTo(
                RectF(cx - 0.36f * scale, cy - 0.10f * scale,
                    cx - 0.02f * scale, cy + 0.18f * scale),
                90f, 180f, false
            )
            path.arcTo(
                RectF(cx - 0.20f * scale, cy - 0.30f * scale,
                    cx + 0.22f * scale, cy + 0.14f * scale),
                180f, 180f, false
            )
            path.arcTo(
                RectF(cx + 0.04f * scale, cy - 0.08f * scale,
                    cx + 0.38f * scale, cy + 0.18f * scale),
                270f, 180f, false
            )
            path.close()
            canvas.drawPath(path, paint(color, stroke))
        }

        fun rainLines(count: Int, top: Float) {
            val p = paint(rain, stroke)
            val spacing = w / (count + 1)
            for (i in 1..count) {
                val x = spacing * i
                canvas.drawLine(x, top, x - w * 0.06f, top + h * 0.18f, p)
            }
        }

        when (kind) {
            WeatherKind.CLEAR_DAY -> sun(w * 0.5f, h * 0.5f, w * 0.20f)
            WeatherKind.CLEAR_NIGHT -> {
                val path = Path()
                path.arcTo(RectF(w * 0.22f, h * 0.18f, w * 0.82f, h * 0.82f),
                    60f, 240f, true)
                path.arcTo(RectF(w * 0.42f, h * 0.10f, w * 0.95f, h * 0.72f),
                    300f, -220f, false)
                path.close()
                canvas.drawPath(path, paint(gold, stroke))
            }
            WeatherKind.PARTLY_CLOUDY -> {
                sun(w * 0.34f, h * 0.32f, w * 0.13f)
                cloud(w * 0.56f, h * 0.62f, w * 0.85f, grey)
            }
            WeatherKind.CLOUDY -> cloud(w * 0.5f, h * 0.5f, w * 1.05f, grey)
            WeatherKind.FOG -> {
                cloud(w * 0.5f, h * 0.38f, w * 0.9f, grey)
                val p = paint(grey, stroke)
                for (i in 0..2) {
                    val y = h * (0.68f + i * 0.12f)
                    canvas.drawLine(w * 0.24f, y, w * 0.76f, y, p)
                }
            }
            WeatherKind.RAIN_LIGHT -> {
                cloud(w * 0.5f, h * 0.36f, w * 0.95f, grey)
                rainLines(2, h * 0.66f)
            }
            WeatherKind.RAIN_MODERATE -> {
                cloud(w * 0.5f, h * 0.36f, w * 0.95f, grey)
                rainLines(3, h * 0.66f)
            }
            WeatherKind.RAIN_HEAVY -> {
                cloud(w * 0.5f, h * 0.34f, w * 0.95f, grey)
                rainLines(4, h * 0.62f)
            }
            WeatherKind.THUNDERSTORM -> {
                cloud(w * 0.5f, h * 0.34f, w * 0.95f, grey)
                val bolt = Path()
                bolt.moveTo(w * 0.56f, h * 0.58f)
                bolt.lineTo(w * 0.42f, h * 0.82f)
                bolt.lineTo(w * 0.53f, h * 0.82f)
                bolt.lineTo(w * 0.44f, h * 0.98f)
                bolt.lineTo(w * 0.66f, h * 0.72f)
                bolt.lineTo(w * 0.54f, h * 0.72f)
                bolt.close()
                canvas.drawPath(bolt, paint(gold, stroke))
            }
            WeatherKind.SNOW -> {
                cloud(w * 0.5f, h * 0.34f, w * 0.95f, grey)
                val p = paint(grey, stroke)
                for (i in 1..3) {
                    val cx = w * (0.25f * i)
                    val cy = h * 0.78f
                    val r = w * 0.06f
                    canvas.drawLine(cx - r, cy, cx + r, cy, p)
                    canvas.drawLine(cx, cy - r, cx, cy + r, p)
                    canvas.drawLine(cx - r * 0.7f, cy - r * 0.7f,
                        cx + r * 0.7f, cy + r * 0.7f, p)
                    canvas.drawLine(cx - r * 0.7f, cy + r * 0.7f,
                        cx + r * 0.7f, cy - r * 0.7f, p)
                }
            }
        }
    }
}
