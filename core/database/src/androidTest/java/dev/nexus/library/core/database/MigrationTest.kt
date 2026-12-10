package dev.nexus.library.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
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

    private companion object {
        const val DB = "migration-test"
    }
}
