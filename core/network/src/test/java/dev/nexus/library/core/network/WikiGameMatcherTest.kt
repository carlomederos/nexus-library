package dev.nexus.library.core.network

import dev.nexus.library.core.network.wikipedia.WikiGameMatcher
import dev.nexus.library.core.network.wikipedia.WikiSearchPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WikiGameMatcherTest {
    private fun page(title: String, description: String?) = WikiSearchPage(title.replace(' ', '_'), title, description)

    @Test fun recognisesGameDescriptions() {
        assertTrue(WikiGameMatcher.isGameDescription("videojuego de 1990"))
        assertTrue(WikiGameMatcher.isGameDescription("2012 video game"))
        assertFalse(WikiGameMatcher.isGameDescription("serie de videojuegos"))
        assertFalse(WikiGameMatcher.isGameDescription("Danish video game company"))
        assertFalse(WikiGameMatcher.isGameDescription("película de 1993"))
        assertFalse(WikiGameMatcher.isGameDescription(null))
    }

    @Test fun picksTheGameNotTheTvShow() {
        val pages = listOf(
            page("Super Mario World (serie de televisión)", "serie de televisión"),
            page("Super Mario World", "videojuego de 1990"),
            page("Super Mario World 2: Yoshi's Island", "videojuego de 1995"),
        )
        assertEquals("Super Mario World", WikiGameMatcher.bestMatch("Super Mario World (USA)", pages)?.title)
    }

    @Test fun sequelsAreNotTheSameGame() {
        val pages = listOf(
            page("Crash Bandicoot", "página de desambiguación de Wikimedia"),
            page("Crash Bandicoot 3: Warped", "videojuego de 1998"),
        )
        assertNull(WikiGameMatcher.bestMatch("Crash Bandicoot", pages))
    }

    @Test fun nonGameAppsGetNoDescription() =
        assertNull(WikiGameMatcher.bestMatch("Calendar", listOf(page("Google Calendar", "calendar app"))))

    @Test fun accentsAndPunctuationDoNotMatter() =
        assertEquals(
            "Pokémon Emerald",
            WikiGameMatcher.bestMatch("Pokemon Emerald", listOf(page("Pokémon Emerald", "2004 video game")))?.title,
        )

    @Test fun releaseYearComesFromDescription() {
        assertEquals(1990, WikiGameMatcher.releaseYear("videojuego de 1990"))
        assertEquals(2012, WikiGameMatcher.releaseYear("2012 video game"))
        assertNull(WikiGameMatcher.releaseYear("videojuego de Pokémon"))
    }
}
