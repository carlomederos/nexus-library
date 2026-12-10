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
}
