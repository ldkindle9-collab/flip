package com.deskclock.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.deskclock.app.weather.City
import com.deskclock.app.weather.WeatherApi
import com.deskclock.app.weather.WeatherData
import com.deskclock.app.weather.WeatherStore
import com.deskclock.app.weather.WeatherConfig

internal val Background = Color(0xFF030405)
internal val Plate = Color(0xFF000000)
internal val PlateEdge = Color(0xFF191B20)
internal val MainText = Color(0xFFF5F5F5)
internal val SecondaryText = Color(0xFFA3A3A3)

@Composable
fun ClockScreen() {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var showSettings by remember { mutableStateOf(false) }
    var showCitySearch by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val store = remember { WeatherStore(context) }
    var city by remember { mutableStateOf(store.loadCity()) }
    var weather by remember { mutableStateOf(store.loadCached()) }
    var weatherStatus by remember { mutableStateOf<String?>(null) }
    var isStaleCache by remember { mutableStateOf(false) }
    var weatherInFlight by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun refreshWeather(force: Boolean = false) {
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
        scope.launch {
            try {
                val raw = withContext(Dispatchers.IO) { WeatherApi.fetchForecastRaw(currentCity) }
                val fetchedAt = System.currentTimeMillis()
                val parsed = WeatherApi.parseForecast(raw, fetchedAt)
                store.saveForecast(raw, fetchedAt)
                weather = parsed
                weatherStatus = null
                isStaleCache = false
            } catch (e: Exception) {
                android.util.Log.e("FLIP", "Falha clima", e)
                if (weather != null) {
                    isStaleCache = true
                } else {
                    weatherStatus = "Clima indisponível\nVerifique a conexão"
                }
            } finally {
                weatherInFlight = false
            }
        }
    }

    LaunchedEffect(city) {
        refreshWeather()
        while (true) {
            delay(WeatherConfig.REFRESH_MILLIS)
            refreshWeather()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshWeather()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            val millisToNextMinute = 60_000L - (System.currentTimeMillis() % 60_000L)
            delay(millisToNextMinute.coerceAtLeast(250L))
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { showSettings = true })
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(4f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Área principal: 10% da altura para dia/data (topo), 90% para o relógio.
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val locale = Locale("pt", "BR")
                val weekday = now.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                val month = now.month.getDisplayName(TextStyle.FULL, locale)
                val dateText = "$weekday | ${now.dayOfMonth} de $month de ${now.year}"
                    .uppercase(locale)
                val dateFontSize = (maxWidth.value / 22f).coerceIn(13f, 34f).sp
                Text(
                    text = dateText,
                    color = Color(0xFFD6D6D6),
                    fontSize = dateFontSize,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
            FlipClock(
                hour = now.hour.toString().padStart(2, '0'),
                minute = now.minute.toString().padStart(2, '0'),
                modifier = Modifier.fillMaxWidth().weight(9f)
            )
        }

        Spacer(Modifier.width(10.dp))
        Box(Modifier.width(1.dp).fillMaxHeight(0.78f).background(Color(0xFF24262B)))
        Spacer(Modifier.width(10.dp))
        WeatherPanel(
            city = city,
            weather = weather,
            statusText = weatherStatus,
            isStaleCache = isStaleCache,
            onClick = { showCitySearch = true },
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = Color(0xFF15181E),
            title = { Text("FLIP", color = MainText) },
            text = {
                Column {
                    Text(
                        "Cidade do clima: " + (city?.let { it.name + ", " + it.country }
                            ?: "não selecionada"),
                        color = SecondaryText
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Dados meteorológicos: Open-Meteo (CC BY 4.0)\n" +
                            "open-meteo.com — sem cadastro, sem rastreamento.",
                        color = SecondaryText,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showSettings = false
                    showCitySearch = true
                }) { Text("Alterar cidade", color = MainText) }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text("Fechar", color = MainText)
                }
            }
        )
    }

    if (showCitySearch) {
        CitySearchDialog(
            onDismiss = { showCitySearch = false },
            onCitySelected = { selected ->
                store.saveCity(selected)
                city = selected
                weather = null
                weatherStatus = "Carregando clima…"
                isStaleCache = false
                showCitySearch = false
            }
        )
    }
}

@Composable
private fun CitySearchDialog(
    onDismiss: () -> Unit,
    onCitySelected: (City) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<City>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF15181E),
        title = { Text("Cidade do clima", color = MainText) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Nome da cidade") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    enabled = !searching && query.isNotBlank(),
                    onClick = {
                        searching = true
                        message = null
                        scope.launch {
                            try {
                                val found = withContext(Dispatchers.IO) {
                                    WeatherApi.searchCities(query)
                                }
                                results = found
                                if (found.isEmpty()) message = "Cidade não encontrada."
                            } catch (e: Exception) {
                                message = "Busca indisponível. Verifique a conexão."
                            } finally {
                                searching = false
                            }
                        }
                    }
                ) { Text(if (searching) "Buscando…" else "Buscar", color = MainText) }
                message?.let { Text(it, color = SecondaryText, fontSize = 13.sp) }
                results.forEach { result ->
                    Text(
                        text = listOf(result.name, result.region, result.country)
                            .filter { it.isNotBlank() }.joinToString(", "),
                        color = MainText,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCitySelected(result) }
                            .padding(vertical = 10.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "A cidade é salva só neste aparelho. Nenhuma localização " +
                        "é enviada sem você escolher.",
                    color = SecondaryText,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = MainText) }
        }
    )
}
