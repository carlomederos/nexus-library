package dev.nexus.library.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import dev.nexus.library.core.database.entity.GameEntity
import dev.nexus.library.core.database.entity.PlaySessionEntity
import kotlinx.coroutines.flow.Flow

data class PlatformCount(val platformId: String, val count: Int)

@Dao
interface GameDao {
    /** Biblioteca visible: no ocultos y (si son nativos) instalados. */
    @Query("SELECT * FROM games WHERE isHidden = 0 AND isInstalled = 1 ORDER BY title COLLATE NOCASE")
    fun observeVisible(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE isInstalled = 1 ORDER BY title COLLATE NOCASE")
    fun observeAllInstalled(): Flow<List<GameEntity>>

    @Query(
        "SELECT * FROM games WHERE isHidden = 0 AND isInstalled = 1 AND lastPlayedAt IS NOT NULL " +
            "ORDER BY lastPlayedAt DESC LIMIT :limit",
    )
    fun observeRecentlyPlayed(limit: Int): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    fun observeById(id: String): Flow<GameEntity?>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getById(id: String): GameEntity?

    /** Inserta solo los juegos nuevos; los existentes conservan favoritos, tiempo jugado, etc. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(games: List<GameEntity>)

    @Query("SELECT packageName FROM games WHERE type = 'NATIVE' AND packageName IS NOT NULL")
    suspend fun nativePackages(): List<String>

    @Query("UPDATE games SET isInstalled = :installed WHERE type = 'NATIVE' AND packageName IN (:packages)")
    suspend fun setInstalled(packages: List<String>, installed: Boolean)

    @Query("UPDATE games SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE games SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean)

    @Query("UPDATE games SET lastPlayedAt = :timestamp WHERE id = :id")
    suspend fun markPlayed(id: String, timestamp: Long)

    @Query("SELECT * FROM games WHERE isInstalled = 1 AND coverUrl IS NULL AND artworkCheckedAt IS NULL")
    suspend fun gamesNeedingArtwork(): List<GameEntity>

    @Query(
        "UPDATE games SET coverUrl = COALESCE(:cover, coverUrl), heroUrl = COALESCE(:hero, heroUrl), " +
            "logoUrl = COALESCE(:logo, logoUrl), artworkCheckedAt = :checkedAt WHERE id = :id",
    )
    suspend fun updateArtwork(id: String, cover: String?, hero: String?, logo: String?, checkedAt: Long)

    @Query("UPDATE games SET coverUrl = NULL, heroUrl = NULL, logoUrl = NULL, artworkCheckedAt = NULL WHERE id = :id")
    suspend fun clearArtwork(id: String)

    @Query("SELECT * FROM games WHERE isInstalled = 1 AND description IS NULL AND infoCheckedAt IS NULL")
    suspend fun gamesNeedingInfo(): List<GameEntity>

    @Query(
        "UPDATE games SET description = :description, releaseYear = COALESCE(:year, releaseYear), " +
            "infoSourceUrl = :sourceUrl, infoCheckedAt = :checkedAt WHERE id = :id",
    )
    suspend fun updateInfo(id: String, description: String?, year: Int?, sourceUrl: String?, checkedAt: Long)

    @Query("UPDATE games SET description = NULL, infoSourceUrl = NULL, infoCheckedAt = NULL WHERE id = :id")
    suspend fun clearInfo(id: String)

    @Query("UPDATE games SET artworkCheckedAt = NULL WHERE coverUrl IS NULL")
    suspend fun resetMissingArtworkChecks()

    @Query("SELECT id FROM games WHERE type = 'ROM' AND romUri LIKE :prefix || '%'")
    suspend fun romIdsWithUriPrefix(prefix: String): List<String>

    @Query("UPDATE games SET isInstalled = :installed WHERE id IN (:ids)")
    suspend fun setInstalledByIds(ids: List<String>, installed: Boolean)

    @Query("UPDATE games SET emulatorOverrideId = :emulatorId WHERE id = :id")
    suspend fun setEmulatorOverride(id: String, emulatorId: String?)

    @Query("SELECT platformId, COUNT(*) AS count FROM games WHERE type = 'ROM' AND isInstalled = 1 GROUP BY platformId")
    fun observeRomCounts(): Flow<List<PlatformCount>>

    @Insert
    suspend fun insertPlaySession(session: PlaySessionEntity)

    @Query("UPDATE games SET totalPlayTimeMs = totalPlayTimeMs + :durationMs, lastPlayedAt = :endedAt WHERE id = :id")
    suspend fun addPlayTime(id: String, durationMs: Long, endedAt: Long)

    /** Guarda la sesión y suma su duración al total del juego, de forma atómica. */
    @Transaction
    suspend fun recordPlaySession(gameId: String, startedAt: Long, endedAt: Long) {
        if (getById(gameId) == null) return
        insertPlaySession(PlaySessionEntity(gameId = gameId, startedAt = startedAt, endedAt = endedAt))
        addPlayTime(gameId, endedAt - startedAt, endedAt)
    }

    @Query("SELECT * FROM play_sessions WHERE endedAt IS NOT NULL AND startedAt >= :since ORDER BY startedAt")
    fun observeSessionsSince(since: Long): Flow<List<PlaySessionEntity>>

    @Query("SELECT * FROM play_sessions WHERE endedAt IS NOT NULL ORDER BY startedAt")
    suspend fun allSessions(): List<PlaySessionEntity>

    @Query("SELECT startedAt FROM play_sessions WHERE gameId = :gameId")
    suspend fun sessionStarts(gameId: String): List<Long>

    @Query("SELECT * FROM games")
    suspend fun getAll(): List<GameEntity>

    /** Restauración de backup: nunca reduce el tiempo jugado ni la fecha de última partida. */
    @Query(
        """UPDATE games SET isFavorite = :favorite, isHidden = :hidden,
           emulatorOverrideId = COALESCE(:emulatorOverrideId, emulatorOverrideId),
           totalPlayTimeMs = MAX(totalPlayTimeMs, :totalPlayTimeMs),
           lastPlayedAt = CASE WHEN :lastPlayedAt IS NULL THEN lastPlayedAt
                               WHEN lastPlayedAt IS NULL OR lastPlayedAt < :lastPlayedAt THEN :lastPlayedAt
                               ELSE lastPlayedAt END,
           coverUrl = COALESCE(coverUrl, :coverUrl), heroUrl = COALESCE(heroUrl, :heroUrl), logoUrl = COALESCE(logoUrl, :logoUrl)
           WHERE id = :id""",
    )
    suspend fun restoreGameState(
        id: String,
        favorite: Boolean,
        hidden: Boolean,
        emulatorOverrideId: String?,
        totalPlayTimeMs: Long,
        lastPlayedAt: Long?,
        coverUrl: String?,
        heroUrl: String?,
        logoUrl: String?,
    )

    @Query("DELETE FROM games WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}
