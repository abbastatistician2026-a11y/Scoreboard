package com.gamenight.scorer.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class Piece(
    val x: Float, val phase: Float, val cycles: Int, val size: Float, val color: Color, val spin: Float,
)

/** Falling confetti, drawn on a Canvas. The animation loops forever. */
@Composable
fun Confetti(modifier: Modifier = Modifier.fillMaxSize()) {
    val colors = listOf(
        Color(0xFFFFD54F), Color(0xFFFF5252), Color(0xFF40C4FF), Color(0xFF69F0AE),
        Color(0xFFE040FB), Color(0xFFFFFFFF), Color(0xFFFFAB40),
    )
    val pieces = remember {
        List(140) {
            Piece(
                x = Random.nextFloat(), phase = Random.nextFloat(), cycles = Random.nextInt(1, 4),
                size = 10f + Random.nextFloat() * 14f, color = colors.random(), spin = 180f + Random.nextFloat() * 540f,
            )
        }
    }
    val t by rememberInfiniteTransition(label = "confetti").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    Canvas(modifier) {
        pieces.forEach { p ->
            val progress = (p.phase + t * p.cycles) % 1f
            val y = progress * (size.height + 60f) - 30f
            val x = p.x * size.width + sin((t * p.cycles + p.phase) * 2 * PI).toFloat() * 30f
            rotate(degrees = t * p.spin * p.cycles, pivot = Offset(x, y)) {
                drawRect(p.color, topLeft = Offset(x - p.size / 2, y - p.size / 2), size = Size(p.size, p.size * 0.55f))
            }
        }
    }
}
