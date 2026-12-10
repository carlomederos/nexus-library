package dev.nexus.library.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nexus.library.core.designsystem.theme.NexusColors

/** true mientras el usuario usa un mando: se muestran los botones (A, B, X…) junto a cada acción. */
val LocalGamepadActive = compositionLocalOf { false }

enum class PadButton(val label: String, val color: Color, val round: Boolean = true) {
    A("A", NexusColors.PadA),
    B("B", NexusColors.PadB),
    X("X", NexusColors.PadX),
    Y("Y", NexusColors.PadY),
    L1("L1", NexusColors.TextSecondary, round = false),
    R1("R1", NexusColors.TextSecondary, round = false),
    L2("L2", NexusColors.TextSecondary, round = false),
    R2("R2", NexusColors.TextSecondary, round = false),
    START("START", NexusColors.TextSecondary, round = false),
}

/** Ícono de un botón del mando: círculo para A/B/X/Y y píldora para L1/R1/START. */
@Composable
fun PadGlyph(button: PadButton, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val shape = if (button.round) CircleShape else RoundedCornerShape(6.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(size)
            .defaultMinSize(minWidth = size)
            .background(NexusColors.Void.copy(alpha = 0.85f), shape)
            .border(1.5.dp, button.color, shape)
            .padding(horizontal = if (button.round) 0.dp else 6.dp),
    ) {
        Text(
            button.label,
            color = button.color,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * if (button.round) 0.55f else 0.42f).sp,
            maxLines = 1,
        )
    }
}

/** [also] permite mostrar dos botones con una sola etiqueta (p. ej. L1 R1 → Pestañas). */
data class PadHint(val button: PadButton, val label: String, val also: PadButton? = null)

/** Barra inferior con lo que hace cada botón en la pantalla actual. Solo aparece con mando. */
@Composable
fun PadHintBar(hints: List<PadHint>, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = LocalGamepadActive.current && hints.isNotEmpty(),
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
        modifier = modifier,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, NexusColors.Void.copy(alpha = 0.92f))))
                .padding(horizontal = 32.dp, vertical = 10.dp),
        ) {
            hints.forEach { hint ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PadGlyph(hint.button)
                    hint.also?.let { PadGlyph(it) }
                    Text(hint.label, style = MaterialTheme.typography.labelMedium, color = NexusColors.TextPrimary)
                }
            }
        }
    }
}
