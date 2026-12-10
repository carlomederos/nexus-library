package dev.nexus.library.ui.library

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import dev.nexus.library.core.model.CoverSize
import dev.nexus.library.ui.common.OnCoverSizeButtons
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nexus.library.core.designsystem.component.GameCard
import dev.nexus.library.core.designsystem.component.NexusCutShape
import dev.nexus.library.core.designsystem.component.SectionHeader
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.model.Game
import dev.nexus.library.ui.common.CollectMessages
import dev.nexus.library.ui.common.OnFavoriteButton
import dev.nexus.library.ui.common.staggeredEntrance

@Composable
fun LibraryScreen(
    onOpenGame: (String) -> Unit,
    onAddApp: () -> Unit,
    onAccentChange: (Color) -> Unit = {},
    focusSearch: Boolean = false,
    onSearchFocused: () -> Unit = {},
    selectPlatform: String? = null,
    onPlatformSelected: () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val coverSize by viewModel.coverSize.collectAsStateWithLifecycle()
    OnCoverSizeButtons(viewModel::stepCoverSize)
    // Llegando desde un sistema en Inicio: abrir ya filtrado.
    LaunchedEffect(selectPlatform) {
        if (selectPlatform != null) {
            viewModel.setFilter(LibraryFilter.ByPlatform(selectPlatform))
            onPlatformSelected()
        }
    }
    CollectMessages(viewModel.messages)
    val searchFocus = remember { FocusRequester() }
    // Botón Y del mando: enfocar la búsqueda (tras el primer frame, cuando el campo ya existe).
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            withFrameNanos { }
            runCatching { searchFocus.requestFocus() }
            onSearchFocused()
        }
    }
    // X del mando: favorito del juego enfocado.
    var focusedGame by remember { mutableStateOf<Game?>(null) }
    OnFavoriteButton { focusedGame?.let { f -> state.games.firstOrNull { it.id == f.id }?.let(viewModel::toggleFavorite) } }

    var entered by rememberSaveable { mutableStateOf(false) }
    val playEntrance = !entered
    SideEffect { entered = true }

    Column(Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 4.dp, bottom = 6.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = { Text("⌕  Buscar juego o sistema…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = NexusCutShape,
                trailingIcon = if (state.query.isNotEmpty()) {
                    { TextButton(onClick = { viewModel.setQuery("") }) { Text("✕", color = NexusColors.TextSecondary) } }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NexusColors.Glow,
                    unfocusedBorderColor = NexusColors.Outline,
                    cursorColor = NexusColors.Glow,
                    focusedTextColor = NexusColors.TextPrimary,
                    unfocusedTextColor = NexusColors.TextPrimary,
                    focusedContainerColor = NexusColors.Surface.copy(alpha = 0.8f),
                    unfocusedContainerColor = NexusColors.Surface.copy(alpha = 0.6f),
                ),
                modifier = Modifier
                    .width(320.dp)
                    .focusRequester(searchFocus),
            )
            LibrarySort.entries.forEach { sort ->
                NexusChip(sort.label, state.sort == sort, small = true) { viewModel.setSort(sort) }
            }
            Spacer(Modifier.weight(1f))
            CoverSizePicker(coverSize, onSelect = viewModel::setCoverSize)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { NexusChip("Todos", state.filter == LibraryFilter.All) { viewModel.setFilter(LibraryFilter.All) } }
            item { NexusChip("★ Favoritos", state.filter == LibraryFilter.Favorites) { viewModel.setFilter(LibraryFilter.Favorites) } }
            state.platforms.forEach { platform ->
                item(key = platform.id) {
                    val f = LibraryFilter.ByPlatform(platform.id)
                    NexusChip(platform.shortName, state.filter == f) { viewModel.setFilter(f) }
                }
            }
            item { NexusChip("Ocultos", state.filter == LibraryFilter.Hidden) { viewModel.setFilter(LibraryFilter.Hidden) } }
            item { NexusChip("+ Agregar app", selected = false, accent = true, onClick = onAddApp) }
        }

        if (state.games.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        state.query.isNotBlank() -> "Nada coincide con “${state.query.trim()}”."
                        state.filter == LibraryFilter.All -> "Aún no hay juegos. Usa “+ Agregar app” para sumar uno."
                        else -> "No hay juegos con este filtro."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = NexusColors.TextSecondary,
                )
            }
        } else {
            val cardWidth = coverSize.widthDp.dp
            SectionHeader(
                when (val f = state.filter) {
                    LibraryFilter.All -> "Todos los juegos"
                    LibraryFilter.Favorites -> "Favoritos"
                    LibraryFilter.Hidden -> "Ocultos"
                    is LibraryFilter.ByPlatform -> state.platforms.firstOrNull { it.id == f.platformId }?.name ?: f.platformId
                },
                count = state.games.size,
                modifier = Modifier.padding(start = 32.dp, top = 8.dp),
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(cardWidth),
                contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 22.dp, bottom = 80.dp),
                horizontalArrangement = Arrangement.spacedBy(cardWidth * 0.18f),
                verticalArrangement = Arrangement.spacedBy(cardWidth * 0.22f),
            ) {
                itemsIndexed(state.games, key = { _, game -> game.id }) { i, game ->
                    GameCard(
                        game = game,
                        width = cardWidth,
                        onClick = { onOpenGame(game.id) },
                        onFocused = {
                            focusedGame = it
                            onAccentChange(it.dominantColor?.let(::Color) ?: NexusColors.Accent)
                        },
                        modifier = Modifier
                            .animateItem()
                            .staggeredEntrance(i, playEntrance),
                    )
                }
            }
        }
    }
}

/** Tres tamaños de carátula: rectángulos de tamaño creciente, como el zoom de una galería. */
@Composable
private fun CoverSizePicker(current: CoverSize, onSelect: (CoverSize) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .background(NexusColors.Surface.copy(alpha = 0.7f), NexusCutShape)
            .border(1.dp, NexusColors.Outline, NexusCutShape)
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        CoverSize.entries.forEach { size ->
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            val selected = size == current
            val color by animateColorAsState(
                when {
                    selected -> NexusColors.Glow
                    focused -> NexusColors.TextPrimary
                    else -> NexusColors.TextMuted
                },
                label = "sizeColor",
            )
            val h = when (size) { CoverSize.SMALL -> 10.dp; CoverSize.MEDIUM -> 14.dp; CoverSize.LARGE -> 18.dp }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .border(if (focused) 2.dp else 0.dp, if (focused) NexusColors.Glow else Color.Transparent, RoundedCornerShape(8.dp))
                    .clickable(interactionSource = interaction, indication = null) { onSelect(size) }
                    .semantics { contentDescription = "Carátulas ${size.label}"; this.selected = selected },
            ) {
                Box(
                    Modifier
                        .size(width = h * 2f / 3f, height = h)
                        .background(if (selected) color else Color.Transparent, RoundedCornerShape(2.dp))
                        .border(1.5.dp, color, RoundedCornerShape(2.dp)),
                )
            }
        }
    }
}

/** Filtro con esquinas cortadas; el elegido se rellena con el degradado de Nexus. */
@Composable
private fun NexusChip(label: String, selected: Boolean, small: Boolean = false, accent: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val textColor by animateColorAsState(
        when {
            selected -> NexusColors.Void
            accent -> NexusColors.Glow
            focused -> NexusColors.TextPrimary
            else -> NexusColors.TextSecondary
        },
        label = "chipText",
    )
    Text(
        label,
        style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
        color = textColor,
        maxLines = 1,
        modifier = Modifier
            .then(
                if (selected) Modifier.background(Brush.horizontalGradient(listOf(NexusColors.Glow, NexusColors.GlowCyan)), NexusCutShape)
                else Modifier.background(NexusColors.Surface.copy(alpha = 0.7f), NexusCutShape),
            )
            .border(
                if (focused) 2.dp else 1.dp,
                when {
                    focused -> if (selected) Color.White else NexusColors.Glow
                    selected -> Color.Transparent
                    else -> NexusColors.Outline
                },
                NexusCutShape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = if (small) 12.dp else 16.dp, vertical = if (small) 8.dp else 9.dp),
    )
}
