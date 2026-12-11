package dev.nexus.library.core.designsystem.component

import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import dev.nexus.library.core.designsystem.theme.NexusColors

/**
 * Colores de los interruptores de Nexus: encendido en verde; apagado con el botón gris claro y un borde visible,
 * para que se distinga sobre las tarjetas oscuras (los de Material se perdían en el fondo).
 */
@Composable
fun nexusSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedTrackColor = NexusColors.Glow,
    checkedThumbColor = NexusColors.Void,
    uncheckedTrackColor = NexusColors.SurfaceHigh,
    uncheckedThumbColor = NexusColors.TextSecondary,
    uncheckedBorderColor = NexusColors.TextMuted,
)
