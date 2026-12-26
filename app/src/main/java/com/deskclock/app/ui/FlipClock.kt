package com.deskclock.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FlipClock(hour: String, minute: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        // Dígitos dimensionados pela área real: preencher os 80% do relógio
        // sem cortar, em qualquer tela/densidade.
        val spacing = 9.dp
        val colonWidth = maxWidth * 0.055f
        val plateWidth = (maxWidth - colonWidth - spacing * 3) / 4
        val plateHeight = maxHeight * 0.96f
        val digitFontSize = minOf(plateWidth.value * 1.38f, plateHeight.value * 1.18f).sp
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            FlipDigit(hour[0].toString(), digitFontSize, Modifier.weight(1f))
            FlipDigit(hour[1].toString(), digitFontSize, Modifier.weight(1f))
            Text(
                ":",
                color = MainText,
                fontSize = digitFontSize * 0.42f,
                fontWeight = FontWeight.Light,
                modifier = Modifier.width(colonWidth),
                textAlign = TextAlign.Center
            )
            FlipDigit(minute[0].toString(), digitFontSize, Modifier.weight(1f))
            FlipDigit(minute[1].toString(), digitFontSize, Modifier.weight(1f))
        }
    }
}

@Composable
fun FlipDigit(value: String, digitFontSize: androidx.compose.ui.unit.TextUnit, modifier: Modifier = Modifier) {
    var previous by remember { mutableStateOf(value) }
    var turning by remember { mutableStateOf(false) }

    LaunchedEffect(value) {
        if (previous != value) {
            turning = true
            kotlinx.coroutines.delay(175)
            previous = value
            turning = false
        }
    }

    val rotation by animateFloatAsState(
        targetValue = if (turning) -88f else 0f,
        animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing),
        label = "flipRotation"
    )

    Box(
        modifier = modifier
            .fillMaxHeight(0.96f)
            .clip(RoundedCornerShape(7.dp))
            .background(Plate)
            .graphicsLayer {
                rotationX = rotation
                cameraDistance = 18f * density
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = value,
            color = MainText,
            fontSize = digitFontSize,
            lineHeight = digitFontSize * 1.02f,
            fontWeight = FontWeight.Light,
            fontFamily = FontFamily.SansSerif,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.Center)
                .background(Color(0xFF24262B))
        )
    }
}
