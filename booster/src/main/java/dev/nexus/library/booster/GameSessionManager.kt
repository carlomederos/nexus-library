package dev.nexus.library.booster

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.Game
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ciclo de vida de una sesión de juego:
 * start → aplica el modo juego y arranca el servicio que vigila la sesión;
 * end → restaura el sistema tal como estaba y suma el tiempo jugado.
 * El estado se guarda en disco, así que también se restaura si Android cerró la app entre medias.
 */
@Singleton
class GameSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: BoosterStore,
    private val tweaks: SystemTweaks,
    private val repository: GameRepository,
) {
    private val mutex = Mutex()

    val activeSession = store.activeSession

    suspend fun start(game: Game, targetPackage: String, now: Long = System.currentTimeMillis()) = mutex.withLock {
        finishLocked(endedAt = now, record = true)
        val settings = store.settings.first()
        val saved = if (settings.enabled) tweaks.apply(settings) else SavedSystemState()
        store.setActiveSession(ActiveSession(game.id, game.title, targetPackage, now, saved))
        try {
            ContextCompat.startForegroundService(context, GameSessionService.startIntent(context, game.title))
        } catch (e: IllegalStateException) {
            // Sin servicio igualmente se restaura todo al volver a Nexus.
            Log.w("NexusBooster", "No se pudo iniciar el servicio de sesión", e)
        }
    }

    /** Termina la sesión (si hay) y registra el tiempo jugado. */
    suspend fun end(endedAt: Long = System.currentTimeMillis()): ActiveSession? =
        mutex.withLock { finishLocked(endedAt, record = true) }

    /** Deshace una sesión que no llegó a empezar (el juego no se pudo abrir). */
    suspend fun cancel() = mutex.withLock { finishLocked(System.currentTimeMillis(), record = false) }

    private suspend fun finishLocked(endedAt: Long, record: Boolean): ActiveSession? {
        val session = store.currentSession() ?: return null
        tweaks.restore(session.saved)
        store.setActiveSession(null)
        val end = endedAt.coerceAtLeast(session.startedAt)
        if (record && end - session.startedAt >= SessionRules.MIN_SESSION_MS) {
            repository.recordPlaySession(session.gameId, session.startedAt, end)
        }
        context.stopService(Intent(context, GameSessionService::class.java))
        return session
    }
}
