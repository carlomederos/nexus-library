package dev.nexus.library.core.network.steamgriddb

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton

open class SteamGridDbException(message: String) : Exception(message)
class InvalidApiKeyException : SteamGridDbException("API key inválida")

/**
 * Cliente mínimo de la API v2 de SteamGridDB (https://www.steamgriddb.com/api/v2).
 * Cada usuario usa su propia API key (gratuita, se obtiene en steamgriddb.com → Preferencias → API).
 */
@Singleton
class SteamGridDbClient @Inject constructor(
    private val http: HttpClient,
) {
    suspend fun search(apiKey: String, term: String): List<SgdbGame> =
        call<SgdbGame>(apiKey, "search/autocomplete/${term.encodeURLPathPart()}")

    /** Carátulas verticales tipo “caja” (600x900 / 342x482 / 660x930). */
    suspend fun grids(apiKey: String, gameId: Long): List<SgdbImage> =
        call(apiKey, "grids/game/$gameId") {
            parameter("dimensions", "600x900,342x482,660x930")
            parameter("types", "static")
            parameter("nsfw", "false")
            parameter("humor", "false")
        }

    suspend fun heroes(apiKey: String, gameId: Long): List<SgdbImage> =
        call(apiKey, "heroes/game/$gameId") {
            parameter("types", "static")
            parameter("nsfw", "false")
            parameter("humor", "false")
        }

    suspend fun logos(apiKey: String, gameId: Long): List<SgdbImage> =
        call(apiKey, "logos/game/$gameId") {
            parameter("types", "static")
            parameter("nsfw", "false")
            parameter("humor", "false")
        }

    /** Busca [title] y devuelve el arte del mejor resultado, o null si ninguno coincide de verdad. */
    suspend fun findArtwork(apiKey: String, title: String): GameArtwork? {
        val match = TitleMatcher.bestMatch(title, search(apiKey, title)) ?: return null
        return GameArtwork(
            coverUrl = grids(apiKey, match.id).firstOrNull()?.url,
            heroUrl = heroes(apiKey, match.id).firstOrNull()?.url,
            logoUrl = logos(apiKey, match.id).firstOrNull()?.url,
        )
    }

    private suspend inline fun <reified T> call(
        apiKey: String,
        path: String,
        crossinline block: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {},
    ): List<T> {
        val response: HttpResponse = http.get("$BASE_URL/$path") {
            bearerAuth(apiKey)
            block()
        }
        if (response.status.value == 401) throw InvalidApiKeyException()
        if (response.status.value == 404) return emptyList()
        if (!response.status.isSuccess()) throw SteamGridDbException("HTTP ${response.status.value}")
        return response.body<SgdbResponse<T>>().data
    }

    companion object {
        const val BASE_URL = "https://www.steamgriddb.com/api/v2"
    }
}
