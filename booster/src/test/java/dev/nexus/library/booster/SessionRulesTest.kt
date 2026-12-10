package dev.nexus.library.booster

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRulesTest {
    private val game = "com.game"
    private val own = "dev.nexus.library"

    @Test fun unknownForegroundNeverEnds() =
        assertFalse(SessionRules.shouldEnd(null, game, own, now = 1_000_000, lastSeenInGame = 0))

    @Test fun gameInForegroundContinues() =
        assertFalse(SessionRules.shouldEnd(game, game, own, now = 1_000_000, lastSeenInGame = 0))

    @Test fun returningToNexusEndsImmediately() =
        assertTrue(SessionRules.shouldEnd(own, game, own, now = 1_000, lastSeenInGame = 900))

    @Test fun otherAppWithinGraceContinues() =
        assertFalse(SessionRules.shouldEnd("com.whatsapp", game, own, now = 20_000, lastSeenInGame = 0))

    @Test fun otherAppAfterGraceEnds() =
        assertTrue(SessionRules.shouldEnd("com.whatsapp", game, own, now = 31_000, lastSeenInGame = 0))

    @Test fun elapsedFormat() {
        assertEquals("0:05", SessionRules.formatElapsed(5_000))
        assertEquals("12:05", SessionRules.formatElapsed(725_000))
        assertEquals("1:02:09", SessionRules.formatElapsed(3_729_000))
    }

    @Test fun overlayText() {
        val stats = DeviceStats(batteryPercent = 82, batteryTempC = 36.4f, charging = true, thermal = ThermalLevel.NORMAL)
        assertEquals("🔋 82%⚡  🌡 36.4°C  ⏱ 1:00", SessionRules.overlayText(stats, 60_000))
    }

    @Test fun brightnessPercentToLevel() {
        assertEquals(255, SystemTweaks.percentToLevel(100))
        assertEquals(13, SystemTweaks.percentToLevel(5))
        assertEquals(13, SystemTweaks.percentToLevel(0))
    }

    @Test fun batteryTempFallback() {
        assertEquals(ThermalLevel.NORMAL, DeviceStatsReader.fromBatteryTemp(35f))
        assertEquals(ThermalLevel.WARM, DeviceStatsReader.fromBatteryTemp(40f))
        assertEquals(ThermalLevel.HOT, DeviceStatsReader.fromBatteryTemp(44f))
        assertEquals(ThermalLevel.CRITICAL, DeviceStatsReader.fromBatteryTemp(48f))
    }
}
