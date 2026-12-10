package dev.nexus.library.ui.library

import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryViewModelTest {
    private val games = listOf(
        Game("a", "Zeta", GameType.NATIVE, "android", addedAt = 1, lastPlayedAt = 50),
        Game("b", "alfa", GameType.ROM, "snes", addedAt = 3, isFavorite = true),
        Game("c", "Beta", GameType.NATIVE, "android", addedAt = 2, lastPlayedAt = 90),
        Game("d", "Oculto", GameType.NATIVE, "android", isHidden = true),
    )

    private fun ids(f: LibraryFilter, s: LibrarySort = LibrarySort.NAME) =
        LibraryViewModel.buildState(games, f, s).games.map { it.id }

    @Test fun allExcludesHiddenAndSortsCaseInsensitive() = assertEquals(listOf("b", "c", "a"), ids(LibraryFilter.All))
    @Test fun hiddenFilterShowsOnlyHidden() = assertEquals(listOf("d"), ids(LibraryFilter.Hidden))
    @Test fun favorites() = assertEquals(listOf("b"), ids(LibraryFilter.Favorites))
    @Test fun byPlatform() = assertEquals(listOf("c", "a"), ids(LibraryFilter.ByPlatform("android")))
    @Test fun recentFirstThenNeverPlayed() = assertEquals(listOf("c", "a", "b"), ids(LibraryFilter.All, LibrarySort.RECENT))
    @Test fun addedNewestFirst() = assertEquals(listOf("b", "c", "a"), ids(LibraryFilter.All, LibrarySort.ADDED))

    @Test fun platformsOnlyFromVisibleGamesInConsoleOrder() =
        assertEquals(listOf("android", "snes"), LibraryViewModel.buildState(games, LibraryFilter.All, LibrarySort.NAME).platforms.map { it.id })

    private fun search(q: String, list: List<Game> = games) =
        LibraryViewModel.buildState(list, LibraryFilter.All, LibrarySort.NAME, q).games.map { it.id }

    @Test fun searchIgnoresCaseAndAccents() {
        val list = games + Game("e", "Pokémon Esmeralda", GameType.ROM, "gba")
        assertEquals(listOf("e"), search("POKEMON esm", list))
    }

    @Test fun searchMatchesPlatformName() = assertEquals(listOf("b"), search("snes"))
    @Test fun searchNeedsEveryWord() = assertEquals(emptyList<String>(), search("alfa zeta"))
    @Test fun blankSearchShowsAll() = assertEquals(listOf("b", "c", "a"), search("   "))
    @Test fun searchRespectsHidden() = assertEquals(emptyList<String>(), search("oculto"))
}
