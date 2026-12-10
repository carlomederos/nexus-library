package dev.nexus.library.widget

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.data.repository.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mantiene los widgets al día: cuando juegas, terminas una partida, cambias favoritos o llegan carátulas nuevas,
 * les pide releer sus datos ([refreshAllWidgets]). (Además Android los refresca cada 30 min, y el de estado al
 * tocarlo.)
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
                repository.observeRecentlyPlayed(5).map { list -> list.map { it.id to it.lastPlayedAt } },
                repository.observeLibrary().map { list ->
                    list.map { listOf(it.id, it.coverUrl, it.heroUrl, it.isFavorite, it.isHidden) }
                },
                repository.observeSessionsSince(startOfWeek()).map { list -> list.size to list.sumOf { it.durationMs } },
            ) { recent, library, sessions -> Triple(recent, library, sessions) }
                .distinctUntilChanged()
                // El primer valor es el estado al abrir la app: los widgets ya lo muestran (se dibujan solos al
                // colocarse y cada 30 min), así que solo se redibujan cuando algo cambia de verdad.
                .drop(1)
                .debounce(1_500)
                .collect { refreshAllWidgets(context) }
        }
    }
}
