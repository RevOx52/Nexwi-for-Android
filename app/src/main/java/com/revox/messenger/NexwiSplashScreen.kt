package com.revox.messenger

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun NexwiSplashScreen(onFinished: () -> Unit) {
    val firstLine = remember { Animatable(0f) }
    val secondLine = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        firstLine.animateTo(
            1f,
            tween(450, easing = FastOutSlowInEasing)
        )

        delay(80)

        secondLine.animateTo(
            1f,
            tween(450, easing = FastOutSlowInEasing)
        )

        // Полностью сформированный символ остаётся на экране.
        delay(220)

        fade.animateTo(
            0f,
            tween(300, easing = FastOutSlowInEasing)
        )

        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(116.dp)) {
            val inset = size.minDimension * 0.18f

            val topLeft = Offset(inset, inset)
            val bottomRight = Offset(
                size.width - inset,
                size.height - inset
            )
            val topRight = Offset(size.width - inset, inset)
            val bottomLeft = Offset(inset, size.height - inset)

            fun drawAnimatedLine(
                start: Offset,
                end: Offset,
                progress: Float
            ) {
                if (progress <= 0f) return

                val currentEnd = Offset(
                    start.x + (end.x - start.x) * progress,
                    start.y + (end.y - start.y) * progress
                )

                // Мягкий внешний свет.
                drawLine(
                    color = Color.White.copy(alpha = 0.13f),
                    start = start,
                    end = currentEnd,
                    strokeWidth = 23.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Основная световая линия.
                drawLine(
                    color = Color.White,
                    start = start,
                    end = currentEnd,
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawAnimatedLine(topLeft, bottomRight, firstLine.value)
            drawAnimatedLine(topRight, bottomLeft, secondLine.value)
        }
    }
}
