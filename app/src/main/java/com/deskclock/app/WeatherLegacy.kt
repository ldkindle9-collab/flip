package com.deskclock.app

import android.content.Context
import android.os.Build
import org.conscrypt.Conscrypt
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import java.security.Provider
import java.security.Security
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLPeerUnverifiedException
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
 * TLS seguro no API 16: o diagnóstico no Diamond_Lite provou que a pilha
 * do Android 4.1 só oferece cifras CBC/SHA-1, recusadas com
 * handshake_failure pelos servidores atuais. Por isso, em API < 21,
 * embarcamos o Conscrypt 2.5.2 (pilha TLS moderna, cifras GCM/ChaCha).
 * A confiança continua sendo a do sistema somada à raiz ISRG Root X1
 * (Let's Encrypt, ausente no Android 4.1) embarcada: nenhuma validação
 * é removida e nenhum certificado inválido é aceito.
 */
object SecureTls {
    @Volatile private var factory: SSLSocketFactory? = null
    @Volatile private var providerDescription: String = "não inicializado"

    fun describe(): String = providerDescription

    /**
     * Instala o Conscrypt como provedor principal somente em Android
     * antigo. Retorna o provedor instalado, ou null para usar a pilha
     * do sistema (API >= 21 ou falha ao carregar a biblioteca nativa).
     */
    private fun installConscryptIfLegacy(): Provider? {
        if (Build.VERSION.SDK_INT >= 21) {
            providerDescription = "pilha do sistema (API ${Build.VERSION.SDK_INT})"
            return null
        }
        return try {
            val provider = Conscrypt.newProvider()
            Security.insertProviderAt(provider, 1)
            providerDescription =
                "Conscrypt embarcado (${provider.name} ${provider.version})"
            provider
        } catch (e: Throwable) {
            providerDescription =
                "Conscrypt indisponível (${e.javaClass.simpleName}); pilha do sistema"
            null
        }
    }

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
            // Trust managers criados antes de instalar o Conscrypt, para
            // preservar exatamente a confiança do sistema + ISRG embarcada.
            val provider = installConscryptIfLegacy()
            val sslContext = if (provider != null) {
                SSLContext.getInstance("TLS", provider)
            } else {
                try {
                    SSLContext.getInstance("TLSv1.2")
                } catch (e: Exception) {
                    SSLContext.getInstance("TLS")
                }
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
            // SNI explícito: sem ele o servidor pode recusar ou entregar
            // certificado de outro nome. Validação continua ativa.
            if (socket is SSLSocket) {
                try {
                    Conscrypt.setHostname(socket, host)
                } catch (e: Throwable) {
                    try {
                        val method =
                            socket.javaClass.getMethod("setHostname", String::class.java)
                        method.invoke(socket, host)
                    } catch (ignored: Exception) {
                        // Sem SNI disponível nesta pilha.
                    }
                }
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
    /**
     * HTTPS manual sobre SSLSocket: no Android 4.1 o HttpsURLConnection
     * cria o socket sem informar o hostname à fábrica, o que impede o
     * SNI com a pilha embarcada. Aqui o socket nasce com hostname (SNI),
     * o handshake valida a cadeia (sistema + ISRG) e o hostname é
     * verificado explicitamente antes de qualquer dado ser aceito.
     */
    private fun getText(context: Context, urlText: String): String {
        val url = URL(urlText)
        require(url.protocol == "https") { "Somente HTTPS" }
        val host = url.host
        val port = if (url.port == -1) 443 else url.port
        val path = StringBuilder()
            .append(if (url.path.isNullOrEmpty()) "/" else url.path)
            .apply { if (url.query != null) append('?').append(url.query) }
            .toString()
        val plain = Socket()
        plain.connect(InetSocketAddress(host, port), 12000)
        var ssl: SSLSocket? = null
        try {
            ssl = SecureTls.socketFactory(context)
                .createSocket(plain, host, port, true) as SSLSocket
            ssl.soTimeout = 12000
            ssl.startHandshake()
            val verified = HttpsURLConnection.getDefaultHostnameVerifier()
                .verify(host, ssl.session)
            if (!verified) {
                throw SSLPeerUnverifiedException(
                    "Hostname verification failed: $host"
                )
            }
            val request = "GET $path HTTP/1.1\r\n" +
                "Host: $host\r\n" +
                "Accept: application/json\r\n" +
                "Accept-Encoding: identity\r\n" +
                "User-Agent: FLIP-Android (open source desk clock)\r\n" +
                "Connection: close\r\n\r\n"
            ssl.outputStream.write(request.toByteArray(Charsets.UTF_8))
            ssl.outputStream.flush()
            val input = BufferedInputStream(ssl.inputStream)
            val statusLine = readLine(input)
                ?: throw IllegalStateException("Resposta vazia")
            val code = statusLine.split(' ').getOrNull(1)?.toIntOrNull()
                ?: throw IllegalStateException("Resposta inválida: $statusLine")
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val sep = line.indexOf(':')
                if (sep > 0) {
                    headers[line.substring(0, sep).trim().lowercase(Locale.US)] =
                        line.substring(sep + 1).trim()
                }
            }
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val body = when {
                headers["transfer-encoding"]?.contains("chunked") == true ->
                    readChunked(input)
                headers["content-length"] != null ->
                    readExactly(input, headers.getValue("content-length").toInt())
                else -> readToEnd(input)
            }
            return String(body, Charsets.UTF_8)
        } finally {
            try {
                ssl?.close()
            } catch (e: Exception) {
                // fechamento da conexão do clima
            }
            try {
                plain.close()
            } catch (e: Exception) {
                // idem
            }
        }
    }

    private fun readLine(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (out.size() == 0) null
                else String(out.toByteArray(), Charsets.UTF_8)
            }
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    private fun readExactly(input: InputStream, count: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var remaining = count
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (read == -1) break
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }

    private fun readChunked(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        while (true) {
            val sizeLine = readLine(input) ?: break
            val size = sizeLine.substringBefore(';').trim()
                .toIntOrNull(16) ?: break
            if (size == 0) {
                // Consome trailers até a linha vazia.
                while (true) {
                    val trailer = readLine(input) ?: break
                    if (trailer.isEmpty()) break
                }
                break
            }
            out.write(readExactly(input, size))
            readLine(input) // CRLF após cada chunk
        }
        return out.toByteArray()
    }

    private fun readToEnd(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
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
