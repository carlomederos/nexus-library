package dev.nexus.library.navigation

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.sync.LibrarySync
import dev.nexus.library.work.ArtworkScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Cada vez que la app vuelve al frente: sincroniza juegos instalados y busca carátulas faltantes. */
@HiltViewModel
class ShellViewModel @Inject constructor(
    private val librarySync: LibrarySync,
    private val artworkScheduler: ArtworkScheduler,
) : ViewModel() {

    fun onResume() {
        viewModelScope.launch {
            try {
                librarySync.syncInstalledApps()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Nexus", "Fallo al sincronizar apps instaladas", e)
            }
            artworkScheduler.syncSoon()
        }
    }
}
