package dev.nexus.library

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Evita texto corrupto por doble codificación UTF-8 (p. ej. “cará” leído como ANSI) en el código fuente. */
class SourceEncodingTest {
    @Test fun noMojibakeInSources() {
        val root = File("..").canonicalFile
        val bad = root.walkTopDown()
            .onEnter { it.name !in setOf("build", ".gradle", ".git", ".tmp", ".kotlin") }
            .filter { it.isFile && it.extension in setOf("kt", "kts", "xml", "json", "md") }
            .filter { f -> f.readText().let { "\u00C3" in it || "\u00E2\u20AC" in it || "\uFEFF" in it } }
            .map { it.relativeTo(root).path }
            .toList()
        assertTrue("Archivos con codificación rota: $bad", bad.isEmpty())
    }
}
