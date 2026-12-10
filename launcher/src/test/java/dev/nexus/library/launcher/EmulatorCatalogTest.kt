package dev.nexus.library.launcher

import dev.nexus.library.core.model.Platform
import dev.nexus.library.launcher.emulator.EmulatorCatalog
import dev.nexus.library.launcher.emulator.LaunchValues
import dev.nexus.library.launcher.emulator.SafPaths
import dev.nexus.library.launcher.emulator.TemplateResolver
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmulatorCatalogTest {
    private val catalog = json.decodeFromString<EmulatorCatalog>(File("src/main/assets/emulators.json").readText())

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }

    @Test fun idsAreUnique() =
        assertEquals(catalog.emulators.size, catalog.emulators.map { it.id }.toSet().size)

    @Test fun platformsExist() = catalog.emulators.forEach { t ->
        t.platforms.forEach { p -> assertTrue("${t.id}: sistema desconocido $p", Platform.byId(p) != null) }
    }

    @Test fun everyEmulatedPlatformHasAnEmulator() = Platform.EMULATED.forEach { p ->
        assertTrue("Sin emulador para ${p.id}", catalog.emulators.any { p.id in it.platforms })
    }

    @Test fun templatesUsingCoreDefineOneForEachPlatform() = catalog.emulators
        .filter { t -> t.extras.values.any { "{core}" in it } }
        .forEach { t -> t.platforms.forEach { p -> assertTrue("${t.id} sin núcleo para $p", p in t.cores) } }

    @Test fun everyPackageIsDeclaredInManifestQueries() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        catalog.emulators.flatMap { it.packages }.forEach { pkg ->
            assertTrue("Falta <package android:name=\"$pkg\"/> en <queries>", "\"$pkg\"" in manifest)
        }
    }

    @Test fun resolverFillsPlaceholders() {
        val v = LaunchValues(uri = "content://x/1", path = "/storage/emulated/0/a.gba", packageName = "com.retroarch", core = "mgba.so")
        assertEquals("/data/data/com.retroarch/cores/mgba.so", TemplateResolver.resolve("/data/data/{package}/cores/{core}", v))
        assertEquals("content://x/1", TemplateResolver.resolve("{uri}", v))
    }

    @Test fun resolverFailsWhenPathMissing() =
        assertNull(TemplateResolver.resolve("{path}", LaunchValues("content://x", null, "p", null)))

    @Test fun safPaths() {
        assertEquals("/storage/emulated/0/ROMs/gba/x.gba", SafPaths.documentIdToPath("primary:ROMs/gba/x.gba"))
        assertEquals("/storage/1A2B-3C4D/x.iso", SafPaths.documentIdToPath("1A2B-3C4D:x.iso"))
        assertNull(SafPaths.documentIdToPath("msf:1234".substringAfter("msf:")))
    }
}
