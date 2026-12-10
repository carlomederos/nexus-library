package dev.nexus.library.ui.home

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
        val art = game.heroUrl ?: game.coverUrl
        if (art != null) {
            AsyncImage(
                model = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = if (game.heroUrl != null) Alignment.Center else Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.25f to Color.Transparent, 1f to NexusColors.Void.copy(alpha = 0.92f))))
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                game.title,
                style = MaterialTheme.typography.titleMedium,
                color = NexusColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val details = listOfNotNull(
                formatPlayTime(game.totalPlayTimeMs),
                game.lastPlayedAt?.let { relativeTimeEs(it, now) },
            ).joinToString(" · ")
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.labelMedium, color = NexusColors.TextSecondary, maxLines = 1)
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
