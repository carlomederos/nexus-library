package dev.nexus.library.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.data.repository.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mantiene los widgets al día: cuando juegas, terminas una partida o cambias favoritos, los redibuja.
 * (Además Android los refresca cada 30 min, y el de estado al tocarlo.)
 */
@Singleton
class WidgetRefresher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: GameRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch {
            combine(
                repository.observeRecentlyPlayed(1).map { list -> list.map { it.id to it.lastPlayedAt } },
                repository.observeLibrary().map { list -> list.filter { it.isFavorite }.map { it.id to it.coverUrl } },
                repository.observeSessionsSince(startOfWeek()).map { it.size },
            ) { recent, favorites, sessions -> Triple(recent, favorites, sessions) }
                .distinctUntilChanged()
                .debounce(1_500)
                .collect { updateAll() }
        }
    }

    suspend fun updateAll() {
        runCatching { ContinueWidget().updateAll(context) }
        runCatching { FavoritesWidget().updateAll(context) }
        runCatching { PlaytimeWidget().updateAll(context) }
        runCatching { StatusWidget().updateAll(context) }
    }
}
