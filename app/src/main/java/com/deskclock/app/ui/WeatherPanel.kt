package com.deskclock.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deskclock.app.weather.City
import com.deskclock.app.weather.WeatherData
import com.deskclock.app.weather.WeatherKind
import com.deskclock.app.weather.weatherDescription
import com.deskclock.app.weather.weatherKind
import com.deskclock.app.weather.weekdayAbbrevPt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val TempColor = Color(0xFFF5F5F5)
private val IconColor = Color(0xFFE8BD72)
private val SecondaryColor = Color(0xFFA3A3A3)
private val RainColor = Color(0xFF8FA6B8)

@Composable
fun WeatherPanel(
    city: City?,
    weather: WeatherData?,
    statusText: String?,
    isStaleCache: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.clickable { onClick() }.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(9f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (city == null) {
                Text("CLIMA", color = SecondaryColor, fontSize = 13.sp, letterSpacing = 3.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Toque para\nescolher a cidade",
                    color = SecondaryColor,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 19.sp
                )
            } else if (weather == null) {
                Text(
                    city.name.uppercase(Locale("pt", "BR")),
                    color = SecondaryColor,
                    fontSize = 13.sp,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    statusText ?: "Clima indisponível",
                    color = SecondaryColor,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp
                )
            } else {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val tempFont = (maxWidth.value * 0.54f).coerceIn(38f, 88f).sp
                    val iconSize = (maxWidth.value * 0.46f).coerceIn(46f, 84f).dp
                    val cityFont = (maxWidth.value * 0.095f).coerceIn(12f, 17f).sp
                    val descFont = (maxWidth.value * 0.105f).coerceIn(13f, 18f).sp
                    val secondaryFont = (maxWidth.value * 0.09f).coerceIn(12f, 16f).sp
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            city.name.uppercase(Locale("pt", "BR")),
                            color = SecondaryColor,
                            fontSize = cityFont,
                            letterSpacing = 1.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                        Spacer(Modifier.height(8.dp))
                        WeatherIcon(
                            kind = weatherKind(weather.weatherCode, weather.isDay),
                            modifier = Modifier.size(iconSize)
                        )
                        Text(
                            "${weather.temperature.roundToInt()}°",
                            color = TempColor,
                            fontSize = tempFont,
                            fontWeight = FontWeight.Light,
                            lineHeight = tempFont
                        )
                        Text(
                            weatherDescription(weather.weatherCode, weather.isDay),
                            color = TempColor,
                            fontSize = descFont,
                            textAlign = TextAlign.Center,
                            lineHeight = descFont * 1.2f
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("SENSAÇÃO", color = SecondaryColor,
                                    fontSize = 9.sp, letterSpacing = 1.sp)
                                Text("${weather.apparentTemperature.roundToInt()}°",
                                    color = TempColor, fontSize = secondaryFont)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("UMIDADE", color = SecondaryColor,
                                    fontSize = 9.sp, letterSpacing = 1.sp)
                                Text("${weather.humidity}%",
                                    color = TempColor, fontSize = secondaryFont)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${weather.todayMin.roundToInt()}°  /  ${weather.todayMax.roundToInt()}°",
                            color = SecondaryColor,
                            fontSize = secondaryFont
                        )
                        Spacer(Modifier.height(8.dp))
                        val updated = SimpleDateFormat("HH:mm", Locale("pt", "BR"))
                            .format(Date(weather.fetchedAtMillis))
                        Text(
                            if (isStaleCache) "Dados salvos · $updated" else "Atualizado $updated",
                            color = SecondaryColor,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Open-Meteo · CC BY 4.0",
                            color = SecondaryColor,
                            fontSize = 9.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        // Prévia compacta dos próximos dois dias (10% da altura).
        if (weather != null) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                weather.nextDays.forEach { day ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            weekdayAbbrevPt(day.dateIso),
                            color = SecondaryColor,
                            fontSize = 11.sp,
                            lineHeight = 12.sp,
                            letterSpacing = 1.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WeatherIcon(
                                kind = weatherKind(day.weatherCode, true),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                " ${day.tempMin.roundToInt()}°/${day.tempMax.roundToInt()}°",
                                color = TempColor,
                                fontSize = 14.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
fun WeatherIcon(kind: WeatherKind, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = (w * 0.045f).coerceAtLeast(1.2f)
        val gold = IconColor
        val grey = SecondaryColor
        val rain = RainColor

        fun sun(cx: Float, cy: Float, r: Float) {
            drawCircle(gold, radius = r, center = Offset(cx, cy), style = Stroke(stroke))
            for (i in 0 until 8) {
                val angle = Math.toRadians((i * 45).toDouble())
                val x1 = cx + (r * 1.35f * cos(angle)).toFloat()
                val y1 = cy + (r * 1.35f * sin(angle)).toFloat()
                val x2 = cx + (r * 1.8f * cos(angle)).toFloat()
                val y2 = cy + (r * 1.8f * sin(angle)).toFloat()
                drawLine(gold, Offset(x1, y1), Offset(x2, y2), strokeWidth = stroke)
            }
        }

        fun cloud(cx: Float, cy: Float, scale: Float, color: Color) {
            val path = Path().apply {
                moveTo(cx - 0.34f * scale, cy + 0.16f * scale)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        cx - 0.36f * scale, cy - 0.10f * scale,
                        cx - 0.02f * scale, cy + 0.18f * scale
                    ),
                    startAngleDegrees = 90f, sweepAngleDegrees = 180f, forceMoveTo = false
                )
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        cx - 0.20f * scale, cy - 0.30f * scale,
                        cx + 0.22f * scale, cy + 0.14f * scale
                    ),
                    startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = false
                )
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        cx + 0.04f * scale, cy - 0.08f * scale,
                        cx + 0.38f * scale, cy + 0.18f * scale
                    ),
                    startAngleDegrees = 270f, sweepAngleDegrees = 180f, forceMoveTo = false
                )
                close()
            }
            drawPath(path, color, style = Stroke(stroke))
        }

        fun rainLines(count: Int, top: Float) {
            val spacing = w / (count + 1)
            for (i in 1..count) {
                val x = spacing * i
                drawLine(
                    rain,
                    Offset(x, top),
                    Offset(x - w * 0.06f, top + h * 0.18f),
                    strokeWidth = stroke
                )
            }
        }

        when (kind) {
            WeatherKind.CLEAR_DAY -> sun(w * 0.5f, h * 0.5f, w * 0.20f)
            WeatherKind.CLEAR_NIGHT -> {
                val path = Path().apply {
                    arcTo(
                        rect = androidx.compose.ui.geometry.Rect(
                            w * 0.22f, h * 0.18f, w * 0.82f, h * 0.82f
                        ),
                        startAngleDegrees = 60f, sweepAngleDegrees = 240f, forceMoveTo = true
                    )
                    arcTo(
                        rect = androidx.compose.ui.geometry.Rect(
                            w * 0.42f, h * 0.10f, w * 0.95f, h * 0.72f
                        ),
                        startAngleDegrees = 300f, sweepAngleDegrees = -220f, forceMoveTo = false
                    )
                    close()
                }
                drawPath(path, gold, style = Stroke(stroke))
            }
            WeatherKind.PARTLY_CLOUDY -> {
                sun(w * 0.34f, h * 0.32f, w * 0.13f)
                cloud(w * 0.56f, h * 0.62f, w * 0.85f, grey)
            }
            WeatherKind.CLOUDY -> cloud(w * 0.5f, h * 0.5f, w * 1.05f, grey)
            WeatherKind.FOG -> {
                cloud(w * 0.5f, h * 0.38f, w * 0.9f, grey)
                for (i in 0..2) {
                    val y = h * (0.68f + i * 0.12f)
                    drawLine(
                        grey, Offset(w * 0.24f, y), Offset(w * 0.76f, y),
                        strokeWidth = stroke
                    )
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
                val bolt = Path().apply {
                    moveTo(w * 0.56f, h * 0.58f)
                    lineTo(w * 0.42f, h * 0.82f)
                    lineTo(w * 0.53f, h * 0.82f)
                    lineTo(w * 0.44f, h * 0.98f)
                    lineTo(w * 0.66f, h * 0.72f)
                    lineTo(w * 0.54f, h * 0.72f)
                    close()
                }
                drawPath(bolt, gold, style = Stroke(stroke))
            }
            WeatherKind.SNOW -> {
                cloud(w * 0.5f, h * 0.34f, w * 0.95f, grey)
                for (i in 1..3) {
                    val cx = w * (0.25f * i)
                    val cy = h * 0.78f
                    val r = w * 0.06f
                    drawLine(grey, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = stroke)
                    drawLine(grey, Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = stroke)
                    drawLine(
                        grey, Offset(cx - r * 0.7f, cy - r * 0.7f),
                        Offset(cx + r * 0.7f, cy + r * 0.7f), strokeWidth = stroke
                    )
                    drawLine(
                        grey, Offset(cx - r * 0.7f, cy + r * 0.7f),
                        Offset(cx + r * 0.7f, cy - r * 0.7f), strokeWidth = stroke
                    )
                }
            }
        }
    }
}
