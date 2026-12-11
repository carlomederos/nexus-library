package dev.nexus.library.navigation

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.booster.GameSessionManager
import dev.nexus.library.booster.MusicControl
import dev.nexus.library.booster.TrackInfo
import dev.nexus.library.core.data.sync.LibrarySync
import dev.nexus.library.core.data.sync.RomLibrary
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.model.AppBackground
import dev.nexus.library.home.HomeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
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
    private val music: MusicControl,
    prefs: UserPreferences,
    homeMode: HomeMode,
) : ViewModel() {

    /** En modo launcher se muestra la pestaña Apps (cajón de aplicaciones). */
    val launcherMode = homeMode.enabled

    /** ¿Suena música en otra app? Para mostrar pausa o reproducir. */
    val musicPlaying: StateFlow<Boolean> =
        music.playingFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Canción que anunció Spotify (u otro reproductor compatible); null si ninguno avisó. */
    val musicTrack: StateFlow<TrackInfo?> = music.track

    fun musicPlayPause() = music.playPause()
    fun musicNext() = music.next()
    fun musicPrevious() = music.previous()

    /** Fondo elegido en Ajustes (animado, liso, imagen o video). */
    val background: StateFlow<AppBackground> =
        prefs.background.stateIn(viewModelScope, SharingStarted.Eagerly, AppBackground())

    fun onResume() {
        viewModelScope.launch {
            // Volver a Nexus = terminó la partida: se suma el tiempo jugado y se restaura el sistema (salvo que el
            // modo juego esté activado a mano desde ajustes rápidos: ese sigue hasta que lo apagues).
            runCatching {
                sessions.endGame()
                sessions.ensureService()
            }.onFailure { Log.w("Nexus", "Fallo al cerrar la sesión de juego", it) }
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
