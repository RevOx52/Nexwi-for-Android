package com.revox.messenger

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun NexwiSplashScreen(onFinished: () -> Unit) {
    val firstLine = remember { Animatable(0f) }
    val secondLine = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.82f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        logoScale.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        firstLine.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        delay(90)
        secondLine.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        wordmarkAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        delay(280)
        fade.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(Color(0xFF050505)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Canvas(
                Modifier.size(112.dp).graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                }
            ) {
                val inset = size.minDimension * 0.19f
                val topLeft = Offset(inset, inset)
                val bottomRight = Offset(size.width - inset, size.height - inset)
                val topRight = Offset(size.width - inset, inset)
                val bottomLeft = Offset(inset, size.height - inset)

                drawCircle(
                    color = Color.White.copy(alpha = 0.045f),
                    radius = size.minDimension * 0.49f
                )

                fun drawAnimatedLine(start: Offset, end: Offset, progress: Float) {
                    if (progress <= 0f) return
                    val currentEnd = Offset(
                        start.x + (end.x - start.x) * progress,
                        start.y + (end.y - start.y) * progress
                    )
                    drawLine(
                        Color.White.copy(alpha = 0.12f),
                        start,
                        currentEnd,
                        22.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        Color.White,
                        start,
                        currentEnd,
                        6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                drawAnimatedLine(topLeft, bottomRight, firstLine.value)
                drawAnimatedLine(topRight, bottomLeft, secondLine.value)
            }

            Text(
                text = "NEXWI",
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkAlpha.value
                },
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 7.sp
            )
        }
    }
}
