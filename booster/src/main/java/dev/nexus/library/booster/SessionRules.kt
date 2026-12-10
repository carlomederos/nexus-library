package dev.nexus.library.booster

/** Reglas puras para decidir cuándo terminó una sesión (testeables sin Android). */
object SessionRules {
    /** Margen para volver al juego (p. ej. contestar un mensaje rápido) sin cortar la sesión. */
    const val GRACE_MS = 30_000L

    /** Sesiones más cortas no se cuentan (juego que no abrió, toque accidental…). */
    const val MIN_SESSION_MS = 10_000L

    /**
     * @param foreground app en primer plano (null = desconocido, sin permiso de uso).
     * @param lastSeenInGame última vez que se vio el juego en primer plano.
     */
    fun shouldEnd(foreground: String?, gamePackage: String, ownPackage: String, now: Long, lastSeenInGame: Long): Boolean =
        when (foreground) {
            null, gamePackage -> false
            ownPackage -> true
            else -> now - lastSeenInGame > GRACE_MS
        }

    /** “12:05” o “1:02:09”. */
    fun formatElapsed(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun overlayText(stats: DeviceStats, elapsedMs: Long): String = buildString {
        stats.batteryPercent?.let { append("🔋 $it%") ; if (stats.charging) append("⚡") ; append("  ") }
        stats.batteryTempC?.let { append("🌡 %.1f°C  ".format(it)) }
        append("⏱ ").append(formatElapsed(elapsedMs))
    }
}
