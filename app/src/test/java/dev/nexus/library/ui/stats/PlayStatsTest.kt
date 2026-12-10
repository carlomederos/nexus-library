package dev.nexus.library.ui.stats

import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.core.model.PlaySession
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class PlayStatsTest {
    private val zone = ZoneOffset.UTC
    private fun at(day: Int, hour: Int) = LocalDateTime.of(2026, 12, day, hour, 0).toInstant(zone).toEpochMilli()
    private val now = at(10, 20) // jueves 10/12/2026
    private val hour = 3_600_000L

    private fun game(id: String, platform: String, ms: Long) =
        Game(id = id, title = id, type = if (platform == "android") GameType.NATIVE else GameType.ROM, platformId = platform, totalPlayTimeMs = ms)

    @Test fun windowStartsSixDaysAgoAtMidnight() = assertEquals(at(4, 0), PlayStats.windowStart(now, zone))

    @Test fun aggregatesDaysGamesAndPlatforms() {
        val games = listOf(game("a", "android", 5 * hour), game("b", "psx", 2 * hour), game("c", "psx", hour), game("d", "gba", 0))
        val sessions = listOf(
            PlaySession("a", at(10, 10), at(10, 11)),
            PlaySession("a", at(10, 12), at(10, 13)),
            PlaySession("b", at(4, 9), at(4, 10)),
        )
        val s = PlayStats.build(games, sessions, now, zone)

        assertEquals(8 * hour, s.totalMs)
        assertEquals(3 * hour, s.weekMs)
        assertEquals(3, s.weekSessions)
        assertEquals(3, s.gamesPlayed)
        assertEquals(listOf("Vi", "Sá", "Do", "Lu", "Ma", "Mi", "Ju"), s.days.map { it.label })
        assertEquals(hour, s.days.first().ms)
        assertEquals(2 * hour, s.days.last().ms)
        assertEquals(true, s.days.last().isToday)
        assertEquals(listOf("a", "b", "c"), s.topGames.map { it.game.id })
        assertEquals(listOf("Android" to 5 * hour, "PlayStation" to 3 * hour), s.platforms.map { it.name to it.ms })
    }

    @Test fun emptyWhenNothingPlayed() = assertEquals(true, PlayStats.build(emptyList(), emptyList(), now, zone).isEmpty)
}
