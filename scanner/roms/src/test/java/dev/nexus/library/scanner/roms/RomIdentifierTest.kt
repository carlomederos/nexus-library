package dev.nexus.library.scanner.roms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RomIdentifierTest {

    @Test fun uniqueExtensionNeedsNoFolder() =
        assertEquals("gba", RomIdentifier.platformFor(emptyList(), "gba"))

    @Test fun sharedExtensionWithoutFolderIsIgnored() =
        assertNull(RomIdentifier.platformFor(listOf("Juegos"), "iso"))

    @Test fun folderAliasResolvesSharedExtension() {
        assertEquals("ps2", RomIdentifier.platformFor(listOf("ROMs", "PlayStation 2"), "iso"))
        assertEquals("psp", RomIdentifier.platformFor(listOf("psp", "RPG"), "iso"))
        assertEquals("gc", RomIdentifier.platformFor(listOf("GameCube"), "rvz"))
    }

    @Test fun innermostFolderWins() =
        assertEquals("snes", RomIdentifier.platformFor(listOf("nes", "snes"), "zip"))

    @Test fun folderAliasMustAcceptExtension() =
        assertEquals("gba", RomIdentifier.platformFor(listOf("snes"), "gba"))

    @Test fun forcedPlatformOnlyAcceptsItsExtensions() {
        assertEquals("psp", RomIdentifier.platformFor(emptyList(), "iso", forcedPlatformId = "psp"))
        assertNull(RomIdentifier.platformFor(emptyList(), "gba", forcedPlatformId = "psp"))
    }

    @Test fun ignoredExtensions() {
        assertNull(RomIdentifier.platformFor(listOf("psx"), "bin"))
        assertNull(RomIdentifier.platformFor(listOf("gba"), "sav"))
    }

    @Test fun cleanTitleRemovesTagsAndMovesArticle() {
        assertEquals(
            "The Legend of Zelda - A Link to the Past",
            RomIdentifier.cleanTitle("Legend of Zelda, The - A Link to the Past (USA) [!].sfc"),
        )
        assertEquals("Super Mario World", RomIdentifier.cleanTitle("Super_Mario_World (U) (V1.1).smc"))
        assertEquals("Final Fantasy VII", RomIdentifier.cleanTitle("Final Fantasy VII (Disc 1).chd"))
    }

    @Test fun multiDiscGameIsGroupedPreferringM3u() {
        val files = listOf(
            RomFile(listOf("psx"), "Final Fantasy VII (Disc 1).chd", "1"),
            RomFile(listOf("psx"), "Final Fantasy VII (Disc 2).chd", "2"),
            RomFile(listOf("psx"), "Final Fantasy VII.m3u", "3"),
            RomFile(listOf("psx"), "Crash Bandicoot (USA).cue", "4"),
            RomFile(listOf("psx"), "Crash Bandicoot (USA).bin", "5"),
        )
        val roms = RomIdentifier.identify(files)
        assertEquals(listOf("Crash Bandicoot", "Final Fantasy VII"), roms.map { it.title })
        assertEquals("4", roms[0].documentId)
        assertEquals("3", roms[1].documentId)
    }

    @Test fun hiddenFilesSkippedAndSameNameOnDifferentSystemsKept() {
        val files = listOf(
            RomFile(listOf("gba"), "._Metroid.gba", "x"),
            RomFile(listOf("gba"), "Tetris.gba", "1"),
            RomFile(listOf("gb"), "Tetris.gb", "2"),
        )
        val roms = RomIdentifier.identify(files)
        assertEquals(setOf("gba", "gb"), roms.map { it.platformId }.toSet())
        assertEquals(2, roms.size)
    }

    @Test fun cleanTitleDropsPackNumbersAndVersions() {
        assertEquals("Pokemon Emerald", RomIdentifier.cleanTitle("0123 - Pokemon Emerald v1.1 (U).gba"))
        assertEquals("007 - Everything or Nothing", RomIdentifier.cleanTitle("007 - Everything or Nothing (USA).gba"))
    }
}
