package dev.nexus.library.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.artwork.ArtworkRepository
import dev.nexus.library.core.data.info.GameInfoRepository
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.launcher.GameLauncher
import dev.nexus.library.launcher.emulator.EmulatorOption
import dev.nexus.library.launcher.emulator.EmulatorRegistry
import dev.nexus.library.launcher.emulator.InstalledApp
import dev.nexus.library.core.model.Platform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dev.nexus.library.navigation.GameDetailRoute
import dev.nexus.library.ui.common.userMessage
import dev.nexus.library.work.ArtworkScheduler
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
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
    private val info: GameInfoRepository,
    private val artworkScheduler: ArtworkScheduler,
    private val prefs: UserPreferences,
    private val registry: EmulatorRegistry,
) : ViewModel() {

    private val gameId = savedStateHandle.toRoute<GameDetailRoute>().gameId

    val game: StateFlow<Game?> = repository.observeGame(gameId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Solo ROMs: emuladores instalados compatibles y el que se usará. */
    val emulator: StateFlow<EmulatorChoice?> = game.map { g ->
        if (g == null || g.type != GameType.ROM) return@map null
        EmulatorChoice(
            installed = registry.optionsFor(g.platformId).filter { it.isInstalled },
            current = launcher.resolveEmulator(g),
            isOverride = g.emulatorOverrideId != null,
            systemName = Platform.byId(g.platformId)?.shortName ?: g.platformId.uppercase(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun play() = withGame { launcher.launch(it).userMessage()?.let { msg -> _messages.send(msg) } }

    fun toggleFavorite() = withGame {
        repository.setFavorite(it.id, !it.isFavorite)
        _messages.send(if (it.isFavorite) "Quitado de favoritos" else "★ Agregado a favoritos")
    }

    fun toggleHidden() = withGame {
        repository.setHidden(it.id, !it.isHidden)
        _messages.send(if (it.isHidden) "Visible otra vez en la biblioteca" else "Oculto de la biblioteca")
    }

    /** Vuelve a buscar la descripción (Wikipedia) y, si hay API key, la carátula (SteamGridDB). */
    fun refreshData() = withGame {
        info.refresh(it.id)
        val hasKey = prefs.currentSteamGridDbApiKey() != null
        if (hasKey || it.type == GameType.ROM) artwork.refresh(it.id)
        artworkScheduler.syncSoon()
        _messages.send(
            if (hasKey) "Buscando carátula y descripción…"
            else if (it.type == GameType.ROM) "Buscando carátula y descripción…"
            else "Buscando descripción… (para carátulas agrega tu API key de SteamGridDB en Ajustes)",
        )
    }

    /** null = volver al emulador predeterminado del sistema. */
    fun chooseEmulator(emulatorId: String?) = withGame { repository.setEmulatorOverride(it.id, emulatorId) }

    /** Emulador para todos los juegos del sistema; este juego deja de tener uno propio. */
    fun chooseEmulatorForSystem(emulatorId: String) = withGame {
        prefs.setDefaultEmulator(it.platformId, emulatorId)
        repository.setEmulatorOverride(it.id, null)
        _messages.send("Todos los juegos de ${Platform.byId(it.platformId)?.shortName ?: it.platformId} se abrirán con él")
    }

    /** RetroArch de Play Store: no puede abrir ROMs lanzado desde otra app. */
    fun isPlayStoreRetroArch(option: EmulatorOption?): Boolean =
        option?.template?.id == "retroarch" && option.installedPackage?.let(registry::isFromPlayStore) == true

    /** Jugar solo esta vez con otro emulador o app. */
    fun playWith(emulatorId: String) = withGame {
        launcher.launch(it, emulatorId).userMessage()?.let { msg -> _messages.send(msg) }
    }

    /** Otras apps instaladas (las que parecen emuladores primero), para quien usa uno que no está en el catálogo. */
    suspend fun otherApps(): List<InstalledApp> = withContext(Dispatchers.IO) { registry.installedApps() }

    private fun withGame(block: suspend (Game) -> Unit) {
        val current = game.value ?: return
        viewModelScope.launch { block(current) }
    }
}

data class EmulatorChoice(
    val installed: List<EmulatorOption>,
    val current: EmulatorOption?,
    val isOverride: Boolean,
    val systemName: String,
)
