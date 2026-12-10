package dev.nexus.library.ui.home

import dev.nexus.library.ui.common.RightStickScroll
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.nexus.library.core.designsystem.component.NexusBackground
import dev.nexus.library.core.designsystem.component.NexusButton
import dev.nexus.library.core.designsystem.component.NexusButtonStyle
import dev.nexus.library.core.designsystem.component.PlatformBadge
import dev.nexus.library.core.designsystem.component.Shelf
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.designsystem.theme.NexusTheme
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.core.model.Platform
import dev.nexus.library.ui.common.CollectMessages
import dev.nexus.library.ui.common.ComfortableFocusScroll
import dev.nexus.library.ui.common.OnCoverSizeButtons
import dev.nexus.library.ui.common.OnFavoriteButton
import dev.nexus.library.ui.common.formatPlayTime
import dev.nexus.library.ui.common.staggeredEntrance

@Composable
fun HomeScreen(
    onAccentChange: (Color) -> Unit,
    onOpenGame: (String) -> Unit,
    onOpenSystem: (String) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val coverSize by viewModel.coverSize.collectAsStateWithLifecycle()
    CollectMessages(viewModel.messages)
    OnCoverSizeButtons(viewModel::stepCoverSize)
    HomeContent(
        state = state,
        coverWidth = coverSize.widthDp.dp,
        onAccentChange = onAccentChange,
        onGameClick = { onOpenGame(it.id) },
        onPlay = viewModel::play,
        onToggleFavorite = viewModel::toggleFavorite,
        onOpenSystem = onOpenSystem,
    )
}

@Composable
internal fun HomeContent(
    state: HomeUiState,
    onAccentChange: (Color) -> Unit,
    onGameClick: (Game) -> Unit,
    onPlay: (Game) -> Unit,
    coverWidth: Dp = 140.dp,
    onToggleFavorite: (Game) -> Unit = {},
    onOpenSystem: (String) -> Unit = {},
) {
    when (state) {
        HomeUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NexusColors.Glow)
        }
        HomeUiState.Empty -> EmptyLibrary()
        is HomeUiState.Ready -> {
            // X del mando: favorito del último juego enfocado (en el carrusel o en una fila).
            var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
            val all = remember(state) { state.featured + state.shelves.flatMap { it.games } }
            val selected = all.firstOrNull { it.id == selectedId } ?: state.featured.first()
            OnFavoriteButton { onToggleFavorite(selected) }
            val select: (Game) -> Unit = { game ->
                selectedId = game.id
                onAccentChange(game.dominantColor?.let(::Color) ?: NexusColors.Accent)
            }
            // Animación de entrada solo la primera vez que se abre Inicio.
            var entered by rememberSaveable { mutableStateOf(false) }
            val playEntrance = !entered
            SideEffect { entered = true }

            val list = rememberLazyListState()
            RightStickScroll(list)
            val scope = rememberCoroutineScope()
            ComfortableFocusScroll {
            BoxWithConstraints {
                // Teléfono en horizontal (poca altura): carrusel más bajo para que asome la fila de abajo.
                val compact = maxHeight < 480.dp
                LazyColumn(
                    state = list,
                    contentPadding = PaddingValues(top = 4.dp, bottom = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 22.dp else 32.dp),
                ) {
                    item(key = "featured") {
                        FeaturedCarousel(
                            games = state.featured,
                            height = if (compact) 232.dp else 340.dp,
                            compact = compact,
                            onOpen = onGameClick,
                            onPlay = onPlay,
                            onCurrentChange = select,
                            // Al volver a subir con el mando, mostrar el carrusel entero (no solo los botones).
                            onFocusEnter = { scope.launch { list.animateScrollToItem(0) } },
                            modifier = Modifier.staggeredEntrance(0, playEntrance),
                        )
                    }
                    itemsIndexed(state.shelves, key = { _, shelf -> shelf.title }) { i, shelf ->
                        val shelfModifier = Modifier.staggeredEntrance(i + 1, playEntrance)
                        when (shelf.style) {
                            ShelfStyle.Wide -> WideShelf(
                                title = shelf.title,
                                games = shelf.games,
                                tileWidth = coverWidth * 2f,
                                onGameClick = onGameClick,
                                onGameFocused = select,
                                modifier = shelfModifier,
                            )
                            ShelfStyle.Covers -> Shelf(
                                title = shelf.title,
                                games = shelf.games,
                                onGameClick = onGameClick,
                                onGameFocused = select,
                                cardWidth = coverWidth,
                                modifier = shelfModifier,
                            )
                        }
                    }
                    if (state.systems.size > 1) {
                        item(key = "systems") {
                            SystemsRow(
                                systems = state.systems,
                                onOpenSystem = onOpenSystem,
                                modifier = Modifier.staggeredEntrance(state.shelves.size + 1, playEntrance),
                            )
                        }
                    }
                }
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
                "No encontramos juegos instalados. Agrega cualquier app desde Biblioteca → “+ Agregar app” o una carpeta de ROMs en Ajustes → Emuladores y ROMs.",
                style = MaterialTheme.typography.bodyLarge,
                color = NexusColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private val previewGames = listOf(
    Game(
        "apk:a", "Neon Drift", GameType.NATIVE, "android", dominantColor = 0xFFE0457B.toInt(),
        totalPlayTimeMs = 12 * 3_600_000L, releaseYear = 2021,
        description = "Carreras arcade en una ciudad de neón con derrapes imposibles y música synthwave.",
    ),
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
