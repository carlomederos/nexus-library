package dev.nexus.library.ui.home

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.blur
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import dev.nexus.library.core.designsystem.component.NexusCutShape
import dev.nexus.library.core.designsystem.component.SectionHeader
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import dev.nexus.library.ui.common.formatPlayTime
import dev.nexus.library.ui.common.relativeTimeEs

private val TileShape = RoundedCornerShape(16.dp)

/** “Continuar jugando”: tarjetas apaisadas con el arte del juego, tiempo jugado y última partida. */
@Composable
fun WideShelf(
    title: String,
    games: List<Game>,
    tileWidth: Dp,
    onGameClick: (Game) -> Unit,
    onGameFocused: (Game) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionHeader(title, count = games.size, modifier = Modifier.padding(start = 32.dp, bottom = 6.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            items(games, key = { it.id }) { game ->
                WideGameTile(game, tileWidth, onClick = { onGameClick(game) }, onFocused = { onGameFocused(game) }, Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun WideGameTile(game: Game, width: Dp, onClick: () -> Unit, onFocused: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    LaunchedEffect(focused) { if (focused) onFocused() }
    val focus by animateFloatAsState(if (focused) 1f else 0f, tween(220), label = "wideFocus")
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "wideScale")
    val tint = game.dominantColor?.let(::Color) ?: NexusColors.Accent
    val now = remember { System.currentTimeMillis() }

    Box(
        modifier
            .width(width)
            .aspectRatio(16f / 9f)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow((4 + 20 * focus).dp, TileShape, ambientColor = tint, spotColor = tint)
            .clip(TileShape)
            .background(NexusColors.Surface)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.6f), NexusColors.Surface)))
            .border((1 + focus).dp, if (focused) NexusColors.Glow else Color.White.copy(alpha = 0.08f), TileShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        // Fondo: el banner del juego (o su carátula difuminada); delante, la carátula pequeña de pie.
        when {
            game.heroUrl != null -> AsyncImage(
                model = game.heroUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            game.coverUrl != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> AsyncImage(
                model = game.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.6f,
                modifier = Modifier.fillMaxSize().blur(24.dp),
            )
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to NexusColors.Void.copy(alpha = 0.55f), 1f to NexusColors.Void.copy(alpha = 0.85f))))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize().padding(10.dp),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(2f / 3f)
                    .shadow(10.dp, RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.9f), NexusColors.Surface))),
            ) {
                if (game.coverUrl != null) {
                    AsyncImage(
                        model = game.coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        Platform.byId(game.platformId)?.shortName ?: game.platformId.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    game.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = NexusColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                formatPlayTime(game.totalPlayTimeMs)?.let {
                    Text("⏱ $it", style = MaterialTheme.typography.labelMedium, color = NexusColors.TextSecondary, maxLines = 1)
                }
                game.lastPlayedAt?.let {
                    Text(relativeTimeEs(it, now), style = MaterialTheme.typography.labelMedium, color = NexusColors.TextMuted, maxLines = 1)
                }
            }
        }
    }
}

/** Fila de sistemas: un acceso por consola que abre la Biblioteca filtrada. */
@Composable
fun SystemsRow(systems: List<SystemSummary>, onOpenSystem: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        SectionHeader("Sistemas", count = systems.size, modifier = Modifier.padding(start = 32.dp, bottom = 6.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(systems, key = { it.platformId }) { system ->
                SystemTile(system, onClick = { onOpenSystem(system.platformId) })
            }
        }
    }
}

@Composable
private fun SystemTile(system: SystemSummary, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.07f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "sysScale")
    val tint = systemTint(system.platformId)
    Box(
        Modifier
            .size(width = 168.dp, height = 92.dp)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (focused) 18.dp else 2.dp, NexusCutShape, ambientColor = tint, spotColor = tint)
            .clip(NexusCutShape)
            // Fondo opaco debajo del degradado: si no, la sombra se ve a través de la tarjeta.
            .background(NexusColors.Surface)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.85f), tint.copy(alpha = 0.25f), NexusColors.Surface)))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.1f), NexusCutShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            system.shortName,
            style = MaterialTheme.typography.headlineSmall,
            color = NexusColors.TextPrimary,
            maxLines = 1,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Text(
            if (system.count == 1) "1 juego" else "${system.count} juegos",
            style = MaterialTheme.typography.labelMedium,
            color = NexusColors.TextPrimary.copy(alpha = 0.8f),
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

private fun systemTint(platformId: String): Color {
    val palette = listOf(
        Color(0xFF7C5CFF), Color(0xFF2E9BE6), Color(0xFFE6542E), Color(0xFF2EB872),
        Color(0xFFD6338A), Color(0xFFE6A42E), Color(0xFF5C6BFF), Color(0xFF1FB5B5),
    )
    val index = Platform.KNOWN.indexOfFirst { it.id == platformId }
        .takeIf { it >= 0 } ?: (platformId.hashCode() and Int.MAX_VALUE)
    return palette[index % palette.size]
}
