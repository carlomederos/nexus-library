package dev.nexus.library.ui.library

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nexus.library.core.designsystem.component.GameCard
import dev.nexus.library.core.designsystem.theme.NexusColors

@Composable
fun LibraryScreen(
    onOpenGame: (String) -> Unit,
    onAddApp: () -> Unit,
    focusSearch: Boolean = false,
    onSearchFocused: () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val searchFocus = remember { FocusRequester() }
    // Botón Y del mando: enfocar la búsqueda (tras el primer frame, cuando el campo ya existe).
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            withFrameNanos { }
            runCatching { searchFocus.requestFocus() }
            onSearchFocused()
        }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            placeholder = { Text("Buscar juego o sistema…") },
            singleLine = true,
            trailingIcon = if (state.query.isNotEmpty()) {
                { TextButton(onClick = { viewModel.setQuery("") }) { Text("✕", color = NexusColors.TextSecondary) } }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NexusColors.Glow,
                unfocusedBorderColor = NexusColors.SurfaceHigh,
                cursorColor = NexusColors.Glow,
                focusedTextColor = NexusColors.TextPrimary,
                unfocusedTextColor = NexusColors.TextPrimary,
            ),
            modifier = Modifier
                .padding(start = 32.dp, end = 32.dp, bottom = 8.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .focusRequester(searchFocus),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Chip("Todos", state.filter == LibraryFilter.All) { viewModel.setFilter(LibraryFilter.All) } }
            item { Chip("Favoritos", state.filter == LibraryFilter.Favorites) { viewModel.setFilter(LibraryFilter.Favorites) } }
            state.platforms.forEach { platform ->
                item(key = platform.id) {
                    val f = LibraryFilter.ByPlatform(platform.id)
                    Chip(platform.shortName, state.filter == f) { viewModel.setFilter(f) }
                }
            }
            item { Chip("Ocultos", state.filter == LibraryFilter.Hidden) { viewModel.setFilter(LibraryFilter.Hidden) } }
            item {
                AssistChip(
                    onClick = onAddApp,
                    label = { Text("+ Agregar app") },
                    colors = AssistChipDefaults.assistChipColors(labelColor = NexusColors.Glow),
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibrarySort.entries.forEach { sort ->
                item { Chip(sort.label, state.sort == sort, small = true) { viewModel.setSort(sort) } }
            }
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
            LazyVerticalGrid(
                columns = GridCells.Adaptive(140.dp),
                contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                items(state.games, key = { it.id }) { game ->
                    GameCard(game = game, onClick = { onOpenGame(game.id) })
                }
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, small: Boolean = false, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(label, style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium)
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = NexusColors.TextPrimary,
            selectedLabelColor = NexusColors.Void,
            labelColor = NexusColors.TextSecondary,
        ),
    )
}
