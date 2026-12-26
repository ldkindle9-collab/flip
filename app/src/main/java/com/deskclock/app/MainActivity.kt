package com.deskclock.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * FLIP para Android 4.1.1 (API 16) até moderno: Views + Canvas,
 * sem Compose/AndroidX. Layout 80/20, data 10% no topo, relógio 90%,
 * painel de clima 90% atual + 10% próximos dois dias.
 */
class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var store: WeatherStore
    private var city: City? = null
    private var weather: WeatherData? = null
    private var isStaleCache = false
    @Volatile private var weatherInFlight = false

    private lateinit var dateView: TextView
    private lateinit var clockView: FlipClockView
    private lateinit var cityView: TextView
    private lateinit var iconView: WeatherIconView
    private lateinit var tempView: TextView
    private lateinit var descView: TextView
    private lateinit var feelsView: TextView
    private lateinit var humidityView: TextView
    private lateinit var minMaxView: TextView
    private lateinit var updatedView: TextView
    private lateinit var forecastRow: LinearLayout

    private val tick = object : Runnable {
        override fun run() {
            updateClockAndDate()
            val millisToNextMinute = 60_000L - (System.currentTimeMillis() % 60_000L)
            handler.postDelayed(this, millisToNextMinute.coerceAtLeast(250L))
        }
    }
    private val weatherTick = object : Runnable {
        override fun run() {
            refreshWeather(false)
            handler.postDelayed(this, WeatherConfig.REFRESH_MILLIS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        store = WeatherStore(this)
        city = store.loadCity() ?: City(
            "Campo Grande", "Mato Grosso do Sul", "Brasil",
            -20.44278, -54.64639
        ).also { store.saveCity(it) }
        weather = store.loadCached()
        setContentView(buildLayout())
        renderWeather(null)
        updateClockAndDate()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        handler.post(tick)
        handler.post(weatherTick)
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        handler.removeCallbacks(weatherTick)
        super.onPause()
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics
    ).toInt()

    private fun text(
        sizeSp: Float, color: Int, bold: Boolean = false,
        gravity: Int = Gravity.CENTER
    ): TextView {
        return TextView(this).apply {
            textSize = sizeSp
            setTextColor(color)
            this.gravity = gravity
            if (bold) setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            else typeface = Typeface.SANS_SERIF
        }
    }

    private fun buildLayout(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.rgb(3, 4, 5))
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        }

        // Área principal: 80% da largura.
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -1, 8f)
        }
        dateView = text(20f, Color.rgb(214, 214, 214)).apply {
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
            gravity = Gravity.CENTER
        }
        clockView = FlipClockView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 9f)
        }
        main.addView(dateView)
        main.addView(clockView)
        root.addView(main)

        val divider = View(this).apply {
            setBackgroundColor(Color.rgb(36, 38, 43))
            layoutParams = LinearLayout.LayoutParams(dp(1f), -1).apply {
                leftMargin = dp(8f)
                rightMargin = dp(8f)
                topMargin = dp(24f)
                bottomMargin = dp(24f)
            }
        }
        root.addView(divider)

        // Painel meteorológico: 20% da largura.
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -1, 2f)
            isClickable = true
            setOnClickListener { showCitySearch() }
        }
        val current = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, 0, 9f)
        }
        cityView = text(13f, Color.rgb(163, 163, 163))
        iconView = WeatherIconView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64f), dp(64f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        tempView = text(52f, Color.rgb(245, 245, 245)).apply {
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        descView = text(14f, Color.rgb(245, 245, 245))
        val secondaryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        feelsView = text(13f, Color.rgb(245, 245, 245)).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        humidityView = text(13f, Color.rgb(245, 245, 245)).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        secondaryRow.addView(feelsView)
        secondaryRow.addView(humidityView)
        minMaxView = text(14f, Color.rgb(163, 163, 163))
        updatedView = text(9f, Color.rgb(163, 163, 163))

        current.addView(cityView)
        current.addView(iconView)
        current.addView(tempView)
        current.addView(descView)
        current.addView(secondaryRow)
        current.addView(minMaxView)
        current.addView(updatedView)
        panel.addView(current)

        forecastRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        panel.addView(forecastRow)
        root.addView(panel)

        root.setOnLongClickListener {
            showSettings()
            true
        }
        return root
    }

    private fun updateClockAndDate() {
        val locale = Locale("pt", "BR")
        val cal = Calendar.getInstance()
        val weekday = SimpleDateFormat("EEEE", locale).format(cal.time)
        val month = SimpleDateFormat("MMMM", locale).format(cal.time)
        val dateText = "$weekday | ${cal.get(Calendar.DAY_OF_MONTH)} de $month de " +
            "${cal.get(Calendar.YEAR)}"
        dateView.text = dateText.uppercase(locale)
        // Tamanho proporcional à largura da tela (800x480 incluso).
        val widthDp = resources.displayMetrics.widthPixels /
            resources.displayMetrics.density
        dateView.textSize = (widthDp * 0.8f / 26f).coerceIn(13f, 30f)
        clockView.refresh()
    }

    private fun renderWeather(status: String?) {
        val currentCity = city
        val data = weather
        if (currentCity == null) {
            cityView.text = "CLIMA"
            iconView.visibility = View.GONE
            tempView.text = ""
            descView.text = "Toque para\nescolher a cidade"
            feelsView.text = ""
            humidityView.text = ""
            minMaxView.text = ""
            updatedView.text = ""
            forecastRow.removeAllViews()
            return
        }
        cityView.text = currentCity.name.uppercase(Locale("pt", "BR"))
        if (data == null) {
            iconView.visibility = View.GONE
            tempView.text = ""
            descView.text = status ?: "Clima indisponível"
            feelsView.text = ""
            humidityView.text = ""
            minMaxView.text = ""
            updatedView.text = "Open-Meteo · CC BY 4.0"
            forecastRow.removeAllViews()
            return
        }
        iconView.visibility = View.VISIBLE
        iconView.kind = weatherKind(data.weatherCode, data.isDay)
        tempView.text = "${data.temperature.roundToInt()}°"
        descView.text = weatherDescription(data.weatherCode, data.isDay)
        feelsView.text = "Sensação\n${data.apparentTemperature.roundToInt()}°"
        humidityView.text = "Umidade\n${data.humidity}%"
        minMaxView.text = "${data.todayMin.roundToInt()}°  /  ${data.todayMax.roundToInt()}°"
        val updated = SimpleDateFormat("HH:mm", Locale("pt", "BR"))
            .format(Date(data.fetchedAtMillis))
        updatedView.text = (if (isStaleCache) "Dados salvos · $updated"
            else "Atualizado $updated") + "\nOpen-Meteo · CC BY 4.0"

        forecastRow.removeAllViews()
        for (day in data.nextDays) {
            val column = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
            }
            val dayLabel = text(10f, Color.rgb(163, 163, 163)).apply {
                text = weekdayAbbrevPt(day.dateIso)
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val dayIcon = WeatherIconView(this).apply {
                kind = weatherKind(day.weatherCode, true)
                layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f))
            }
            val temps = text(12f, Color.rgb(245, 245, 245)).apply {
                text = " ${day.tempMin.roundToInt()}°/${day.tempMax.roundToInt()}°"
            }
            row.addView(dayIcon)
            row.addView(temps)
            column.addView(dayLabel)
            column.addView(row)
            forecastRow.addView(column)
        }
    }

    private fun refreshWeather(force: Boolean) {
        val currentCity = city ?: return
        val cached = weather
        val age = if (cached == null) Long.MAX_VALUE
            else System.currentTimeMillis() - cached.fetchedAtMillis
        if (!force && cached != null && age < WeatherConfig.REFRESH_MILLIS) {
            isStaleCache = false
            return
        }
        if (weatherInFlight) return
        weatherInFlight = true
        executor.execute {
            try {
                val raw = WeatherApi.fetchForecastRaw(applicationContext, currentCity)
                val fetchedAt = System.currentTimeMillis()
                val parsed = WeatherApi.parseForecast(raw, fetchedAt)
                store.saveForecast(raw, fetchedAt)
                handler.post {
                    weather = parsed
                    isStaleCache = false
                    renderWeather(null)
                }
            } catch (e: Exception) {
                android.util.Log.e("FLIP", "Falha clima: " + weatherErrorLabel(e), e)
                handler.post {
                    if (weather != null) {
                        isStaleCache = true
                        renderWeather(null)
                    } else {
                        renderWeather(weatherErrorLabel(e))
                    }
                }
            } finally {
                weatherInFlight = false
            }
        }
    }

    private fun showSettings() {
        val cityText = city?.let { "${it.name}, ${it.country}" } ?: "não selecionada"
        AlertDialog.Builder(this)
            .setTitle("FLIP")
            .setMessage(
                "Cidade do clima: $cityText\n\n" +
                    "Dados meteorológicos: Open-Meteo (CC BY 4.0)\n" +
                    "Sem cadastro, sem rastreamento."
            )
            .setPositiveButton("Alterar cidade") { _, _ -> showCitySearch() }
            .setNeutralButton("Diagnóstico TLS") { _, _ -> runTlsDiagnostic() }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun showCitySearch() {
        val input = EditText(this).apply {
            hint = "Nome da cidade"
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
            addView(input)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Cidade do clima")
            .setView(container)
            .setPositiveButton("Buscar", null)
            .setNegativeButton("Cancelar", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val query = input.text.toString().trim()
                if (query.isEmpty()) return@setOnClickListener
                Toast.makeText(this, "Buscando…", Toast.LENGTH_SHORT).show()
                executor.execute {
                    try {
                        val results = WeatherApi.searchCities(applicationContext, query)
                        handler.post {
                            if (results.isEmpty()) {
                                Toast.makeText(
                                    this, "Cidade não encontrada.", Toast.LENGTH_LONG
                                ).show()
                            } else {
                                dialog.dismiss()
                                showCityResults(results)
                            }
                        }
                    } catch (e: Exception) {
                        handler.post {
                            Toast.makeText(
                                this,
                                "Busca indisponível. Verifique a conexão.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        }
        dialog.show()
    }

    private fun showCityResults(results: List<City>) {
        val labels = results.map {
            listOf(it.name, it.region, it.country)
                .filter { part -> part.isNotBlank() }.joinToString(", ")
        }
        val listView = ListView(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_list_item_1,
                labels
            )
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Escolha a cidade")
            .setView(listView)
            .setNegativeButton("Cancelar", null)
            .create()
        listView.setOnItemClickListener { _, _, position, _ ->
            val selected = results[position]
            store.saveCity(selected)
            city = selected
            weather = null
            isStaleCache = false
            renderWeather("Carregando clima…")
            dialog.dismiss()
            refreshWeather(true)
        }
        dialog.show()
    }

    private fun hideSystemBars() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LOW_PROFILE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }


    private fun runTlsDiagnostic() {
        Toast.makeText(this, "Diagnosticando conexão…", Toast.LENGTH_SHORT).show()
        executor.execute {
            val report = TlsDiagnostic.run(applicationContext)
            android.util.Log.i("FLIP", report)
            handler.post {
                val scroll = android.widget.ScrollView(this)
                val textView = TextView(this).apply {
                    text = report
                    textSize = 11f
                    setTextIsSelectable(true)
                    setPadding(dp(16f), dp(12f), dp(16f), dp(12f))
                }
                scroll.addView(textView)
                AlertDialog.Builder(this)
                    .setTitle("Diagnóstico TLS")
                    .setView(scroll)
                    .setPositiveButton("Fechar", null)
                    .show()
            }
        }
    }
}
