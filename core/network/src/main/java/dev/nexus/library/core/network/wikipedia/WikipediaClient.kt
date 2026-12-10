package dev.nexus.library.core.network.wikipedia

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton

class WikipediaException(message: String) : Exception(message)

/**
 * Descripciones de juegos desde Wikipedia (API pública, sin clave). Busca primero en español y,
 * si no hay artículo del juego, en inglés. Solo se envía el nombre del juego.
 */
@Singleton
class WikipediaClient @Inject constructor(
    private val http: HttpClient,
) {
    suspend fun findGameInfo(title: String): GameInfo? {
        for (lang in LANGUAGES) {
            val page = WikiGameMatcher.bestMatch(title, search(lang, title)) ?: continue
            val summary = summary(lang, page.key) ?: continue
            if (summary.type != "standard" || summary.extract.isBlank()) continue
            return GameInfo(
                description = summary.extract.trim(),
                releaseYear = WikiGameMatcher.releaseYear(summary.description ?: page.description),
                sourceUrl = summary.contentUrls?.desktop?.page ?: "https://$lang.wikipedia.org/wiki/${page.key}",
                language = lang,
            )
        }
        return null
    }

    private suspend fun search(lang: String, title: String): List<WikiSearchPage> {
        val response = http.get("https://$lang.wikipedia.org/w/rest.php/v1/search/page") {
            parameter("q", title)
            parameter("limit", 8)
        }
        if (!response.status.isSuccess()) throw WikipediaException("HTTP ${response.status.value}")
        return response.body<WikiSearchResponse>().pages
    }

    private suspend fun summary(lang: String, key: String): WikiSummary? {
        val response = http.get("https://$lang.wikipedia.org/api/rest_v1/page/summary/${key.encodeURLPathPart()}")
        if (response.status.value == 404) return null
        if (!response.status.isSuccess()) throw WikipediaException("HTTP ${response.status.value}")
        return response.body()
    }

    private companion object {
        val LANGUAGES = listOf("es", "en")
    }
}
