package dev.nexus.library.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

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

/** Tema oscuro único: la app siempre se ve como “consola”. */
@Composable
fun NexusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NexusColorScheme,
        typography = NexusTypography,
        content = content,
    )
}
