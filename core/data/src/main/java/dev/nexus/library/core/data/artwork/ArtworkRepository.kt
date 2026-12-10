package dev.nexus.library.core.data.artwork

import android.content.Context
import android.net.Uri
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.database.entity.GameEntity
import dev.nexus.library.core.model.GameType
import dev.nexus.library.core.network.libretro.LibretroMatcher
import dev.nexus.library.core.network.libretro.LibretroThumbnailsClient
import dev.nexus.library.core.network.steamgriddb.InvalidApiKeyException
import dev.nexus.library.core.network.steamgriddb.SteamGridDbClient
import dev.nexus.library.core.network.steamgriddb.GameArtwork
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ArtworkSyncResult {
    data object NoApiKey : ArtworkSyncResult
    data object InvalidApiKey : ArtworkSyncResult
    data class Done(val found: Int, val notFound: Int, val failed: Int) : ArtworkSyncResult
}

/**
 * Busca carátula, banner y logo para los juegos que aún no tienen:
 * - SteamGridDB (con la API key del usuario): carátula, banner y logo de cualquier juego.
 * - libretro-thumbnails (sin key): carátula de la caja para ROMs. Respaldo cuando no hay key o SteamGridDB no lo encontró.
 */
@Singleton
class ArtworkRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gameDao: GameDao,
    private val client: SteamGridDbClient,
    private val libretro: LibretroThumbnailsClient,
    private val prefs: UserPreferences,
) {
    suspend fun syncMissing(now: Long = System.currentTimeMillis()): ArtworkSyncResult {
        var key = prefs.currentSteamGridDbApiKey()
        var invalidKey = false
        var found = 0
        var notFound = 0
        var failed = 0
        val libretroNames = mutableMapOf<String, Set<String>?>()
        for (game in gameDao.gamesNeedingArtwork()) {
            // Sin key, los juegos de Android esperan a que el usuario la ponga (no hay otra fuente para ellos).
            if (key == null && game.type != GameType.ROM) continue
            try {
                var art: GameArtwork? = null
                if (key != null) {
                    try {
                        art = client.findArtwork(key, game.title)
                    } catch (e: InvalidApiKeyException) {
                        invalidKey = true
                        key = null
                    }
                }
                var cover = art?.coverUrl
                if (cover == null && game.type == GameType.ROM) {
                    val names = libretroNames.getOrPut(game.platformId) { libretroIndex(game.platformId) }
                    cover = names?.let { libretroCover(game, it) }
                }
                if (cover != null) found++ else notFound++
                // Se marca como revisado aunque no haya resultado, para no repetir la búsqueda cada vez.
                gameDao.updateArtwork(game.id, cover, art?.heroUrl, art?.logoUrl, checkedAt = now)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Nexus", "Sin carátula para ${game.title}", e)
                failed++ // error de red o del servidor: se reintenta en la próxima sincronización
            }
        }
        return when {
            invalidKey -> ArtworkSyncResult.InvalidApiKey
            prefs.currentSteamGridDbApiKey() == null && found == 0 -> ArtworkSyncResult.NoApiKey
            else -> ArtworkSyncResult.Done(found, notFound, failed)
        }
    }

    private fun libretroCover(game: GameEntity, names: Set<String>): String? {
        val fileName = game.romUri?.let { Uri.parse(it).lastPathSegment }
            ?.substringAfterLast('/')?.substringAfterLast(':')
            ?: return null
        val base = fileName.substringBeforeLast('.')
        val match = LibretroMatcher.bestMatch(base, game.title, names) ?: return null
        return libretro.boxartUrl(game.platformId, match)
    }

    /** Lista de carátulas del sistema, guardada en caché 14 días (son ~2 MB por sistema la primera vez). */
    private suspend fun libretroIndex(platformId: String): Set<String>? = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "libretro/$platformId.txt")
        if (file.exists() && System.currentTimeMillis() - file.lastModified() < INDEX_MAX_AGE_MS) {
            return@withContext file.readLines().toSet()
        }
        val names = libretro.boxartNames(platformId) ?: return@withContext null
        file.parentFile?.mkdirs()
        file.writeText(names.joinToString("\n"))
        names.toSet()
    }

    /** Fuerza una nueva búsqueda para un juego (p. ej. si la carátula era incorrecta). */
    suspend fun refresh(gameId: String) = gameDao.clearArtwork(gameId)

    /** Reintenta los juegos que antes no tuvieron resultado (útil tras poner una API key). */
    suspend fun retryMissing() = gameDao.resetMissingArtworkChecks()

    private companion object {
        const val INDEX_MAX_AGE_MS = 14L * 24 * 60 * 60 * 1000
    }
}
