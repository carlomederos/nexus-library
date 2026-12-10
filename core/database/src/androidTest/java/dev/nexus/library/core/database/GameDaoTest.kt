package dev.nexus.library.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.database.entity.asEntity
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameDaoTest {
    private lateinit var db: NexusDatabase
    private lateinit var dao: GameDao

    private val game = Game(id = "apk:com.game", title = "Juego", type = GameType.NATIVE, platformId = "android", packageName = "com.game")

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), NexusDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.gameDao()
    }

    @After fun tearDown() = db.close()

    @Test fun insertIfAbsentKeepsUserData() = runTest {
        dao.insertIfAbsent(listOf(game.asEntity()))
        dao.setFavorite(game.id, true)
        dao.insertIfAbsent(listOf(game.copy(title = "Otro").asEntity()))
        val stored = dao.getById(game.id)!!
        assertEquals("Juego", stored.title)
        assertEquals(true, stored.isFavorite)
    }

    @Test fun recordPlaySessionAddsTimeAndSession() = runTest {
        dao.insertIfAbsent(listOf(game.asEntity()))
        dao.recordPlaySession(game.id, startedAt = 1_000, endedAt = 61_000)
        dao.recordPlaySession(game.id, startedAt = 100_000, endedAt = 130_000)
        val stored = dao.getById(game.id)!!
        assertEquals(90_000L, stored.totalPlayTimeMs)
        assertEquals(130_000L, stored.lastPlayedAt)
        assertEquals(listOf(1_000L, 100_000L), dao.observeSessionsSince(0).first().map { it.startedAt })
    }

    @Test fun recordPlaySessionIgnoresUnknownGame() = runTest {
        dao.recordPlaySession("apk:no.existe", 0, 60_000)
        assertEquals(0, dao.allSessions().size)
        assertNull(dao.getById("apk:no.existe"))
    }

    @Test fun restoreNeverLowersPlayTimeOrLastPlayed() = runTest {
        dao.insertIfAbsent(listOf(game.copy(totalPlayTimeMs = 50_000, lastPlayedAt = 900).asEntity()))
        dao.restoreGameState(game.id, favorite = true, hidden = false, emulatorOverrideId = null,
            totalPlayTimeMs = 10_000, lastPlayedAt = 500, coverUrl = "https://x/c.png", heroUrl = null, logoUrl = null)
        var stored = dao.getById(game.id)!!
        assertEquals(50_000L, stored.totalPlayTimeMs)
        assertEquals(900L, stored.lastPlayedAt)
        assertEquals(true, stored.isFavorite)
        assertEquals("https://x/c.png", stored.coverUrl)

        dao.restoreGameState(game.id, favorite = true, hidden = false, emulatorOverrideId = null,
            totalPlayTimeMs = 80_000, lastPlayedAt = 2_000, coverUrl = "https://x/otra.png", heroUrl = null, logoUrl = null)
        stored = dao.getById(game.id)!!
        assertEquals(80_000L, stored.totalPlayTimeMs)
        assertEquals(2_000L, stored.lastPlayedAt)
        assertEquals("No reemplaza una carátula existente", "https://x/c.png", stored.coverUrl)
    }

    @Test fun uninstalledGamesLeaveLibraryButKeepData() = runTest {
        dao.insertIfAbsent(listOf(game.asEntity()))
        dao.setFavorite(game.id, true)
        dao.setInstalled(listOf("com.game"), installed = false)
        assertEquals(0, dao.observeAllInstalled().first().size)
        dao.setInstalled(listOf("com.game"), installed = true)
        assertEquals(true, dao.observeAllInstalled().first().single().isFavorite)
    }
}
