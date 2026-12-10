package dev.nexus.library.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.nexus.library.core.designsystem.theme.NexusColors

enum class NexusButtonStyle { Primary, Secondary }

/** Esquinas cortadas en diagonal: el sello visual de los botones de Nexus. */
val NexusCutShape = CutCornerShape(topStart = 12.dp, topEnd = 3.dp, bottomEnd = 12.dp, bottomStart = 3.dp)

/**
 * Botón de Nexus. Al enfocarse con mando crece y brilla; con [glyph] muestra el botón del mando que lo
 * activa (solo si hay un mando en uso). [pulse] hace latir el brillo para destacar la acción principal.
 */
@Composable
fun NexusButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: NexusButtonStyle = NexusButtonStyle.Secondary,
    glyph: PadButton? = null,
    leading: String? = null,
    enabled: Boolean = true,
    large: Boolean = false,
    pulse: Boolean = false,
    textColor: Color? = null,
    /** Se dibuja como enfocado aunque el foco real lo lleve un contenedor (p. ej. el carrusel de Inicio). */
    highlighted: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val reallyFocused by interaction.collectIsFocusedAsState()
    val focused = reallyFocused || highlighted
    val pressed by interaction.collectIsPressedAsState()
    val primary = style == NexusButtonStyle.Primary

    val scale by animateFloatAsState(
        when {
            pressed -> 0.94f
            focused -> 1.07f
            else -> 1f
        },
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "buttonScale",
    )
    val borderColor by animateColorAsState(
        when {
            focused -> if (primary) Color.White else NexusColors.Glow
            primary -> Color.Transparent
            else -> NexusColors.Outline
        },
        label = "buttonBorder",
    )
    val glow = remember { Animatable(0f) }
    LaunchedEffect(pulse, focused) {
        if (pulse && !focused) {
            glow.animateTo(1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse))
        } else {
            glow.animateTo(if (focused) 1f else 0f, tween(200))
        }
    }
    val glowColor = if (primary) NexusColors.Glow else NexusColors.GlowCyan

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(if (enabled) 1f else 0.4f)
            .shadow((2 + 18 * glow.value).dp, NexusCutShape, ambientColor = glowColor, spotColor = glowColor)
            .background(
                if (primary) Brush.horizontalGradient(listOf(NexusColors.Glow, NexusColors.GlowCyan))
                else Brush.horizontalGradient(listOf(NexusColors.SurfaceHigh.copy(alpha = 0.92f), NexusColors.Surface.copy(alpha = 0.92f))),
                NexusCutShape,
            )
            .border(if (focused) 2.dp else 1.dp, borderColor, NexusCutShape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (large) 36.dp else 20.dp, vertical = if (large) 16.dp else 12.dp),
    ) {
        if (glyph != null && LocalGamepadActive.current) PadGlyph(glyph, size = if (large) 24.dp else 20.dp)
        if (leading != null) Text(leading, style = MaterialTheme.typography.titleMedium, color = textColor ?: if (primary) NexusColors.Void else NexusColors.TextPrimary)
        Text(
            text.uppercase(),
            style = if (large) MaterialTheme.typography.titleMedium.copy(letterSpacing = MaterialTheme.typography.labelLarge.letterSpacing) else MaterialTheme.typography.labelLarge,
            color = textColor ?: if (primary) NexusColors.Void else NexusColors.TextPrimary,
            maxLines = 1,
        )
    }
}
