package dev.nexus.library.core.data.repository

import dev.nexus.library.core.model.Game
import kotlinx.coroutines.flow.Flow

interface GameRepository {
    fun observeLibrary(): Flow<List<Game>>
    fun observeRecentlyPlayed(limit: Int = 10): Flow<List<Game>>
    fun observeGame(id: String): Flow<Game?>
    /** Agrega juegos detectados que aún no están en la biblioteca. */
    suspend fun addNew(games: List<Game>)
    suspend fun setFavorite(id: String, favorite: Boolean)
    suspend fun markPlayed(id: String, timestamp: Long = System.currentTimeMillis())
}
