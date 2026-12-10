package dev.nexus.library.core.data.repository

import dev.nexus.library.core.model.Game
import kotlinx.coroutines.flow.Flow

interface GameRepository {
    /** Juegos visibles (no ocultos e instalados). */
    fun observeLibrary(): Flow<List<Game>>
    /** Todos los instalados, incluidos los ocultos (para el filtro “Ocultos”). */
    fun observeAllInstalled(): Flow<List<Game>>
    fun observeRecentlyPlayed(limit: Int = 10): Flow<List<Game>>
    fun observeGame(id: String): Flow<Game?>
    /** Agrega juegos detectados que aún no están en la biblioteca. */
    suspend fun addNew(games: List<Game>)
    suspend fun setFavorite(id: String, favorite: Boolean)
    suspend fun setHidden(id: String, hidden: Boolean)
    suspend fun setEmulatorOverride(id: String, emulatorId: String?)
    suspend fun markPlayed(id: String, timestamp: Long = System.currentTimeMillis())
}
