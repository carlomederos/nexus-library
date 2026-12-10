package dev.nexus.library.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import dev.nexus.library.ui.common.CollectMessages
import dev.nexus.library.ui.common.formatPlayTime
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nexus.library.core.designsystem.component.NexusBackground
import dev.nexus.library.core.designsystem.component.PlatformBadge
import dev.nexus.library.core.designsystem.component.Shelf
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.designsystem.theme.NexusTheme
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.core.model.Platform

@Composable
fun HomeScreen(
    onAccentChange: (Color) -> Unit,
    onOpenGame: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CollectMessages(viewModel.messages)
    HomeContent(
        state = state,
        onAccentChange = onAccentChange,
        onGameClick = { onOpenGame(it.id) },
        onPlay = viewModel::play,
    )
}

@Composable
internal fun HomeContent(
    state: HomeUiState,
    onAccentChange: (Color) -> Unit,
    onGameClick: (Game) -> Unit,
    onPlay: (Game) -> Unit,
) {
    when (state) {
        HomeUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NexusColors.Glow)
        }
        HomeUiState.Empty -> EmptyLibrary()
        is HomeUiState.Ready -> BoxWithConstraints {
          // Teléfono en horizontal (poca altura): portada compacta para que se vean las carátulas debajo.
          val compact = maxHeight < 480.dp
          LazyColumn(
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 28.dp),
          ) {
            item { Hero(state.hero, compact, onPlay = { onPlay(state.hero) }, onDetails = { onGameClick(state.hero) }) }
            items(state.shelves, key = { it.title }) { shelf ->
                Shelf(
                    title = shelf.title,
                    games = shelf.games,
                    onGameClick = onGameClick,
                    onGameFocused = { game -> onAccentChange(game.dominantColor?.let(::Color) ?: NexusColors.Accent) },
                )
            }
          }
        }
    }
}

@Composable
private fun Hero(game: Game, compact: Boolean, onPlay: () -> Unit, onDetails: () -> Unit) {
    val buttonPadding = if (compact) 10.dp else 14.dp
    Box(Modifier.fillMaxWidth().height(if (compact) 170.dp else 260.dp)) {
        if (game.heroUrl != null) {
            AsyncImage(
                model = game.heroUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )
            Box(
                Modifier
                    .matchParentSize()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(
                            0f to NexusColors.Void.copy(alpha = 0.9f),
                            0.7f to Color.Transparent,
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 40.dp, vertical = if (compact) 8.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            if (!compact) PlatformBadge(Platform.byId(game.platformId)?.name ?: game.platformId)
            if (game.logoUrl != null) {
                AsyncImage(
                    model = game.logoUrl,
                    contentDescription = game.title,
                    modifier = Modifier.height(if (compact) 52.dp else 72.dp).widthIn(max = 320.dp),
                )
            } else {
                Text(
                    game.title,
                    style = if (compact) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium,
                    color = NexusColors.TextPrimary,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val played = formatPlayTime(game.totalPlayTimeMs)?.let { "$it jugadas" }
            val subtitle = if (compact) listOfNotNull(Platform.byId(game.platformId)?.name, played).joinToString(" · ") else played
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = NexusColors.TextSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onPlay,
                    colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
                    contentPadding = PaddingValues(horizontal = 36.dp, vertical = buttonPadding),
                ) {
                    Text("JUGAR", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(onClick = onDetails, contentPadding = PaddingValues(horizontal = 24.dp, vertical = buttonPadding)) {
                    Text("DETALLES", style = MaterialTheme.typography.labelLarge, color = NexusColors.TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 480.dp),
        ) {
            Text("Tu biblioteca está vacía", style = MaterialTheme.typography.headlineMedium, color = NexusColors.TextPrimary)
            Text(
                "No encontramos juegos instalados. Puedes agregar cualquier app como juego desde Biblioteca → “+ Agregar app”. Las ROMs de emuladores llegarán pronto.",
                style = MaterialTheme.typography.bodyLarge,
                color = NexusColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private val previewGames = listOf(
    Game("apk:a", "Neon Drift", GameType.NATIVE, "android", dominantColor = 0xFFE0457B.toInt(), totalPlayTimeMs = 12 * 3_600_000L),
    Game("apk:b", "Sky Fortress", GameType.NATIVE, "android", dominantColor = 0xFF3D8BFF.toInt()),
    Game("rom:c", "Pixel Knight", GameType.ROM, "snes", dominantColor = 0xFFFFB547.toInt()),
    Game("rom:d", "Moon Racer", GameType.ROM, "psp", dominantColor = 0xFF2EE6A6.toInt()),
    Game("rom:e", "Crystal Quest", GameType.ROM, "gba"),
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun HomePreview() {
    NexusTheme {
        NexusBackground {
            HomeContent(
                state = HomeViewModel.buildState(previewGames, previewGames.take(2)),
                onAccentChange = {},
                onGameClick = {},
                onPlay = {},
            )
        }
    }
}
