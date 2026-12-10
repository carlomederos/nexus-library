package dev.nexus.library.core.data.artwork

import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.network.steamgriddb.InvalidApiKeyException
import dev.nexus.library.core.network.steamgriddb.SteamGridDbClient
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ArtworkSyncResult {
    data object NoApiKey : ArtworkSyncResult
    data object InvalidApiKey : ArtworkSyncResult
    data class Done(val found: Int, val notFound: Int, val failed: Int) : ArtworkSyncResult
}

/** Descarga carátula, banner y logo de SteamGridDB para los juegos que aún no tienen. */
@Singleton
class ArtworkRepository @Inject constructor(
    private val gameDao: GameDao,
    private val client: SteamGridDbClient,
    private val prefs: UserPreferences,
) {
    suspend fun syncMissing(now: Long = System.currentTimeMillis()): ArtworkSyncResult {
        val key = prefs.currentSteamGridDbApiKey() ?: return ArtworkSyncResult.NoApiKey
        var found = 0
        var notFound = 0
        var failed = 0
        for (game in gameDao.gamesNeedingArtwork()) {
            try {
                val art = client.findArtwork(key, game.title)
                if (art?.coverUrl != null) found++ else notFound++
                // Se marca como revisado aunque no haya resultado, para no repetir la búsqueda cada vez.
                gameDao.updateArtwork(game.id, art?.coverUrl, art?.heroUrl, art?.logoUrl, checkedAt = now)
            } catch (e: CancellationException) {
                throw e
            } catch (e: InvalidApiKeyException) {
                return ArtworkSyncResult.InvalidApiKey
            } catch (e: Exception) {
                failed++ // error de red o del servidor: se reintenta en la próxima sincronización
            }
        }
        return ArtworkSyncResult.Done(found, notFound, failed)
    }

    /** Fuerza una nueva búsqueda para un juego (p. ej. si la carátula era incorrecta). */
    suspend fun refresh(gameId: String) = gameDao.clearArtwork(gameId)

    /** Reintenta los juegos que antes no tuvieron resultado (útil tras poner una API key). */
    suspend fun retryMissing() = gameDao.resetMissingArtworkChecks()
}
