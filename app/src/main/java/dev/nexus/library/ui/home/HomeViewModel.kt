package dev.nexus.library.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import dev.nexus.library.launcher.GameLauncher
import dev.nexus.library.ui.common.userMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeShelf(val title: String, val games: List<Game>)

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Empty : HomeUiState
    data class Ready(val hero: Game, val shelves: List<HomeShelf>) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: GameRepository,
    private val launcher: GameLauncher,
) : ViewModel() {

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun play(game: Game) {
        viewModelScope.launch { launcher.launch(game).userMessage()?.let { _messages.send(it) } }
    }

    fun toggleFavorite(game: Game) {
        viewModelScope.launch {
            repository.setFavorite(game.id, !game.isFavorite)
            _messages.send(if (game.isFavorite) "Quitado de favoritos" else "★ Agregado a favoritos")
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeLibrary(),
        repository.observeRecentlyPlayed(),
    ) { library, recent -> buildState(library, recent) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)

    companion object {
        fun buildState(library: List<Game>, recent: List<Game>): HomeUiState {
            if (library.isEmpty()) return HomeUiState.Empty
            val shelves = buildList {
                if (recent.isNotEmpty()) add(HomeShelf("Continuar jugando", recent))
                library.filter { it.isFavorite }.takeIf { it.isNotEmpty() }
                    ?.let { add(HomeShelf("Favoritos", it)) }
                add(HomeShelf("Agregados recientemente", library.sortedByDescending { it.addedAt }.take(15)))
                library.groupBy { it.platformId }
                    .toSortedMap(compareBy { Platform.KNOWN.indexOfFirst { p -> p.id == it }.let { i -> if (i < 0) Int.MAX_VALUE else i } })
                    .forEach { (platformId, games) ->
                        add(HomeShelf(Platform.byId(platformId)?.name ?: platformId, games))
                    }
            }
            return HomeUiState.Ready(hero = recent.firstOrNull() ?: library.first(), shelves = shelves)
        }
    }
}
