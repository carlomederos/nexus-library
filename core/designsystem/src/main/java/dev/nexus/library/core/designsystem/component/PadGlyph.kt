package dev.nexus.library.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

/** Botones lógicos del mando (según la distribución de Android: A abajo, B derecha, X izquierda, Y arriba). */
enum class PadButton(val label: String, val color: Color, val round: Boolean = true) {
    A("A", NexusColors.PadA),
    B("B", NexusColors.PadB),
    X("X", NexusColors.PadX),
    Y("Y", NexusColors.PadY),
    L1("L1", NexusColors.TextSecondary, round = false),
    R1("R1", NexusColors.TextSecondary, round = false),
    L2("L2", NexusColors.TextSecondary, round = false),
    R2("R2", NexusColors.TextSecondary, round = false),
    /** Palanca derecha. */
    RS("RS", NexusColors.TextSecondary, round = false),
    START("START", NexusColors.TextSecondary, round = false),
}

/** Familia del mando conectado: cambia cómo se dibujan los botones, no lo que hacen. */
enum class PadStyle { Generic, Xbox, PlayStation }

/** Estilo del último mando usado; lo actualiza la actividad al recibir eventos del mando. */
val LocalPadStyle = compositionLocalOf { PadStyle.Generic }

private val XboxGreen = Color(0xFF3CC45A)
private val XboxRed = Color(0xFFF0524F)
private val XboxBlue = Color(0xFF3D9BFF)
private val XboxYellow = Color(0xFFFFC233)
private val PsCross = Color(0xFF7CA8FF)
private val PsCircle = Color(0xFFFF6B7A)
private val PsSquare = Color(0xFFE38FD9)
private val PsTriangle = Color(0xFF3FD7B4)

/** Nombre del botón tal como viene impreso en ese mando (LB, R1, ≡, OPTIONS…). */
fun PadButton.labelFor(style: PadStyle): String = when (style) {
    PadStyle.Generic -> label
    PadStyle.Xbox -> when (this) {
        PadButton.L1 -> "LB"
        PadButton.R1 -> "RB"
        PadButton.L2 -> "LT"
        PadButton.R2 -> "RT"
        PadButton.START -> "≡"
        else -> label
    }
    PadStyle.PlayStation -> when (this) {
        PadButton.A -> "✕"
        PadButton.B -> "○"
        PadButton.X -> "□"
        PadButton.Y -> "△"
        PadButton.START -> "OPTIONS"
        PadButton.RS -> "R3"
        else -> label
    }
}

private fun PadButton.colorFor(style: PadStyle): Color = when (style) {
    PadStyle.Generic -> color
    PadStyle.Xbox -> when (this) {
        PadButton.A -> XboxGreen
        PadButton.B -> XboxRed
        PadButton.X -> XboxBlue
        PadButton.Y -> XboxYellow
        else -> color
    }
    PadStyle.PlayStation -> when (this) {
        PadButton.A -> PsCross
        PadButton.B -> PsCircle
        PadButton.X -> PsSquare
        PadButton.Y -> PsTriangle
        else -> color
    }
}

/**
 * Ícono de un botón del mando con el aspecto del mando conectado: letras de colores (genérico/Xbox),
 * símbolos ✕ ○ □ △ dibujados a mano (PlayStation) y píldoras para gatillos y menú.
 */
@Composable
fun PadGlyph(button: PadButton, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val style = LocalPadStyle.current
    val color = button.colorFor(style)
    val shape = if (button.round) CircleShape else RoundedCornerShape(6.dp)
    val filled = style == PadStyle.Xbox && button.round
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(size)
            .defaultMinSize(minWidth = size)
            .background(if (filled) color else NexusColors.Void.copy(alpha = 0.85f), shape)
            .border(1.5.dp, if (filled) color.copy(alpha = 0.6f) else color, shape)
            .padding(horizontal = if (button.round) 0.dp else 6.dp)
            .semantics { contentDescription = "Botón ${button.labelFor(style)}" },
    ) {
        if (style == PadStyle.PlayStation && button.round) {
            PlayStationSymbol(button, color, Modifier.size(size * 0.46f))
        } else {
            Text(
                button.labelFor(style),
                color = if (filled) Color(0xFF0B0E14) else color,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * if (button.round) 0.55f else 0.42f).sp,
                maxLines = 1,
            )
        }
    }
}

/** ✕ ○ □ △ con trazos, para que se vean nítidos sin depender de la fuente del teléfono. */
@Composable
private fun PlayStationSymbol(button: PadButton, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(width = size.minDimension * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        when (button) {
            PadButton.A -> {
                drawLine(color, Offset(0f, 0f), Offset(w, h), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w, 0f), Offset(0f, h), stroke.width, StrokeCap.Round)
            }
            PadButton.B -> drawCircle(color, radius = size.minDimension / 2 - stroke.width / 2, style = stroke)
            PadButton.X -> drawRect(
                color,
                topLeft = Offset(stroke.width / 2, stroke.width / 2),
                size = Size(w - stroke.width, h - stroke.width),
                style = stroke,
            )
            PadButton.Y -> drawPath(
                Path().apply {
                    moveTo(w / 2, stroke.width / 2)
                    lineTo(w - stroke.width / 2, h * 0.9f)
                    lineTo(stroke.width / 2, h * 0.9f)
                    close()
                },
                color,
                style = stroke,
            )
            else -> Unit
        }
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
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.End),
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
