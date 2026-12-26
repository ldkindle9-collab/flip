package com.deskclock.app

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

data class City(
    val name: String, val region: String, val country: String,
    val latitude: Double, val longitude: Double
)

data class DayForecast(
    val dateIso: String, val weatherCode: Int,
    val tempMax: Double, val tempMin: Double
)

data class WeatherData(
    val temperature: Double, val humidity: Int,
    val apparentTemperature: Double, val isDay: Boolean,
    val weatherCode: Int, val todayMax: Double, val todayMin: Double,
    val nextDays: List<DayForecast>, val fetchedAtMillis: Long
)

object WeatherConfig {
    const val REFRESH_MINUTES = 5L
    const val REFRESH_MILLIS = REFRESH_MINUTES * 60L * 1000L
}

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

/**
 * TLS seguro no API 16: habilita TLS 1.2 (existe, mas vem desligado) e
 * acrescenta a raiz ISRG Root X1 (Let's Encrypt, ausente no Android 4.1)
 * como confiança adicional, sem remover a validação do sistema e sem
 * aceitar certificados inválidos.
 */
object SecureTls {
    @Volatile private var factory: SSLSocketFactory? = null

    fun socketFactory(context: Context): SSLSocketFactory {
        factory?.let { return it }
        synchronized(this) {
            factory?.let { return it }
            val systemTm = trustManager(null)
            val bundledTm = try {
                val certFactory = CertificateFactory.getInstance("X.509")
                val input: InputStream =
                    context.resources.openRawResource(R.raw.isrg_root_x1)
                val cert = input.use { certFactory.generateCertificate(it) }
                val keyStore = KeyStore.getInstance(KeyStore.getDefaultType())
                keyStore.load(null, null)
                keyStore.setCertificateEntry("isrg-root-x1", cert)
                trustManager(keyStore)
            } catch (e: Exception) {
                null
            }
            val composite = CompositeTrustManager(systemTm, bundledTm)
            val sslContext = try {
                SSLContext.getInstance("TLSv1.2")
            } catch (e: Exception) {
                SSLContext.getInstance("TLS")
            }
            sslContext.init(null, arrayOf<TrustManager>(composite), null)
            val wrapped = Tls12SocketFactory(sslContext.socketFactory)
            factory = wrapped
            return wrapped
        }
    }

    private fun trustManager(keyStore: KeyStore?): X509TrustManager {
        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        tmf.init(keyStore)
        return tmf.trustManagers.filterIsInstance<X509TrustManager>().first()
    }

    private class CompositeTrustManager(
        private val primary: X509TrustManager,
        private val secondary: X509TrustManager?
    ) : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
            primary.checkClientTrusted(chain, authType)
        }

        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            try {
                primary.checkServerTrusted(chain, authType)
            } catch (e: CertificateException) {
                val fallback = secondary ?: throw e
                fallback.checkServerTrusted(chain, authType)
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> {
            val issuers = primary.acceptedIssuers.toMutableList()
            secondary?.acceptedIssuers?.let { issuers.addAll(it) }
            return issuers.toTypedArray()
        }
    }

    private class Tls12SocketFactory(
        private val delegate: SSLSocketFactory
    ) : SSLSocketFactory() {
        private fun enable(socket: Socket): Socket {
            if (socket is SSLSocket) {
                val supported = socket.supportedProtocols
                val enabled = supported.filter {
                    it == "TLSv1.2" || it == "TLSv1.3"
                }
                if (enabled.isNotEmpty()) {
                    socket.enabledProtocols = enabled.toTypedArray()
                }
                val strongCiphers = socket.supportedCipherSuites.filter { cipher ->
                    !cipher.contains("NULL") && !cipher.contains("anon") &&
                        !cipher.contains("RC4") && !cipher.contains("DES") &&
                        !cipher.contains("MD5") && !cipher.contains("EXPORT")
                }
                if (strongCiphers.isNotEmpty()) {
                    socket.enabledCipherSuites = strongCiphers.toTypedArray()
                }
            }
            return socket
        }

        override fun getDefaultCipherSuites(): Array<String> =
            delegate.defaultCipherSuites
        override fun getSupportedCipherSuites(): Array<String> =
            delegate.supportedCipherSuites
        override fun createSocket(): Socket = enable(delegate.createSocket())
        override fun createSocket(s: Socket, host: String, port: Int, autoClose: Boolean): Socket {
            val socket = delegate.createSocket(s, host, port, autoClose)
            // SNI no API 16: método interno do socket OpenSSL/Conscrypt.
            try {
                val method = socket.javaClass.getMethod("setHostname", String::class.java)
                method.invoke(socket, host)
            } catch (e: Exception) {
                // Sem SNI disponível; validação de certificado continua ativa.
            }
            return enable(socket)
        }
        override fun createSocket(host: String, port: Int): Socket =
            enable(delegate.createSocket(host, port))
        override fun createSocket(
            host: String, port: Int, localHost: InetAddress, localPort: Int
        ): Socket = enable(delegate.createSocket(host, port, localHost, localPort))
        override fun createSocket(address: InetAddress, port: Int): Socket =
            enable(delegate.createSocket(address, port))
        override fun createSocket(
            address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int
        ): Socket = enable(delegate.createSocket(address, port, localAddress, localPort))
    }
}

object WeatherApi {
    private fun getText(context: Context, urlText: String): String {
        val connection = URL(urlText).openConnection() as HttpsURLConnection
        connection.sslSocketFactory = SecureTls.socketFactory(context)
        connection.requestMethod = "GET"
        connection.connectTimeout = 12000
        connection.readTimeout = 12000
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "FLIP-Android (open source desk clock)")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return BufferedReader(InputStreamReader(connection.inputStream, "UTF-8"))
                .use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun searchCities(context: Context, query: String): List<City> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val json = JSONObject(
            getText(
                context,
                "https://geocoding-api.open-meteo.com/v1/search" +
                    "?name=$encoded&count=6&language=pt&format=json"
            )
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

    fun fetchForecastRaw(context: Context, city: City): String {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${city.latitude}&longitude=${city.longitude}" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,weather_code" +
            "&temperature_unit=celsius&wind_speed_unit=kmh&timezone=auto&forecast_days=3"
        return getText(context, url)
    }

    fun parseForecast(raw: String, fetchedAtMillis: Long): WeatherData {
        val json = JSONObject(raw)
        val current = json.getJSONObject("current")
        val daily = json.getJSONObject("daily")
        val dates = daily.getJSONArray("time")
        val maxes = daily.getJSONArray("temperature_2m_max")
        val mins = daily.getJSONArray("temperature_2m_min")
        val codes = daily.getJSONArray("weather_code")
        if (dates.length() < 3 || maxes.length() < 3 ||
            mins.length() < 3 || codes.length() < 3
        ) {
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
            .commit()
    }

    fun loadCity(): City? {
        val name = prefs.getString("city_name", null) ?: return null
        val lat = prefs.getString("city_lat", null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString("city_lon", null)?.toDoubleOrNull() ?: return null
        return City(
            name,
            prefs.getString("city_region", "") ?: "",
            prefs.getString("city_country", "") ?: "",
            lat, lon
        )
    }

    fun saveForecast(raw: String, fetchedAtMillis: Long) {
        prefs.edit()
            .putString("forecast_raw", raw)
            .putLong("forecast_at", fetchedAtMillis)
            .commit()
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


fun weatherErrorLabel(e: Exception): String {
    val name = e.javaClass.simpleName
    val message = e.message ?: ""
    return when {
        e is java.net.UnknownHostException -> "Falha de DNS"
        e is java.net.SocketTimeoutException -> "Tempo esgotado (timeout)"
        e is java.net.ConnectException -> "Falha de conexão"
        name.contains("Certificate") || message.contains("cert", true) ->
            "Falha de certificado TLS"
        e is javax.net.ssl.SSLHandshakeException -> "Falha TLS (handshake)"
        e is javax.net.ssl.SSLException -> "Falha TLS"
        message.startsWith("HTTP ") -> "Erro ${message} da API"
        e is org.json.JSONException -> "Resposta inválida da API"
        else -> "Clima indisponível ($name)"
    }
}
