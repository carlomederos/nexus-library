package dev.nexus.library.ui.common

/** “hace un momento”, “hace 5 min”, “hace 3 h”, “ayer”, “hace 4 días”… siempre en español. */
fun relativeTimeEs(then: Long, now: Long): String {
    val minutes = (now - then).coerceAtLeast(0) / 60_000
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes < 1 -> "hace un momento"
        minutes < 60 -> "hace $minutes min"
        hours < 24 -> "hace $hours h"
        days == 1L -> "ayer"
        days < 30 -> "hace $days días"
        days < 365 -> "hace ${days / 30} ${if (days / 30 == 1L) "mes" else "meses"}"
        else -> "hace ${days / 365} ${if (days / 365 == 1L) "año" else "años"}"
    }
}

/** “2 h 15 min”, “45 min”; null si no hay tiempo registrado (menos de un minuto). */
fun formatPlayTime(ms: Long): String? {
    val minutes = ms / 60_000
    if (minutes < 1) return null
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0L -> "$m min"
        m == 0L -> "$h h"
        else -> "$h h $m min"
    }
}
