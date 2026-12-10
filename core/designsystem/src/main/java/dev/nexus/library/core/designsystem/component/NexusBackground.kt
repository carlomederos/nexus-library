package dev.nexus.library.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import dev.nexus.library.core.designsystem.theme.NexusColors
import kotlin.math.max

/**
 * Fondo de toda la app: dos auroras que se desplazan despacio (una toma el color del juego enfocado)
 * sobre una cuadrícula en perspectiva que avanza, como el suelo de un escenario.
 * Respeta la escala de animaciones del sistema: con animaciones desactivadas queda quieto.
 */
@Composable
fun NexusBackground(
    accent: Color = NexusColors.Accent,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val animatedAccent by animateColorAsState(accent, animationSpec = tween(900), label = "bgAccent")
    val transition = rememberInfiniteTransition(label = "background")
    val drift by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(16_000, easing = LinearEasing), RepeatMode.Reverse), label = "drift",
    )
    val travel by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(4_000, easing = LinearEasing)), label = "gridTravel",
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NexusColors.Background)
            .drawBehind {
                val w = size.width
                val h = size.height
                val reach = max(w, h)
                drawRect(
                    Brush.radialGradient(
                        listOf(animatedAccent.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(w * (0.08f + 0.3f * drift), h * (0.02f + 0.12f * drift)),
                        radius = reach * 0.62f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(NexusColors.GlowCyan.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(w * (0.95f - 0.25f * drift), h * 0.95f),
                        radius = reach * 0.5f,
                    ),
                )
                drawPerspectiveGrid(animatedAccent, travel)
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 1f to NexusColors.Void.copy(alpha = 0.75f)))
            },
        content = content,
    )
}

private fun DrawScope.drawPerspectiveGrid(tint: Color, travel: Float) {
    val horizon = size.height * 0.58f
    val floor = size.height - horizon
    val color = lerpToGlow(tint)
    val stroke = 1f * density
    // Líneas horizontales: más juntas cerca del horizonte, avanzan hacia el espectador.
    val rows = 9
    for (i in 0 until rows) {
        val p = (i + travel) / rows
        val y = horizon + floor * p * p
        drawLine(color.copy(alpha = 0.10f * p), Offset(0f, y), Offset(size.width, y), stroke)
    }
    // Líneas que convergen en el punto de fuga.
    val vanishing = Offset(size.width / 2, horizon - floor * 0.6f)
    val columns = 14
    for (i in -columns..columns) {
        val bottomX = size.width / 2 + i * size.width / columns
        val t = (horizon - vanishing.y) / (size.height - vanishing.y)
        val top = Offset(vanishing.x + (bottomX - vanishing.x) * t, horizon)
        drawLine(
            Brush.verticalGradient(listOf(Color.Transparent, color.copy(alpha = 0.09f)), startY = horizon, endY = size.height),
            top, Offset(bottomX, size.height), stroke,
        )
    }
}

private fun lerpToGlow(tint: Color) = androidx.compose.ui.graphics.lerp(tint, NexusColors.GlowCyan, 0.5f)
