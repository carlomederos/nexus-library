package dev.nexus.library.core.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCodecTest {
    private val sample = BackupFile(
        exportedAt = 1_000,
        games = listOf(BackupGame(id = "apk:com.game", title = "Juego", isFavorite = true, totalPlayTimeMs = 60_000)),
        sessions = listOf(BackupSession("apk:com.game", 10, 70)),
        defaultEmulators = mapOf("psx" to "duckstation"),
    )

    @Test fun roundTrip() = assertEquals(sample, BackupCodec.decode(BackupCodec.encode(sample)))

    @Test fun ignoresUnknownFields() {
        val text = BackupCodec.encode(sample).replaceFirst("{", "{\"campoNuevo\": 1,")
        assertEquals(sample, BackupCodec.decode(text))
    }

    @Test fun rejectsOtherJson() {
        assertThrows(InvalidBackupException::class.java) { BackupCodec.decode("{\"hola\": 1}") }
        assertThrows(InvalidBackupException::class.java) { BackupCodec.decode("no es json") }
    }

    @Test fun rejectsNewerVersion() {
        val text = BackupCodec.encode(sample.copy(version = BackupFile.VERSION + 1))
        assertThrows(InvalidBackupException::class.java) { BackupCodec.decode(text) }
    }

    @Test fun onlyNewSessionsAreAdded() {
        val backup = listOf(BackupSession("a", 1, 2), BackupSession("a", 5, 9), BackupSession("a", 5, 9), BackupSession("b", 1, 3))
        val result = BackupCodec.newSessions(backup, mapOf("a" to setOf(1L)))
        assertEquals(listOf(BackupSession("a", 5, 9), BackupSession("b", 1, 3)), result)
    }
}
