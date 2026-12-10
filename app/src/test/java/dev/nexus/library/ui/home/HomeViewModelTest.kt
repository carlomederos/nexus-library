package dev.nexus.library.ui.home

import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeViewModelTest {

    private fun game(id: String, platform: String, fav: Boolean = false, added: Long = 0, hero: String? = null) =
        Game(id, "Game $id", GameType.ROM, platform, isFavorite = fav, addedAt = added, heroUrl = hero)

    @Test
    fun emptyLibrary_isEmptyState() {
        assertEquals(HomeUiState.Empty, HomeViewModel.buildState(emptyList(), emptyList()))
    }

    @Test
    fun featuredStartsWithRecent_thenFavorites_thenArt_withoutDuplicates() {
        val a = game("a", "snes", added = 1)
        val b = game("b", "psp", fav = true, added = 2)
        val c = game("c", "gba", added = 3, hero = "https://example.com/c.png")
        val d = game("d", "n64", added = 4)
        val state = HomeViewModel.buildState(listOf(a, b, c, d), listOf(a)) as HomeUiState.Ready
        assertEquals(listOf("a", "b", "c", "d"), state.featured.map { it.id })
    }

    @Test
    fun featuredIncludesEveryGame() {
        val games = (1..40).map { game("g$it", "snes", added = it.toLong()) }
        val state = HomeViewModel.buildState(games, emptyList()) as HomeUiState.Ready
        assertEquals(40, state.featured.size)
        assertEquals("g40", state.featured.first().id)
    }

    @Test
    fun shelvesAreNotRepeated_andSystemsReplacePerPlatformShelves() {
        val games = listOf(game("a", "psp"), game("b", "android", fav = true), game("c", "snes"))
        val state = HomeViewModel.buildState(games, emptyList()) as HomeUiState.Ready
        assertEquals(listOf("Favoritos", "Agregados recientemente"), state.shelves.map { it.title })
        assertEquals(listOf("android", "snes", "psp"), state.systems.map { it.platformId })
        assertTrue(state.systems.all { it.count == 1 })
    }

    @Test
    fun favoritesIdenticalToContinue_areShownOnce() {
        val a = game("a", "snes", fav = true)
        val state = HomeViewModel.buildState(listOf(a, game("b", "gba")), listOf(a)) as HomeUiState.Ready
        assertEquals(listOf("Continuar jugando", "Agregados recientemente"), state.shelves.map { it.title })
        assertEquals(ShelfStyle.Wide, state.shelves.first().style)
    }
}
