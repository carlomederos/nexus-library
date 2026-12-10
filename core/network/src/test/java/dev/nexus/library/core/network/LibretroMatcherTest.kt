package dev.nexus.library.core.network

import dev.nexus.library.core.network.libretro.LibretroMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibretroMatcherTest {
    private val names = listOf(
        "Pokemon - Emerald Version (USA, Europe)",
        "Pokemon - Emerald Version (Japan)",
        "Pokemon - Emerald Version (USA) (Beta)",
        "Legend of Zelda, The - The Minish Cap (USA)",
        "Mario Kart - Super Circuit (Europe)",
        "Mario Kart - Super Circuit (USA)",
        "Metroid Fusion (USA)",
    )

    @Test fun exactFileNameWins() =
        assertEquals("Pokemon - Emerald Version (Japan)", LibretroMatcher.bestMatch("Pokemon - Emerald Version (Japan)", "x", names))

    @Test fun fuzzyTitlePrefersUsaAndSkipsBetas() =
        assertEquals("Pokemon - Emerald Version (USA, Europe)", LibretroMatcher.bestMatch("pokemon emerald", "Pokemon Emerald", names))

    @Test fun articlesIgnored() =
        assertEquals(
            "Legend of Zelda, The - The Minish Cap (USA)",
            LibretroMatcher.bestMatch("zelda", "The Legend of Zelda - The Minish Cap", names),
        )

    @Test fun regionPreference() =
        assertEquals("Mario Kart - Super Circuit (USA)", LibretroMatcher.bestMatch("mk", "Mario Kart Super Circuit", names))

    @Test fun unrelatedTitleGivesNothing() = assertNull(LibretroMatcher.bestMatch("abc", "Castlevania", names))

    @Test fun sanitizeReplacesForbiddenChars() = assertEquals("Q_bert", LibretroMatcher.sanitize("Q*bert"))
}
