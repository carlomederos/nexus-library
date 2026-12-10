package dev.nexus.library.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.CoverSize
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.text.Normalizer
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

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
    val query: String = "",
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: GameRepository,
    private val prefs: UserPreferences,
) : ViewModel() {
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val filter = MutableStateFlow<LibraryFilter>(LibraryFilter.All)
    private val sort = MutableStateFlow(LibrarySort.NAME)
    private val query = MutableStateFlow("")

    val state: StateFlow<LibraryUiState> = combine(repository.observeAllInstalled(), filter, sort, query, ::buildState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    val coverSize: StateFlow<CoverSize> =
        prefs.coverSize.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoverSize.MEDIUM)

    fun setCoverSize(size: CoverSize) { viewModelScope.launch { prefs.setCoverSize(size) } }

    fun stepCoverSize(bigger: Boolean) {
        viewModelScope.launch { _messages.send("Carátulas ${prefs.stepCoverSize(bigger).label}") }
    }

    fun setFilter(value: LibraryFilter) { filter.value = value }
    fun setSort(value: LibrarySort) { sort.value = value }
    fun setQuery(value: String) { query.value = value }

    fun toggleFavorite(game: Game) {
        viewModelScope.launch {
            repository.setFavorite(game.id, !game.isFavorite)
            _messages.send(if (game.isFavorite) "Quitado de favoritos" else "★ Agregado a favoritos")
        }
    }

    companion object {
        fun buildState(all: List<Game>, filter: LibraryFilter, sort: LibrarySort, query: String = ""): LibraryUiState {
            val visible = all.filterNot { it.isHidden }
            val filtered = when (filter) {
                LibraryFilter.All -> visible
                LibraryFilter.Favorites -> visible.filter { it.isFavorite }
                LibraryFilter.Hidden -> all.filter { it.isHidden }
                is LibraryFilter.ByPlatform -> visible.filter { it.platformId == filter.platformId }
            }
            val needle = normalize(query)
            val searched = if (needle.isEmpty()) filtered else filtered.filter { matches(it, needle) }
            val sorted = when (sort) {
                LibrarySort.NAME -> searched.sortedBy { it.title.lowercase() }
                LibrarySort.RECENT -> searched.sortedWith(compareByDescending<Game> { it.lastPlayedAt ?: 0L }.thenBy { it.title.lowercase() })
                LibrarySort.ADDED -> searched.sortedByDescending { it.addedAt }
            }
            val platformIds = visible.map { it.platformId }.toSet()
            return LibraryUiState(
                games = sorted,
                platforms = Platform.KNOWN.filter { it.id in platformIds },
                filter = filter,
                sort = sort,
                query = query,
            )
        }

        /** Minúsculas y sin acentos: “pokemon” encuentra “Pokémon”. */
        fun normalize(text: String): String =
            Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD).replace(DIACRITICS, "")

        /** Todas las palabras de la búsqueda deben aparecer en el título o en el sistema. */
        private fun matches(game: Game, needle: String): Boolean {
            val platform = Platform.byId(game.platformId)
            val haystack = normalize("${game.title} ${platform?.name.orEmpty()} ${platform?.shortName.orEmpty()}")
            return needle.split(' ').filter { it.isNotBlank() }.all { it in haystack }
        }

        private val DIACRITICS = Regex("\\p{Mn}+")
    }
}
