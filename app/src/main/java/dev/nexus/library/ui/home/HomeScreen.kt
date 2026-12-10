package dev.nexus.library.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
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
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(state = state, onAccentChange = onAccentChange, onGameClick = { /* Fase 1: lanzar juego */ })
}

@Composable
internal fun HomeContent(
    state: HomeUiState,
    onAccentChange: (Color) -> Unit,
    onGameClick: (Game) -> Unit,
) {
    when (state) {
        HomeUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NexusColors.Glow)
        }
        HomeUiState.Empty -> EmptyLibrary()
        is HomeUiState.Ready -> LazyColumn(
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            item { Hero(state.hero, onPlay = { onGameClick(state.hero) }) }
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

@Composable
private fun Hero(game: Game, onPlay: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PlatformBadge(Platform.byId(game.platformId)?.name ?: game.platformId)
        Text(game.title, style = MaterialTheme.typography.displayMedium, color = NexusColors.TextPrimary)
        if (game.totalPlayTimeMs > 0) {
            Text(
                "${game.totalPlayTimeMs / 3_600_000} h jugadas",
                style = MaterialTheme.typography.bodyLarge,
                color = NexusColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onPlay,
            colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
            contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
        ) {
            Text("JUGAR", style = MaterialTheme.typography.labelLarge)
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
                "Pronto podrás escanear los juegos instalados y tus carpetas de ROMs para llenarla automáticamente.",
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
            )
        }
    }
}
