package dev.nexus.library.core.designsystem.theme

import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val NexusColorScheme = darkColorScheme(
    primary = NexusColors.Accent,
    onPrimary = NexusColors.TextPrimary,
    secondary = NexusColors.Glow,
    onSecondary = NexusColors.Void,
    background = NexusColors.Background,
    onBackground = NexusColors.TextPrimary,
    surface = NexusColors.Surface,
    onSurface = NexusColors.TextPrimary,
    surfaceVariant = NexusColors.SurfaceHigh,
    onSurfaceVariant = NexusColors.TextSecondary,
    outline = NexusColors.Outline,
    error = NexusColors.Danger,
)

/**
 * Con mando, el foco tiene que verse en toda la app: los botones, chips e interruptores de Material
 * se iluminan en verde menta al enfocarse (el valor por defecto es casi invisible sobre fondo oscuro).
 */
@OptIn(ExperimentalMaterial3Api::class)
private val FocusRipple = RippleConfiguration(
    color = NexusColors.Glow,
    rippleAlpha = RippleAlpha(draggedAlpha = 0.16f, focusedAlpha = 0.34f, hoveredAlpha = 0.08f, pressedAlpha = 0.24f),
)

/** Tema oscuro único: la app siempre se ve como “consola”. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NexusColorScheme,
        typography = NexusTypography,
    ) {
        CompositionLocalProvider(LocalRippleConfiguration provides FocusRipple, content = content)
    }
}
