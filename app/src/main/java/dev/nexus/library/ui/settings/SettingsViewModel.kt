package dev.nexus.library.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.artwork.ArtworkRepository
import dev.nexus.library.core.data.backup.InvalidBackupException
import dev.nexus.library.core.data.backup.LibraryBackup
import dev.nexus.library.core.data.artwork.ArtworkSyncResult
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.data.sync.LibrarySync
import dev.nexus.library.core.model.AppBackground
import dev.nexus.library.core.model.BackgroundMode
import dev.nexus.library.home.HomeMode
import dev.nexus.library.input.ControllerAlerts
import java.io.IOException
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
    private val backup: LibraryBackup,
    private val homeMode: HomeMode,
    private val controllerAlerts: ControllerAlerts,
) : ViewModel() {

    val launcherMode: StateFlow<Boolean> = homeMode.enabled

    val background: StateFlow<AppBackground> =
        prefs.background.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppBackground())

    fun setBackground(mode: BackgroundMode, uri: String? = null) {
        viewModelScope.launch { prefs.setBackground(mode, uri) }
    }

    fun isDefaultHome(): Boolean = homeMode.isDefaultHome()

    fun homeSettingsIntent(): Intent = homeMode.homeSettingsIntent()

    fun setLauncherMode(enabled: Boolean) = homeMode.setEnabled(enabled)

    /** Aviso “Control conectado”. */
    val controllerAlertsOn: StateFlow<Boolean> = controllerAlerts.enabled

    fun setControllerAlerts(enabled: Boolean) = controllerAlerts.setEnabled(enabled)

    fun missingControllerPermissions(): List<String> = controllerAlerts.missingPermissions()

    fun exportBackup(target: Uri) = launchBusy {
        try {
            val count = backup.export(target)
            _messages.send("Copia guardada ($count juegos)")
        } catch (e: IOException) {
            _messages.send("No se pudo guardar: ${e.message}")
        } catch (e: SecurityException) {
            _messages.send("Sin permiso para escribir ese archivo")
        }
    }

    fun importBackup(source: Uri) = launchBusy {
        try {
            val r = backup.restore(source)
            _messages.send(buildString {
                append("Restaurados ${r.restored} ${if (r.restored == 1) "juego" else "juegos"} y ${r.sessionsAdded} ${if (r.sessionsAdded == 1) "partida" else "partidas"}")
                if (r.notInLibrary > 0) append(" · ${r.notInLibrary} no están instalados aquí")
            })
        } catch (e: InvalidBackupException) {
            _messages.send(e.message ?: "Archivo no válido")
        } catch (e: IOException) {
            _messages.send("No se pudo leer: ${e.message}")
        } catch (e: SecurityException) {
            _messages.send("Sin permiso para leer ese archivo")
        }
    }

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
