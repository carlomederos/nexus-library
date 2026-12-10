package dev.nexus.library.core.data.info

import android.util.Log
import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.network.wikipedia.WikipediaClient
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/** Descripciones y año de lanzamiento desde Wikipedia para los juegos que aún no tienen. */
@Singleton
class GameInfoRepository @Inject constructor(
    private val gameDao: GameDao,
    private val wikipedia: WikipediaClient,
) {
    /** Devuelve cuántas búsquedas fallaron por red (para reintentar más tarde). */
    suspend fun syncMissing(now: Long = System.currentTimeMillis()): Int {
        var failed = 0
        for (game in gameDao.gamesNeedingInfo()) {
            try {
                val info = wikipedia.findGameInfo(game.title)
                // Sin resultado también se marca como revisado: no se repite la búsqueda en cada arranque.
                gameDao.updateInfo(game.id, info?.description, info?.releaseYear, info?.sourceUrl, checkedAt = now)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Nexus", "No se pudo buscar la descripción de ${game.title}", e)
                failed++
            }
        }
        return failed
    }

    suspend fun refresh(gameId: String) = gameDao.clearInfo(gameId)
}
