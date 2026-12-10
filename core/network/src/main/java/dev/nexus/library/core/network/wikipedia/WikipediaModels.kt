package dev.nexus.library.core.network.wikipedia

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class WikiSearchResponse(val pages: List<WikiSearchPage> = emptyList())

@Serializable
data class WikiSearchPage(
    val key: String,
    val title: String,
    val description: String? = null,
)

@Serializable
internal data class WikiSummary(
    val type: String = "",
    val title: String = "",
    val description: String? = null,
    val extract: String = "",
    @SerialName("content_urls") val contentUrls: WikiContentUrls? = null,
)

@Serializable
internal data class WikiContentUrls(val desktop: WikiPageUrl? = null)

@Serializable
internal data class WikiPageUrl(val page: String? = null)

/** Ficha de un juego obtenida de Wikipedia. [sourceUrl] se muestra como atribución (licencia CC BY-SA). */
data class GameInfo(
    val description: String,
    val releaseYear: Int?,
    val sourceUrl: String,
    val language: String,
)
