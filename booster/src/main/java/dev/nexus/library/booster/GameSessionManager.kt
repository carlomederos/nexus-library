package dev.nexus.library.booster

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.Game
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ciclo de vida de una sesión de juego:
 * start → aplica el modo juego y arranca el servicio que vigila la sesión;
 * endGame → suma el tiempo jugado y restaura el sistema tal como estaba.
 * El estado se guarda en disco, así que también se restaura si Android cerró la app entre medias.
 *
 * El modo juego también se puede activar a mano ([startManual], desde ajustes rápidos): entonces se queda
 * puesto entre partidas y solo [end] lo apaga.
 */
@Singleton
class GameSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: BoosterStore,
    private val tweaks: SystemTweaks,
    private val repository: GameRepository,
) {
    private val mutex = Mutex()

    /** Para trabajos que no deben cancelarse si quien los pidió se cierra (p. ej. el mosaico de ajustes rápidos). */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val activeSession = store.activeSession

    suspend fun start(game: Game, targetPackage: String, now: Long = System.currentTimeMillis()) = mutex.withLock {
        val current = store.currentSession()
        val manualSince = current?.manualSince
        if (current != null && manualSince != null) {
            // Modo juego manual: la partida usa los ajustes ya aplicados y, al terminar, se vuelve a él.
            record(current, endedAt = now)
            store.setActiveSession(ActiveSession(game.id, game.title, targetPackage, now, current.saved, manualSince))
        } else {
            finishLocked(endedAt = now, record = true)
            val settings = store.settings.first()
            val saved = if (settings.enabled) tweaks.apply(settings) else SavedSystemState()
            store.setActiveSession(ActiveSession(game.id, game.title, targetPackage, now, saved))
        }
        startService(game.title)
        GameMode.requestTileUpdate(context)
    }

    /**
     * Activa el modo juego sin abrir ningún juego (mosaico “Modo juego”). Se aplica aunque el Booster automático
     * (al pulsar JUGAR) esté apagado, porque lo pidió el usuario. Si ya había una partida, pasa a ser manual.
     */
    suspend fun startManual(now: Long = System.currentTimeMillis()) = mutex.withLock {
        val current = store.currentSession()
        val session = when {
            current?.manualSince != null -> return@withLock
            current != null -> current.copy(manualSince = now)
            else -> ActiveSession.manual(now, tweaks.apply(store.settings.first()))
        }
        store.setActiveSession(session)
        startService(session.gameTitle.takeUnless { session.isManualOnly })
        GameMode.requestTileUpdate(context)
    }

    /**
     * Terminó la partida (volviste a Nexus o se detectó que saliste del juego): suma el tiempo jugado y restaura
     * el sistema, o vuelve al modo juego manual si estaba activo. No hace nada si no hay partida en curso.
     */
    suspend fun endGame(endedAt: Long = System.currentTimeMillis()): ActiveSession? = mutex.withLock {
        val session = store.currentSession() ?: return@withLock null
        if (session.isManualOnly) return@withLock null
        val manualSince = session.manualSince ?: return@withLock finishLocked(endedAt, record = true)
        record(session, endedAt)
        store.setActiveSession(ActiveSession.manual(manualSince, session.saved))
        GameMode.requestTileUpdate(context)
        session
    }

    /**
     * Si el modo juego sigue activo pero su servicio no (el teléfono se reinició o Android cerró la app), lo vuelve
     * a iniciar para que su notificación “Desactivar” no se pierda. Llamar con Nexus a la vista.
     */
    suspend fun ensureService() = mutex.withLock {
        val session = store.currentSession() ?: return@withLock
        startService(session.gameTitle.takeUnless { session.isManualOnly })
    }

    /** Apaga el modo juego del todo (botón “Terminar”, mosaico): suma el tiempo de la partida y restaura. */
    suspend fun end(endedAt: Long = System.currentTimeMillis()): ActiveSession? =
        mutex.withLock { finishLocked(endedAt, record = true) }

    /** [end] sin esperar el resultado (no se cancela aunque quien lo pidió se cierre). */
    fun endInBackground() {
        val now = System.currentTimeMillis()
        scope.launch {
            try {
                end(now)
            } catch (e: Exception) {
                Log.w("NexusBooster", "No se pudo apagar el modo juego", e)
            }
        }
    }

    /** Deshace una sesión que no llegó a empezar (el juego no se pudo abrir). */
    suspend fun cancel() = mutex.withLock {
        val session = store.currentSession() ?: return@withLock
        val manualSince = session.manualSince
        when {
            manualSince == null -> finishLocked(System.currentTimeMillis(), record = false)
            !session.isManualOnly -> {
                store.setActiveSession(ActiveSession.manual(manualSince, session.saved))
                GameMode.requestTileUpdate(context)
            }
        }
    }

    private suspend fun finishLocked(endedAt: Long, record: Boolean): ActiveSession? {
        val session = store.currentSession() ?: return null
        tweaks.restore(session.saved)
        store.setActiveSession(null)
        if (record) record(session, endedAt)
        context.stopService(Intent(context, GameSessionService::class.java))
        GameMode.requestTileUpdate(context)
        return session
    }

    /** Suma el tiempo de la partida (si la hay y duró lo suficiente). */
    private suspend fun record(session: ActiveSession, endedAt: Long) {
        if (session.isManualOnly) return
        val end = endedAt.coerceAtLeast(session.startedAt)
        if (end - session.startedAt >= SessionRules.MIN_SESSION_MS) {
            repository.recordPlaySession(session.gameId, session.startedAt, end)
        }
    }

    /** [title] null = modo juego manual, sin partida. */
    private fun startService(title: String?) {
        try {
            ContextCompat.startForegroundService(context, GameSessionService.startIntent(context, title))
        } catch (e: IllegalStateException) {
            // Sin servicio igualmente se restaura todo al volver a Nexus.
            Log.w("NexusBooster", "No se pudo iniciar el servicio de sesión", e)
        }
    }
}
