package dev.nexus.library.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.nexus.library.core.designsystem.theme.NexusColors

/**
 * Fondo de toda la app. [accent] suele ser el color dominante de la carátula enfocada;
 * cambia con una transición suave para dar la sensación de “ambiente” de consola.
 */
@Composable
fun NexusBackground(
    accent: Color = NexusColors.Accent,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val animatedAccent by animateColorAsState(accent, animationSpec = tween(700), label = "bgAccent")
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NexusColors.Background)
            .background(
                Brush.radialGradient(
                    colors = listOf(animatedAccent.copy(alpha = 0.35f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(0f, 0f),
                    radius = 1800f,
                ),
            )
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to NexusColors.Void.copy(alpha = 0.85f),
                ),
            ),
        content = content,
    )
}
