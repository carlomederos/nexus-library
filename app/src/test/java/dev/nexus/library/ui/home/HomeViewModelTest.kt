package dev.nexus.library.ui.home

import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeViewModelTest {

    private fun game(id: String, platform: String, fav: Boolean = false, added: Long = 0) =
        Game(id, "Game $id", GameType.ROM, platform, isFavorite = fav, addedAt = added)

    @Test
    fun emptyLibrary_isEmptyState() {
        assertEquals(HomeUiState.Empty, HomeViewModel.buildState(emptyList(), emptyList()))
    }

    @Test
    fun heroIsMostRecentlyPlayed_elseFirstGame() {
        val a = game("a", "snes"); val b = game("b", "psp")
        val withRecent = HomeViewModel.buildState(listOf(a, b), listOf(b)) as HomeUiState.Ready
        assertEquals(b, withRecent.hero)
        val noRecent = HomeViewModel.buildState(listOf(a, b), emptyList()) as HomeUiState.Ready
        assertEquals(a, noRecent.hero)
    }

    @Test
    fun shelvesFollowConsoleOrder() {
        val games = listOf(game("a", "psp"), game("b", "android", fav = true), game("c", "snes"))
        val state = HomeViewModel.buildState(games, emptyList()) as HomeUiState.Ready
        val titles = state.shelves.map { it.title }
        assertEquals(listOf("Favoritos", "Agregados recientemente", "Android", "Super Nintendo", "PlayStation Portable"), titles)
        assertTrue(state.shelves.none { it.title == "Continuar jugando" })
    }
}
