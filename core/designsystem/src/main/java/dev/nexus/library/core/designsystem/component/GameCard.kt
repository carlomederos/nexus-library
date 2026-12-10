package dev.nexus.library.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import dev.nexus.library.core.designsystem.image.AppIcon
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.designsystem.theme.NexusTheme
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.core.model.Platform
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private val CardShape = RoundedCornerShape(12.dp)

/**
 * Carátula vertical (2:3). Con foco (mando, teclado o toque largo) crece, brilla con el color del juego,
 * un destello la cruza y un borde de neón gira a su alrededor.
 */
@Composable
fun GameCard(
    game: Game,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 140.dp,
    showTitle: Boolean = true,
    onFocused: (Game) -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()

    LaunchedEffect(focused) { if (focused) onFocused(game) }

    val glowColor = game.dominantColor?.let { lerp(Color(it), NexusColors.Glow, 0.35f) } ?: NexusColors.Glow
    val focus by animateFloatAsState(if (focused) 1f else 0f, tween(220), label = "cardFocus")
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.95f
            focused -> 1.1f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "cardScale",
    )
    val angle = remember { Animatable(0f) }
    val shine = remember { Animatable(SHINE_END) }
    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        launch {
            shine.snapTo(SHINE_START)
            shine.animateTo(SHINE_END, tween(750, easing = FastOutSlowInEasing))
        }
        // Dos vueltas y se detiene: llama la atención sin redibujar para siempre (batería).
        angle.snapTo(0f)
        angle.animateTo(720f, tween(4400, easing = FastOutSlowInEasing))
    }
    val titleColor by animateColorAsState(if (focused) NexusColors.TextPrimary else NexusColors.TextSecondary, label = "title")

    Column(modifier = modifier.width(width).zIndex(if (focused) 1f else 0f)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow((4 + 22 * focus).dp, CardShape, ambientColor = glowColor, spotColor = glowColor)
                .clip(CardShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .drawWithContent {
                    drawContent()
                    // Oscurece un poco las carátulas sin foco para que la enfocada resalte.
                    drawRect(Color.Black.copy(alpha = 0.18f * (1f - focus)))
                    if (shine.value < SHINE_END) {
                        val x = shine.value * size.width
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.32f), Color.Transparent),
                                start = Offset(x - size.width * 0.35f, 0f),
                                end = Offset(x + size.width * 0.35f, size.height),
                            ),
                        )
                    }
                    val strokeWidth = (1.5f + 1.5f * focus) * density
                    val inset = strokeWidth / 2
                    val radius = CornerRadius(12.dp.toPx() - inset)
                    if (focus > 0f) {
                        val a = Math.toRadians(angle.value.toDouble())
                        val d = Offset(cos(a).toFloat(), sin(a).toFloat()) * (size.maxDimension / 2)
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                listOf(NexusColors.Glow, NexusColors.GlowCyan, NexusColors.Accent, NexusColors.Glow),
                                start = center - d,
                                end = center + d,
                            ),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - strokeWidth, size.height - strokeWidth),
                            cornerRadius = radius,
                            style = Stroke(strokeWidth),
                            alpha = focus,
                        )
                    }
                    if (focus < 1f) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.08f * (1f - focus)),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - strokeWidth, size.height - strokeWidth),
                            cornerRadius = radius,
                            style = Stroke(strokeWidth),
                        )
                    }
                },
        ) {
            if (game.coverUrl != null) {
                // La generada va debajo: si la imagen tarda, falla o no hay red, se sigue viendo el nombre.
                PlaceholderCover(game, width, titleIsAccessible = false)
                AsyncImage(
                    model = game.coverUrl,
                    contentDescription = game.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // Sin carátula real el título ya va dentro de la tarjeta: no se repite debajo.
                PlaceholderCover(game, width, titleIsAccessible = showTitle)
            }
            if (game.isFavorite) {
                Text(
                    "★",
                    color = NexusColors.PadY,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(NexusColors.Void.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        if (showTitle && game.coverUrl != null) Text(
            text = game.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (focused) FontWeight.Bold else FontWeight.Normal),
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 12.dp, start = 2.dp),
        )
    }
}

private const val SHINE_START = -0.5f
private const val SHINE_END = 1.5f

/**
 * Carátula generada mientras no hay una real: degradado del color del juego, franjas diagonales
 * y el ícono (apps) o el título (ROMs).
 */
@Composable
private fun PlaceholderCover(game: Game, width: Dp, titleIsAccessible: Boolean) {
    val base = game.dominantColor?.let { Color(it) } ?: platformTint(game.platformId)
    val platform = Platform.byId(game.platformId)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to base.copy(alpha = 0.95f),
                    0.6f to base.copy(alpha = 0.45f).compositeOver(NexusColors.SurfaceHigh),
                    1f to NexusColors.Surface,
                ),
            )
            .drawWithContent {
                drawContent()
                val step = 14.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(
                        Color.White.copy(alpha = 0.05f),
                        start = Offset(x, size.height),
                        end = Offset(x + size.height, 0f),
                        strokeWidth = 1.dp.toPx(),
                    )
                    x += step
                }
            },
    ) {
        if (game.packageName != null) {
            AsyncImage(
                model = AppIcon(game.packageName!!),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.5f)
                    .aspectRatio(1f)
                    .shadow(12.dp, RoundedCornerShape(22.dp))
                    .clip(RoundedCornerShape(22.dp)),
            )
        } else {
            Text(
                game.title,
                style = when {
                    width < 124.dp -> MaterialTheme.typography.titleMedium
                    width > 168.dp -> MaterialTheme.typography.headlineSmall
                    else -> MaterialTheme.typography.titleLarge
                },
                color = NexusColors.TextPrimary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .then(if (titleIsAccessible) Modifier else Modifier.clearAndSetSemantics { }),
            )
        }
        PlatformBadge(
            text = platform?.shortName ?: game.platformId.uppercase(),
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
        )
    }
}

/** Color estable por sistema, para que las ROMs sin carátula no se vean todas iguales. */
private fun platformTint(platformId: String): Color {
    val palette = listOf(
        Color(0xFF7C5CFF), Color(0xFF2E9BE6), Color(0xFFE6542E), Color(0xFF2EB872),
        Color(0xFFD6338A), Color(0xFFE6A42E), Color(0xFF5C6BFF), Color(0xFF1FB5B5),
    )
    return palette[(platformId.hashCode() and Int.MAX_VALUE) % palette.size]
}

@Composable
fun PlatformBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = NexusColors.TextPrimary,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(NexusColors.Void.copy(alpha = 0.6f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Preview
@Composable
private fun GameCardPreview() {
    NexusTheme {
        GameCard(
            game = Game(id = "1", title = "Aventura Galáctica", type = GameType.ROM, platformId = "snes"),
            onClick = {},
        )
    }
}
