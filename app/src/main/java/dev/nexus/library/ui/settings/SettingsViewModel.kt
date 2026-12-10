package dev.nexus.library.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.artwork.ArtworkRepository
import dev.nexus.library.core.data.artwork.ArtworkSyncResult
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.data.sync.LibrarySync
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: UserPreferences,
    private val librarySync: LibrarySync,
    private val artwork: ArtworkRepository,
) : ViewModel() {

    val hasApiKey: StateFlow<Boolean> = prefs.steamGridDbApiKey.map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun saveApiKey(key: String) = launchBusy {
        prefs.setSteamGridDbApiKey(key)
        if (key.isBlank()) {
            _messages.send("API key eliminada")
        } else {
            artwork.retryMissing()
            report(artwork.syncMissing())
        }
    }

    fun rescan() = launchBusy {
        val r = librarySync.syncInstalledApps()
        _messages.send("Escaneo listo: ${r.added} nuevos, ${r.uninstalled} desinstalados")
    }

    fun downloadArtwork() = launchBusy {
        artwork.retryMissing()
        report(artwork.syncMissing())
    }

    private suspend fun report(result: ArtworkSyncResult) {
        _messages.send(
            when (result) {
                ArtworkSyncResult.NoApiKey -> "Primero guarda tu API key de SteamGridDB"
                ArtworkSyncResult.InvalidApiKey -> "La API key no es válida"
                is ArtworkSyncResult.Done -> buildString {
                    append("Carátulas: ${result.found} encontradas")
                    if (result.notFound > 0) append(", ${result.notFound} sin resultado")
                    if (result.failed > 0) append(", ${result.failed} con error de red")
                }
            },
        )
    }

    private fun launchBusy(block: suspend () -> Unit) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try { block() } finally { _busy.value = false }
        }
    }
}
