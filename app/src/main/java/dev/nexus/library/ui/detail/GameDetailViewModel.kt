package dev.nexus.library.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.artwork.ArtworkRepository
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.Game
import dev.nexus.library.launcher.GameLauncher
import dev.nexus.library.navigation.GameDetailRoute
import dev.nexus.library.ui.common.userMessage
import dev.nexus.library.work.ArtworkScheduler
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GameDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: GameRepository,
    private val launcher: GameLauncher,
    private val artwork: ArtworkRepository,
    private val artworkScheduler: ArtworkScheduler,
    private val prefs: UserPreferences,
) : ViewModel() {

    private val gameId = savedStateHandle.toRoute<GameDetailRoute>().gameId

    val game: StateFlow<Game?> = repository.observeGame(gameId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun play() = withGame { launcher.launch(it).userMessage()?.let { msg -> _messages.send(msg) } }

    fun toggleFavorite() = withGame { repository.setFavorite(it.id, !it.isFavorite) }

    fun toggleHidden() = withGame {
        repository.setHidden(it.id, !it.isHidden)
        _messages.send(if (it.isHidden) "Visible otra vez en la biblioteca" else "Oculto de la biblioteca")
    }

    fun searchArtwork() = withGame {
        if (prefs.currentSteamGridDbApiKey() == null) {
            _messages.send("Agrega tu API key de SteamGridDB en Ajustes para descargar carátulas")
            return@withGame
        }
        artwork.refresh(it.id)
        artworkScheduler.syncSoon()
        _messages.send("Buscando carátula…")
    }

    private fun withGame(block: suspend (Game) -> Unit) {
        val current = game.value ?: return
        viewModelScope.launch { block(current) }
    }
}
