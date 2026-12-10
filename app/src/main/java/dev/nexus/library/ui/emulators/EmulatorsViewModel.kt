package dev.nexus.library.ui.emulators

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.data.sync.RomFolder
import dev.nexus.library.core.data.sync.RomLibrary
import dev.nexus.library.core.data.sync.RomScanResult
import dev.nexus.library.core.model.Platform
import dev.nexus.library.launcher.GameLauncher
import dev.nexus.library.launcher.emulator.EmulatorOption
import dev.nexus.library.launcher.emulator.EmulatorRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import dev.nexus.library.work.ArtworkScheduler

data class SystemRow(
    val platform: Platform,
    val romCount: Int,
    val options: List<EmulatorOption>,
    /** Emulador que se usará hoy (elegido o primero instalado). */
    val selected: EmulatorOption?,
)

data class EmulatorsUiState(
    val folders: List<RomFolder> = emptyList(),
    val systems: List<SystemRow> = emptyList(),
)

@HiltViewModel
class EmulatorsViewModel @Inject constructor(
    private val romLibrary: RomLibrary,
    private val registry: EmulatorRegistry,
    private val prefs: UserPreferences,
    private val launcher: GameLauncher,
    private val artworkScheduler: ArtworkScheduler,
) : ViewModel() {

    /** Se incrementa al volver a la pantalla para recalcular qué emuladores están instalados. */
    private val refresh = MutableStateFlow(0)

    val state: StateFlow<EmulatorsUiState> = combine(
        romLibrary.folders, romLibrary.romCounts, prefs.defaultEmulators, refresh,
    ) { folders, counts, defaults, _ ->
        EmulatorsUiState(
            folders = folders,
            systems = Platform.EMULATED.map { platform ->
                val options = registry.optionsFor(platform.id)
                val chosen = defaults[platform.id]?.let { id -> registry.resolveInstalled(id, platform.id) }
                SystemRow(platform, counts[platform.id] ?: 0, options, chosen ?: options.firstOrNull { it.isInstalled })
            }.sortedWith(compareByDescending<SystemRow> { it.romCount > 0 }),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EmulatorsUiState())

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun onResume() { refresh.value++ }

    fun addFolder(uri: Uri, platformId: String?) = busyLaunch { report(romLibrary.addFolder(uri, platformId)) }

    fun removeFolder(folder: RomFolder) = busyLaunch {
        romLibrary.removeFolder(folder.uri)
        _messages.send("Carpeta quitada. Sus juegos dejan de mostrarse.")
    }

    fun rescan() = busyLaunch { report(romLibrary.scanAll()) }

    fun setDefault(platformId: String, emulatorId: String) {
        viewModelScope.launch { prefs.setDefaultEmulator(platformId, emulatorId) }
    }

    /** Intent para instalar el emulador, o null si no está en la tienda (se instala desde su web). */
    fun installIntent(option: EmulatorOption): Intent? =
        option.template.storePackage?.let(launcher::storeIntent)
            ?: option.template.website?.let { Intent(Intent.ACTION_VIEW, Uri.parse(it)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    /** RetroArch de Play Store: avisar que no abrirá juegos desde Nexus. */
    fun isPlayStoreRetroArch(option: EmulatorOption?): Boolean =
        option?.template?.id == "retroarch" && option.installedPackage?.let(registry::isFromPlayStore) == true

    private suspend fun report(r: RomScanResult) {
        // Juegos nuevos: buscar ya su carátula y descripción.
        artworkScheduler.syncSoon()
        val base = "ROMs: ${r.found} encontradas, ${r.added} nuevas" + if (r.missing > 0) ", ${r.missing} ya no están" else ""
        _messages.send(if (r.failedFolders.isEmpty()) base else "$base. Sin acceso a: ${r.failedFolders.joinToString()}")
    }

    private fun busyLaunch(block: suspend () -> Unit) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send("Error: ${e.message ?: e.javaClass.simpleName}")
            } finally {
                _busy.value = false
            }
        }
    }
}
