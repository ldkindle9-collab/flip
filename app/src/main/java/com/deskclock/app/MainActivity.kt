package com.deskclock.app

import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * FLIP — prova de compatibilidade API 16 (Missão Técnica 002).
 *
 * Tela mínima em Android Views tradicionais, sem Compose e sem AndroidX.
 * Não é a interface definitiva: sem animação flip, clima, localização,
 * configurações ou modo noturno.
 */
class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var timeView: TextView
    private lateinit var dateView: TextView

    private val tick = object : Runnable {
        override fun run() {
            updateClock()
            val now = System.currentTimeMillis()
            val delay = 60_000L - (now % 60_000L)
            handler.postDelayed(this, if (delay < 250L) delay + 60_000L else delay)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUi()

        val metrics = resources.displayMetrics
        val base = minOf(metrics.widthPixels, metrics.heightPixels).toFloat()

        val titleView = TextView(this).apply {
            text = "FLIP"
            setTextColor(Color.rgb(163, 163, 163))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, base * 0.07f)
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= 21) letterSpacing = 0.35f
        }
        timeView = TextView(this).apply {
            setTextColor(Color.rgb(245, 245, 245))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, base * 0.42f)
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        dateView = TextView(this).apply {
            setTextColor(Color.rgb(163, 163, 163))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, base * 0.075f)
            gravity = Gravity.CENTER
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(3, 4, 5))
            val pad = (base * 0.05f).toInt()
            setPadding(pad, pad, pad, pad)
            addView(titleView, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            addView(timeView, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            addView(dateView, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(root)
        updateClock()
    }

    override fun onResume() {
        super.onResume()
        hideSystemUi()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        super.onPause()
    }

    private fun updateClock() {
        val calendar = Calendar.getInstance()
        val locale = Locale("pt", "BR")
        timeView.text = SimpleDateFormat("HH:mm", locale).format(calendar.time)
        val date = SimpleDateFormat("dd/MM - EEEE", locale).format(calendar.time)
        dateView.text = date.replaceFirstChar { it.uppercase(locale) }
    }

    private fun hideSystemUi() {
        val decor = window.decorView
        decor.systemUiVisibility = if (Build.VERSION.SDK_INT >= 19) {
            (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        } else {
            // API 16–18: sem modo imersivo; apenas fullscreen clássico.
            (View.SYSTEM_UI_FLAG_LOW_PROFILE
                or View.SYSTEM_UI_FLAG_FULLSCREEN)
        }
    }
}
