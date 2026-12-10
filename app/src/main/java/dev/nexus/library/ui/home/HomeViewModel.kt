package dev.nexus.library.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.CoverSize
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import dev.nexus.library.launcher.GameLauncher
import dev.nexus.library.ui.common.userMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Wide: tarjetas apaisadas (Continuar jugando); Covers: carátulas verticales. */
enum class ShelfStyle { Wide, Covers }

data class HomeShelf(val title: String, val games: List<Game>, val style: ShelfStyle = ShelfStyle.Covers)

data class SystemSummary(val platformId: String, val name: String, val shortName: String, val count: Int)

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Empty : HomeUiState
    data class Ready(
        /** Juegos del carrusel destacado (el primero es el más reciente). */
        val featured: List<Game>,
        val shelves: List<HomeShelf>,
        val systems: List<SystemSummary>,
    ) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: GameRepository,
    private val launcher: GameLauncher,
    private val prefs: UserPreferences,
) : ViewModel() {

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    val coverSize: StateFlow<CoverSize> =
        prefs.coverSize.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoverSize.MEDIUM)

    fun play(game: Game) {
        viewModelScope.launch { launcher.launch(game).userMessage()?.let { _messages.send(it) } }
    }

    fun toggleFavorite(game: Game) {
        viewModelScope.launch {
            repository.setFavorite(game.id, !game.isFavorite)
            _messages.send(if (game.isFavorite) "Quitado de favoritos" else "★ Agregado a favoritos")
        }
    }

    fun stepCoverSize(bigger: Boolean) {
        viewModelScope.launch { _messages.send("Carátulas ${prefs.stepCoverSize(bigger).label}") }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeLibrary(),
        repository.observeRecentlyPlayed(),
    ) { library, recent -> buildState(library, recent) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)

    companion object {
        private const val RECENT_MAX = 15

        fun buildState(library: List<Game>, recent: List<Game>): HomeUiState {
            if (library.isEmpty()) return HomeUiState.Empty
            // Carrusel con todos los juegos: primero lo último que jugaste, tus favoritos, los que tienen arte
            // grande y luego el resto, del más nuevo al más viejo.
            val featured = (
                recent.take(3) +
                    library.filter { it.isFavorite } +
                    library.filter { it.heroUrl != null } +
                    library.sortedByDescending { it.addedAt }
                ).distinctBy { it.id }

            val shelves = buildList {
                if (recent.isNotEmpty()) add(HomeShelf("Continuar jugando", recent, ShelfStyle.Wide))
                val favorites = library.filter { it.isFavorite }
                // Sin filas repetidas: si los favoritos son justo lo que ya estás jugando, no se muestran dos veces.
                if (favorites.isNotEmpty() && favorites.map { it.id }.toSet() != recent.map { it.id }.toSet()) {
                    add(HomeShelf("Favoritos", favorites))
                }
                add(HomeShelf("Agregados recientemente", library.sortedByDescending { it.addedAt }.take(RECENT_MAX)))
            }

            val order = Platform.KNOWN.map { it.id }
            val systems = library.groupBy { it.platformId }
                .map { (id, games) ->
                    val platform = Platform.byId(id)
                    SystemSummary(id, platform?.name ?: id, platform?.shortName ?: id.uppercase(), games.size)
                }
                .sortedBy { order.indexOf(it.platformId).let { i -> if (i < 0) Int.MAX_VALUE else i } }

            return HomeUiState.Ready(featured = featured, shelves = shelves, systems = systems)
        }
    }
}
