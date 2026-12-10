package dev.nexus.library.core.network

import dev.nexus.library.core.network.steamgriddb.SgdbGame
import dev.nexus.library.core.network.steamgriddb.TitleMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleMatcherTest {
    @Test fun normalizeStripsTagsAccentsAndSymbols() =
        assertEquals("pokemon emerald", TitleMatcher.normalize("Pokémon™ Emerald (USA) [!]"))

    @Test fun exactMatchBeatsLooseOnes() {
        val results = listOf(SgdbGame(1, "Asphalt 9: Legends"), SgdbGame(2, "Asphalt 8"), SgdbGame(3, "Asphalt"))
        assertEquals(3L, TitleMatcher.bestMatch("Asphalt", results)?.id)
    }

    @Test fun subtitleCountsAsMatch() {
        val results = listOf(SgdbGame(7, "Genshin Impact: Version 5"))
        assertEquals(7L, TitleMatcher.bestMatch("Genshin Impact", results)?.id)
    }

    @Test fun unrelatedResultIsRejected() {
        val results = listOf(SgdbGame(1, "Call of Duty"), SgdbGame(2, "Duty Calls"))
        assertNull(TitleMatcher.bestMatch("Subway Surfers", results))
    }
}
