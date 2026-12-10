package dev.nexus.library.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class RelativeTimeTest {
    private val now = 1_000_000_000_000L
    private fun ago(ms: Long) = relativeTimeEs(now - ms, now)

    @Test fun moments() = assertEquals("hace un momento", ago(30_000))
    @Test fun minutes() = assertEquals("hace 5 min", ago(5 * 60_000L))
    @Test fun hours() = assertEquals("hace 3 h", ago(3 * 3_600_000L))
    @Test fun yesterday() = assertEquals("ayer", ago(30 * 3_600_000L))
    @Test fun days() = assertEquals("hace 4 días", ago(4 * 86_400_000L))
    @Test fun months() = assertEquals("hace 1 mes", ago(40 * 86_400_000L))
    @Test fun years() = assertEquals("hace 2 años", ago(800 * 86_400_000L))
    @Test fun futureClampsToNow() = assertEquals("hace un momento", relativeTimeEs(now + 5_000, now))
}
