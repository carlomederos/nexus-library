package dev.nexus.library.ui.stats

import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.PlaySession
import dev.nexus.library.core.model.Platform
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayBar(val label: String, val ms: Long, val isToday: Boolean)
data class RankedGame(val game: Game, val ms: Long)
data class PlatformTime(val name: String, val ms: Long)

data class StatsUiState(
    val totalMs: Long = 0,
    val weekMs: Long = 0,
    val weekSessions: Int = 0,
    val gamesPlayed: Int = 0,
    val days: List<DayBar> = emptyList(),
    val topGames: List<RankedGame> = emptyList(),
    val platforms: List<PlatformTime> = emptyList(),
) {
    val isEmpty get() = totalMs == 0L && weekSessions == 0
}

object PlayStats {
    const val DAYS = 7
    private const val TOP = 8

    /** Inicio del día de hace [DAYS]-1 días: desde ahí se piden las partidas. */
    fun windowStart(now: Long, zone: ZoneId): Long =
        today(now, zone).minusDays(DAYS - 1L).atStartOfDay(zone).toInstant().toEpochMilli()

    fun build(games: List<Game>, sessions: List<PlaySession>, now: Long, zone: ZoneId): StatsUiState {
        val today = today(now, zone)
        val firstDay = today.minusDays(DAYS - 1L)
        val perDay = sessions
            .groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
            .mapValues { (_, list) -> list.sumOf { it.durationMs } }
        val days = (0 until DAYS).map { i ->
            val day = firstDay.plusDays(i.toLong())
            DayBar(label = shortName(day.dayOfWeek), ms = perDay[day] ?: 0L, isToday = day == today)
        }
        val played = games.filter { it.totalPlayTimeMs > 0 }
        return StatsUiState(
            totalMs = played.sumOf { it.totalPlayTimeMs },
            weekMs = days.sumOf { it.ms },
            weekSessions = sessions.count { !Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().isBefore(firstDay) },
            gamesPlayed = played.size,
            days = days,
            topGames = played.sortedByDescending { it.totalPlayTimeMs }.take(TOP).map { RankedGame(it, it.totalPlayTimeMs) },
            platforms = played.groupBy { it.platformId }
                .map { (id, list) -> PlatformTime(Platform.byId(id)?.name ?: id, list.sumOf { it.totalPlayTimeMs }) }
                .sortedByDescending { it.ms },
        )
    }

    private fun today(now: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

    fun shortName(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Lu"
        DayOfWeek.TUESDAY -> "Ma"
        DayOfWeek.WEDNESDAY -> "Mi"
        DayOfWeek.THURSDAY -> "Ju"
        DayOfWeek.FRIDAY -> "Vi"
        DayOfWeek.SATURDAY -> "Sá"
        DayOfWeek.SUNDAY -> "Do"
    }
}
