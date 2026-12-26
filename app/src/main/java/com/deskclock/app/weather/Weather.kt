package com.deskclock.app.weather

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object WeatherConfig {
    const val REFRESH_MINUTES = 5L
    const val REFRESH_MILLIS = REFRESH_MINUTES * 60L * 1000L
}

data class City(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double
)

data class DayForecast(
    val dateIso: String,
    val weatherCode: Int,
    val tempMax: Double,
    val tempMin: Double
)

data class WeatherData(
    val temperature: Double,
    val humidity: Int,
    val apparentTemperature: Double,
    val isDay: Boolean,
    val weatherCode: Int,
    val todayMax: Double,
    val todayMin: Double,
    val nextDays: List<DayForecast>,
    val fetchedAtMillis: Long
)

enum class WeatherKind {
    CLEAR_DAY, CLEAR_NIGHT, PARTLY_CLOUDY, CLOUDY, FOG,
    RAIN_LIGHT, RAIN_MODERATE, RAIN_HEAVY, THUNDERSTORM, SNOW
}

fun weatherKind(code: Int, isDay: Boolean): WeatherKind = when (code) {
    0 -> if (isDay) WeatherKind.CLEAR_DAY else WeatherKind.CLEAR_NIGHT
    1, 2 -> WeatherKind.PARTLY_CLOUDY
    3 -> WeatherKind.CLOUDY
    45, 48 -> WeatherKind.FOG
    51, 53, 55, 56, 57, 61, 80 -> WeatherKind.RAIN_LIGHT
    63, 66, 81 -> WeatherKind.RAIN_MODERATE
    65, 67, 82 -> WeatherKind.RAIN_HEAVY
    71, 73, 75, 77, 85, 86 -> WeatherKind.SNOW
    95, 96, 99 -> WeatherKind.THUNDERSTORM
    else -> WeatherKind.CLOUDY
}

fun weatherDescription(code: Int, isDay: Boolean): String = when (code) {
    0 -> if (isDay) "Céu limpo" else "Noite limpa"
    1 -> "Predominantemente limpo"
    2 -> "Parcialmente nublado"
    3 -> "Nublado"
    45, 48 -> "Neblina"
    51, 53, 55 -> "Garoa"
    56, 57 -> "Garoa congelante"
    61 -> "Chuva fraca"
    63 -> "Chuva moderada"
    65 -> "Chuva forte"
    66, 67 -> "Chuva congelante"
    71, 73, 75 -> "Neve"
    77 -> "Grãos de neve"
    80, 81, 82 -> "Pancadas de chuva"
    85, 86 -> "Pancadas de neve"
    95 -> "Tempestade"
    96, 99 -> "Tempestade com granizo"
    else -> "Condição desconhecida"
}

fun weekdayAbbrevPt(dateIso: String): String {
    val parts = dateIso.split("-")
    if (parts.size != 3) return ""
    val cal = Calendar.getInstance()
    cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
    val name = SimpleDateFormat("EEE", Locale("pt", "BR")).format(cal.time)
    return name.replace(".", "").uppercase(Locale("pt", "BR")).take(3)
}

object WeatherApi {
    private fun getJson(urlText: String): JSONObject {
        val connection = (URL(urlText).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "FLIP-Android (open source desk clock)")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val body = BufferedReader(InputStreamReader(connection.inputStream, "UTF-8"))
                .use { it.readText() }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    fun searchCities(query: String): List<City> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val json = getJson(
            "https://geocoding-api.open-meteo.com/v1/search" +
                "?name=$encoded&count=6&language=pt&format=json"
        )
        val results = json.optJSONArray("results") ?: return emptyList()
        val cities = mutableListOf<City>()
        for (i in 0 until results.length()) {
            val item = results.getJSONObject(i)
            cities.add(
                City(
                    name = item.getString("name"),
                    region = item.optString("admin1", ""),
                    country = item.optString("country", ""),
                    latitude = item.getDouble("latitude"),
                    longitude = item.getDouble("longitude")
                )
            )
        }
        return cities
    }

    fun fetchForecastRaw(city: City): String {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${city.latitude}&longitude=${city.longitude}" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,weather_code" +
            "&temperature_unit=celsius&wind_speed_unit=kmh&timezone=auto&forecast_days=3"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "FLIP-Android (open source desk clock)")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return BufferedReader(InputStreamReader(connection.inputStream, "UTF-8"))
                .use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun parseForecast(raw: String, fetchedAtMillis: Long): WeatherData {
        val json = JSONObject(raw)
        val current = json.getJSONObject("current")
        val daily = json.getJSONObject("daily")
        val dates = daily.getJSONArray("time")
        val maxes = daily.getJSONArray("temperature_2m_max")
        val mins = daily.getJSONArray("temperature_2m_min")
        val codes = daily.getJSONArray("weather_code")
        if (dates.length() < 3 || maxes.length() < 3 || mins.length() < 3 || codes.length() < 3) {
            throw IllegalStateException("Resposta incompleta da Open-Meteo")
        }
        val nextDays = (1..2).map { index ->
            DayForecast(
                dateIso = dates.getString(index),
                weatherCode = codes.getInt(index),
                tempMax = maxes.getDouble(index),
                tempMin = mins.getDouble(index)
            )
        }
        return WeatherData(
            temperature = current.getDouble("temperature_2m"),
            humidity = current.getInt("relative_humidity_2m"),
            apparentTemperature = current.getDouble("apparent_temperature"),
            isDay = current.getInt("is_day") == 1,
            weatherCode = current.getInt("weather_code"),
            todayMax = maxes.getDouble(0),
            todayMin = mins.getDouble(0),
            nextDays = nextDays,
            fetchedAtMillis = fetchedAtMillis
        )
    }
}

class WeatherStore(context: Context) {
    private val prefs = context.getSharedPreferences("flip_weather", Context.MODE_PRIVATE)

    fun saveCity(city: City) {
        prefs.edit()
            .putString("city_name", city.name)
            .putString("city_region", city.region)
            .putString("city_country", city.country)
            .putString("city_lat", city.latitude.toString())
            .putString("city_lon", city.longitude.toString())
            .remove("forecast_raw")
            .remove("forecast_at")
            .apply()
    }

    fun loadCity(): City? {
        val name = prefs.getString("city_name", null) ?: return null
        val lat = prefs.getString("city_lat", null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString("city_lon", null)?.toDoubleOrNull() ?: return null
        return City(
            name = name,
            region = prefs.getString("city_region", "") ?: "",
            country = prefs.getString("city_country", "") ?: "",
            latitude = lat,
            longitude = lon
        )
    }

    fun saveForecast(raw: String, fetchedAtMillis: Long) {
        prefs.edit()
            .putString("forecast_raw", raw)
            .putLong("forecast_at", fetchedAtMillis)
            .apply()
    }

    fun loadCached(): WeatherData? {
        val raw = prefs.getString("forecast_raw", null) ?: return null
        val at = prefs.getLong("forecast_at", 0L)
        if (at == 0L) return null
        return try {
            WeatherApi.parseForecast(raw, at)
        } catch (e: Exception) {
            null
        }
    }
}
