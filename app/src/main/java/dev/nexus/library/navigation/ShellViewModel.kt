package dev.nexus.library.navigation

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.booster.GameSessionManager
import dev.nexus.library.core.data.sync.LibrarySync
import dev.nexus.library.core.data.sync.RomLibrary
import dev.nexus.library.home.HomeMode
import dev.nexus.library.work.ArtworkScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Cada vez que la app vuelve al frente: sincroniza juegos instalados y busca carátulas faltantes. */
@HiltViewModel
class ShellViewModel @Inject constructor(
    private val librarySync: LibrarySync,
    private val romLibrary: RomLibrary,
    private val artworkScheduler: ArtworkScheduler,
    private val sessions: GameSessionManager,
    homeMode: HomeMode,
) : ViewModel() {

    /** En modo launcher se muestra la pestaña Apps (cajón de aplicaciones). */
    val launcherMode = homeMode.enabled

    fun onResume() {
        viewModelScope.launch {
            // Volver a Nexus = terminó la partida: se restaura el sistema y se suma el tiempo jugado.
            runCatching { sessions.end() }.onFailure { Log.w("Nexus", "Fallo al cerrar la sesión de juego", it) }
            try {
                librarySync.syncInstalledApps()
                romLibrary.scanIfStale(maxAgeMs = ROM_RESCAN_INTERVAL_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Nexus", "Fallo al sincronizar la biblioteca", e)
            }
            artworkScheduler.syncSoon()
        }
    }

    private companion object {
        const val ROM_RESCAN_INTERVAL_MS = 10 * 60 * 1000L
    }
}
