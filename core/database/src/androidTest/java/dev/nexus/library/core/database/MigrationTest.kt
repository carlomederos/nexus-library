package dev.nexus.library.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** La base de datos de la Fase 0 (v1) debe migrar a la actual sin perder juegos. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), NexusDatabase::class.java)

    @Test fun migrate1To2KeepsGamesAndMarksThemInstalled() {
        helper.createDatabase(DB, 1).use { db ->
            db.execSQL(
                """INSERT INTO games (id, title, type, platformId, packageName, romUri, romCrc32, emulatorOverrideId,
                   coverUrl, heroUrl, logoUrl, iconUrl, coverLocalPath, dominantColor, description, developer,
                   releaseYear, genres, isFavorite, isHidden, addedAt, lastPlayedAt, totalPlayTimeMs, boosterProfileId)
                   VALUES ('apk:com.game', 'Juego', 'NATIVE', 'android', 'com.game', NULL, NULL, NULL,
                   NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, 0, 5, NULL, 1234, NULL)""",
            )
        }
        helper.runMigrationsAndValidate(DB, 2, true).use { db ->
            db.query("SELECT title, isFavorite, totalPlayTimeMs, isInstalled FROM games").use { c ->
                c.moveToFirst()
                assertEquals("Juego", c.getString(0))
                assertEquals(1, c.getInt(1))
                assertEquals(1234L, c.getLong(2))
                assertEquals(1, c.getInt(3))
            }
        }
    }

    @Test fun migrate2To3AddsEmptyInfoColumns() {
        helper.createDatabase(DB, 2).use { db ->
            db.execSQL(
                """INSERT INTO games (id, title, type, platformId, packageName, romUri, romCrc32, emulatorOverrideId,
                   coverUrl, heroUrl, logoUrl, iconUrl, coverLocalPath, dominantColor, description, developer,
                   releaseYear, genres, isFavorite, isHidden, addedAt, lastPlayedAt, totalPlayTimeMs, boosterProfileId,
                   isInstalled, artworkCheckedAt)
                   VALUES ('rom:abc', 'Tekken 3', 'ROM', 'ps1', NULL, 'content://x', NULL, NULL,
                   NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, 0, 5, NULL, 99, NULL, 1, NULL)""",
            )
        }
        helper.runMigrationsAndValidate(DB, 3, true).use { db ->
            db.query("SELECT title, totalPlayTimeMs, infoCheckedAt, infoSourceUrl FROM games").use { c ->
                c.moveToFirst()
                assertEquals("Tekken 3", c.getString(0))
                assertEquals(99L, c.getLong(1))
                assertTrue(c.isNull(2) && c.isNull(3))
            }
        }
    }

    private companion object {
        const val DB = "migration-test"
    }
}
