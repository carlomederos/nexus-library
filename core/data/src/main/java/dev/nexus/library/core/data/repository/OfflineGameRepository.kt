package dev.nexus.library.core.data.repository

import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.database.entity.GameEntity
import dev.nexus.library.core.database.entity.asEntity
import dev.nexus.library.core.database.entity.asModel
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.PlaySession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class OfflineGameRepository @Inject constructor(
    private val gameDao: GameDao,
) : GameRepository {
    override fun observeLibrary(): Flow<List<Game>> = gameDao.observeVisible().asModels()

    override fun observeAllInstalled(): Flow<List<Game>> = gameDao.observeAllInstalled().asModels()

    override fun observeRecentlyPlayed(limit: Int): Flow<List<Game>> =
        gameDao.observeRecentlyPlayed(limit).asModels()

    override fun observeGame(id: String): Flow<Game?> = gameDao.observeById(id).map { it?.asModel() }

    override suspend fun addNew(games: List<Game>) = gameDao.insertIfAbsent(games.map { it.asEntity() })

    override suspend fun setFavorite(id: String, favorite: Boolean) = gameDao.setFavorite(id, favorite)

    override suspend fun setHidden(id: String, hidden: Boolean) = gameDao.setHidden(id, hidden)

    override suspend fun setEmulatorOverride(id: String, emulatorId: String?) =
        gameDao.setEmulatorOverride(id, emulatorId)

    override fun observeSessionsSince(since: Long): Flow<List<PlaySession>> =
        gameDao.observeSessionsSince(since).map { list -> list.map { PlaySession(it.gameId, it.startedAt, it.endedAt ?: it.startedAt) } }

    override suspend fun recordPlaySession(gameId: String, startedAt: Long, endedAt: Long) =
        gameDao.recordPlaySession(gameId, startedAt, endedAt)

    override suspend fun markPlayed(id: String, timestamp: Long) = gameDao.markPlayed(id, timestamp)

    private fun Flow<List<GameEntity>>.asModels() = map { list -> list.map { it.asModel() } }
}
