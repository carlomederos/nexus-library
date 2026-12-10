package dev.nexus.library.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface LibraryFilter {
    data object All : LibraryFilter
    data object Favorites : LibraryFilter
    data object Hidden : LibraryFilter
    data class ByPlatform(val platformId: String) : LibraryFilter
}

enum class LibrarySort(val label: String) { NAME("A–Z"), RECENT("Recientes"), ADDED("Agregados") }

data class LibraryUiState(
    val games: List<Game> = emptyList(),
    val platforms: List<Platform> = emptyList(),
    val filter: LibraryFilter = LibraryFilter.All,
    val sort: LibrarySort = LibrarySort.NAME,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(repository: GameRepository) : ViewModel() {
    private val filter = MutableStateFlow<LibraryFilter>(LibraryFilter.All)
    private val sort = MutableStateFlow(LibrarySort.NAME)

    val state: StateFlow<LibraryUiState> = combine(repository.observeAllInstalled(), filter, sort, ::buildState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun setFilter(value: LibraryFilter) { filter.value = value }
    fun setSort(value: LibrarySort) { sort.value = value }

    companion object {
        fun buildState(all: List<Game>, filter: LibraryFilter, sort: LibrarySort): LibraryUiState {
            val visible = all.filterNot { it.isHidden }
            val filtered = when (filter) {
                LibraryFilter.All -> visible
                LibraryFilter.Favorites -> visible.filter { it.isFavorite }
                LibraryFilter.Hidden -> all.filter { it.isHidden }
                is LibraryFilter.ByPlatform -> visible.filter { it.platformId == filter.platformId }
            }
            val sorted = when (sort) {
                LibrarySort.NAME -> filtered.sortedBy { it.title.lowercase() }
                LibrarySort.RECENT -> filtered.sortedWith(compareByDescending<Game> { it.lastPlayedAt ?: 0L }.thenBy { it.title.lowercase() })
                LibrarySort.ADDED -> filtered.sortedByDescending { it.addedAt }
            }
            val platformIds = visible.map { it.platformId }.toSet()
            return LibraryUiState(
                games = sorted,
                platforms = Platform.KNOWN.filter { it.id in platformIds },
                filter = filter,
                sort = sort,
            )
        }
    }
}
