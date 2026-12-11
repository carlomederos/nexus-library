package dev.nexus.library.booster

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** App en primer plano según los eventos de uso (requiere “Acceso a uso de apps”). */
class ForegroundAppDetector @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissions: BoosterPermissions,
) {
    private var last: String? = null

    /** Olvida la última app vista (al empezar otra sesión en el mismo servicio). */
    fun reset() {
        last = null
    }

    /**
     * Solo cuenta eventos desde [since] (inicio de la sesión): antes de eso, la app en primer plano
     * era Nexus y no significa que hayas vuelto. null = todavía sin datos o sin permiso.
     */
    fun foregroundPackage(since: Long, now: Long = System.currentTimeMillis()): String? {
        if (!permissions.hasUsageAccess()) return null
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val events = usm.queryEvents(maxOf(since, now - WINDOW_MS), now)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION") // MOVE_TO_FOREGROUND == ACTIVITY_RESUMED, disponible desde API 21
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND && event.timeStamp >= since) last = event.packageName
        }
        // Si no hubo eventos en la ventana (juego abierto hace rato), sigue valiendo el último conocido.
        return last
    }

    private companion object {
        const val WINDOW_MS = 60_000L
    }
}
