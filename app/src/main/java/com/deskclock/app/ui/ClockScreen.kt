package com.deskclock.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

internal val Background = Color(0xFF030405)
internal val Plate = Color(0xFF000000)
internal val PlateEdge = Color(0xFF191B20)
internal val MainText = Color(0xFFF5F5F5)
internal val SecondaryText = Color(0xFFA3A3A3)

@Composable
fun ClockScreen() {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var showSettings by remember { mutableStateOf(false) }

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
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(4f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            FlipClock(
                hour = now.hour.toString().padStart(2, '0'),
                minute = now.minute.toString().padStart(2, '0'),
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            val weekday = now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("pt", "BR"))
                .replaceFirstChar { it.uppercase(Locale("pt", "BR")) }
            Text(
                text = "${now.dayOfMonth.toString().padStart(2, '0')}/${now.monthValue.toString().padStart(2, '0')} - $weekday",
                color = SecondaryText,
                fontSize = 19.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        Spacer(Modifier.width(18.dp))
        Box(Modifier.width(1.dp).fillMaxHeight(0.78f).background(Color(0xFF24262B)))
        Spacer(Modifier.width(18.dp))
        WeatherPlaceholder(Modifier.weight(1f).fillMaxHeight())
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = Color(0xFF15181E),
            title = { Text("Desk Clock", color = MainText) },
            text = { Text("Configurações serão adicionadas na próxima etapa.", color = SecondaryText) },
            confirmButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text("Fechar", color = MainText)
                }
            }
        )
    }
}

@Composable
private fun WeatherPlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("CLIMA", color = SecondaryText, fontSize = 11.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(12.dp))
        Text("--°", color = MainText, fontSize = 42.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(8.dp))
        Text("Aguardando localização", color = SecondaryText, fontSize = 11.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Text("MIN   --°", color = SecondaryText, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Text("MAX   --°", color = SecondaryText, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Text("UMID.  --%", color = SecondaryText, fontSize = 12.sp)
    }
}
