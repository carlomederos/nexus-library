package dev.nexus.library.core.network.steamgriddb

import kotlinx.serialization.Serializable

@Serializable
internal data class SgdbResponse<T>(
    val success: Boolean = false,
    val data: List<T> = emptyList(),
)

@Serializable
data class SgdbGame(
    val id: Long,
    val name: String,
    val verified: Boolean = false,
)

@Serializable
data class SgdbImage(
    val id: Long,
    val url: String,
    val thumb: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val style: String? = null,
    val nsfw: Boolean = false,
    val humor: Boolean = false,
    val score: Int = 0,
)

/** Juego de arte completo para un juego: carátula vertical, banner ancho y logo. */
data class GameArtwork(
    val coverUrl: String?,
    val heroUrl: String?,
    val logoUrl: String?,
)
