package dev.nexus.library.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.nexus.library.core.designsystem.image.AppIcon
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.designsystem.theme.NexusTheme
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.core.model.Platform

private val CardShape = RoundedCornerShape(14.dp)

/**
 * Carátula vertical (2:3). Al recibir foco (mando/teclado) o al presionarla
 * crece con un spring y muestra un borde luminoso.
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

    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.96f
            focused -> 1.08f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "cardScale",
    )
    val borderColor by animateColorAsState(
        if (focused) NexusColors.Glow else Color.White.copy(alpha = 0.06f),
        label = "cardBorder",
    )

    Column(modifier = modifier.width(width)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow(if (focused) 24.dp else 6.dp, CardShape, ambientColor = NexusColors.Glow, spotColor = NexusColors.Glow)
                .clip(CardShape)
                .border(2.dp, borderColor, CardShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        ) {
            if (game.coverUrl != null) {
                AsyncImage(
                    model = game.coverUrl,
                    contentDescription = game.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PlaceholderCover(game)
            }
        }
        if (showTitle) Text(
            text = game.title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (focused) NexusColors.TextPrimary else NexusColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp, start = 2.dp),
        )
    }
}

/** Carátula generada cuando aún no se descargó la real: color del juego + su ícono. */
@Composable
private fun PlaceholderCover(game: Game) {
    val base = game.dominantColor?.let { Color(it) } ?: NexusColors.Accent
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to base.copy(alpha = 0.95f),
                    0.65f to base.copy(alpha = 0.45f).compositeOver(NexusColors.SurfaceHigh),
                    1f to NexusColors.Surface,
                ),
            ),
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
        }
        PlatformBadge(
            text = Platform.byId(game.platformId)?.shortName ?: game.platformId.uppercase(),
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
        )
    }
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
