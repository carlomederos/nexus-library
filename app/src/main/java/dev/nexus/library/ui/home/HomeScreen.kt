package dev.nexus.library.ui.home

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
import dev.nexus.library.ui.common.OnFavoriteButton
import dev.nexus.library.ui.common.formatPlayTime
import dev.nexus.library.ui.common.staggeredEntrance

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
        onToggleFavorite = viewModel::toggleFavorite,
    )
}

@Composable
internal fun HomeContent(
    state: HomeUiState,
    onAccentChange: (Color) -> Unit,
    onGameClick: (Game) -> Unit,
    onPlay: (Game) -> Unit,
    onToggleFavorite: (Game) -> Unit = {},
) {
    when (state) {
        HomeUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NexusColors.Glow)
        }
        HomeUiState.Empty -> EmptyLibrary()
        is HomeUiState.Ready -> {
            // La portada sigue al juego enfocado, como en las consolas.
            var featuredId by rememberSaveable { mutableStateOf<String?>(null) }
            val all = remember(state) { state.shelves.flatMap { it.games } }
            val featured = all.firstOrNull { it.id == featuredId } ?: state.hero
            // Animación de entrada solo la primera vez que se abre Inicio.
            var entered by rememberSaveable { mutableStateOf(false) }
            val playEntrance = !entered
            SideEffect { entered = true }
            OnFavoriteButton { onToggleFavorite(featured) }

            BoxWithConstraints {
                // Teléfono en horizontal (poca altura): portada compacta para que se vean las carátulas debajo.
                val compact = maxHeight < 480.dp
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 64.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 20.dp),
                ) {
                    item {
                        Hero(
                            featured,
                            compact,
                            onPlay = { onPlay(featured) },
                            onDetails = { onGameClick(featured) },
                            modifier = Modifier.staggeredEntrance(0, playEntrance),
                        )
                    }
                    itemsIndexed(state.shelves, key = { _, shelf -> shelf.title }) { i, shelf ->
                        Shelf(
                            title = shelf.title,
                            games = shelf.games,
                            onGameClick = onGameClick,
                            onGameFocused = { game ->
                                featuredId = game.id
                                onAccentChange(game.dominantColor?.let(::Color) ?: NexusColors.Accent)
                            },
                            modifier = Modifier.staggeredEntrance(i + 1, playEntrance),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(game: Game, compact: Boolean, onPlay: () -> Unit, onDetails: () -> Unit, modifier: Modifier = Modifier) {
    val height: Dp = if (compact) 190.dp else 300.dp
    AnimatedContent(
        targetState = game,
        contentKey = { it.id },
        transitionSpec = {
            (fadeIn(tween(380)) + slideInHorizontally(tween(380)) { it / 14 }) togetherWith fadeOut(tween(180))
        },
        label = "hero",
        modifier = modifier.fillMaxWidth().height(height),
    ) { g ->
        Box(Modifier.fillMaxSize()) {
            HeroArt(g)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 40.dp, end = 40.dp, bottom = if (compact) 10.dp else 24.dp)
                    .widthIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlatformBadge(Platform.byId(g.platformId)?.name ?: g.platformId)
                    g.releaseYear?.let { PlatformBadge(it.toString()) }
                    formatPlayTime(g.totalPlayTimeMs)?.let {
                        Text("$it jugadas", style = MaterialTheme.typography.labelMedium, color = NexusColors.TextSecondary)
                    }
                }
                if (g.logoUrl != null) {
                    AsyncImage(
                        model = g.logoUrl,
                        contentDescription = g.title,
                        modifier = Modifier.height(if (compact) 48.dp else 72.dp).widthIn(max = 320.dp),
                    )
                } else {
                    Text(
                        g.title,
                        style = if (compact) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium,
                        color = NexusColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                g.description?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexusColors.TextSecondary,
                        maxLines = if (compact) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
                    NexusButton("Jugar", onClick = onPlay, style = NexusButtonStyle.Primary, leading = "▶")
                    NexusButton("Detalles", onClick = onDetails)
                }
            }
        }
    }
}

/** Fondo de la portada: el banner del juego o, si no hay, su carátula/color, fundidos con el fondo. */
@Composable
private fun HeroArt(game: Game) {
    val tint = game.dominantColor?.let(::Color) ?: NexusColors.Accent
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .clip(shape),
    ) {
        val art = game.heroUrl ?: game.coverUrl
        if (art != null) {
            AsyncImage(
                model = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = if (game.heroUrl != null) Alignment.Center else Alignment.TopCenter,
                alpha = if (game.heroUrl != null) 1f else 0.45f,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0.08f), Color.Transparent))),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to NexusColors.Void.copy(alpha = 0.92f),
                        0.55f to NexusColors.Void.copy(alpha = 0.35f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to NexusColors.Void.copy(alpha = 0.6f))),
        )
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
