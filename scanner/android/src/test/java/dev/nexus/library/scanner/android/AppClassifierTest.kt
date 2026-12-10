package dev.nexus.library.scanner.android

import org.junit.Assert.assertEquals
import org.junit.Test

class AppClassifierTest {
    @Test fun emulatorWinsOverGameCategory() =
        assertEquals(AppKind.EMULATOR, AppClassifier.classify("org.ppsspp.ppsspp", declaredGameCategory = true))

    @Test fun declaredCategoryIsGame() =
        assertEquals(AppKind.GAME, AppClassifier.classify("com.indie.platformer", declaredGameCategory = true))

    @Test fun knownPublisherPrefixIsGame() =
        assertEquals(AppKind.GAME, AppClassifier.classify("com.supercell.clashroyale", declaredGameCategory = false))

    @Test fun prefixMatchIsCaseInsensitive() =
        assertEquals(AppKind.GAME, AppClassifier.classify("com.miHoYo.GenshinImpact", declaredGameCategory = false))

    @Test fun regularAppIsOther() =
        assertEquals(AppKind.OTHER, AppClassifier.classify("com.whatsapp", declaredGameCategory = false))
}
