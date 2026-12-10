package dev.nexus.library.core.network.libretro

import dev.nexus.library.core.network.steamgriddb.TitleMatcher
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Carátulas de la colección pública libretro-thumbnails (las mismas que usa RetroArch). No necesita API key:
 * es la fuente de respaldo para ROMs cuando no hay SteamGridDB o no encontró el juego.
 */
@Singleton
class LibretroThumbnailsClient @Inject constructor(
    private val http: HttpClient,
) {
    /** Nombres de archivo (sin “.png”) de todas las carátulas del sistema; null si el sistema no está en la colección. */
    suspend fun boxartNames(platformId: String): List<String>? {
        val repo = REPOS[platformId] ?: return null
        val root = tree("$API/$repo/git/trees/master") ?: return null
        val sha = root.tree.firstOrNull { it.path == BOXARTS && it.type == "tree" }?.sha ?: return emptyList()
        val boxarts = tree("$API/$repo/git/trees/$sha") ?: return null
        return boxarts.tree.filter { it.type == "blob" && it.path.endsWith(".png") }.map { it.path.removeSuffix(".png") }
    }

    fun boxartUrl(platformId: String, name: String): String? {
        val repo = REPOS[platformId] ?: return null
        return "$RAW/$repo/master/$BOXARTS/${"$name.png".encodeURLPathPart()}"
    }

    private suspend fun tree(url: String): GhTree? {
        val response: HttpResponse = http.get(url) {
            header("Accept", "application/vnd.github+json")
            header("User-Agent", "NexusLibrary-Android")
        }
        if (response.status.value == 404) return null
        if (!response.status.isSuccess()) throw LibretroException("HTTP ${response.status.value}")
        return response.body()
    }

    companion object {
        private const val API = "https://api.github.com/repos/libretro-thumbnails"
        private const val RAW = "https://raw.githubusercontent.com/libretro-thumbnails"
        private const val BOXARTS = "Named_Boxarts"

        val REPOS = mapOf(
            "nes" to "Nintendo_-_Nintendo_Entertainment_System",
            "snes" to "Nintendo_-_Super_Nintendo_Entertainment_System",
            "gb" to "Nintendo_-_Game_Boy",
            "gbc" to "Nintendo_-_Game_Boy_Color",
            "gba" to "Nintendo_-_Game_Boy_Advance",
            "n64" to "Nintendo_-_Nintendo_64",
            "nds" to "Nintendo_-_Nintendo_DS",
            "3ds" to "Nintendo_-_Nintendo_3DS",
            "gc" to "Nintendo_-_GameCube",
            "wii" to "Nintendo_-_Wii",
            "genesis" to "Sega_-_Mega_Drive_-_Genesis",
            "psx" to "Sony_-_PlayStation",
            "ps2" to "Sony_-_PlayStation_2",
            "psp" to "Sony_-_PlayStation_Portable",
        )
    }
}

class LibretroException(message: String) : Exception(message)

@Serializable
internal data class GhTree(val tree: List<GhEntry> = emptyList())

@Serializable
internal data class GhEntry(val path: String, val type: String, val sha: String)

/** Elige la carátula de libretro que corresponde a una ROM. Lógica pura para poder testearla. */
object LibretroMatcher {

    /** libretro sustituye estos caracteres por “_” en los nombres de archivo. */
    fun sanitize(name: String): String = name.replace(Regex("""[&*/:`<>?\\|"]"""), "_")

    /** “Legend of Zelda, The - …” y “The Legend of Zelda - …” deben compararse igual. */
    private fun key(title: String): String =
        TitleMatcher.normalize(title).split(' ').filterNot { it in ARTICLES }.joinToString(" ")

    /**
     * 1. Nombre de archivo idéntico (ROMs con nombre No-Intro, lo más habitual).
     * 2. Si no, el título más parecido, prefiriendo la versión de EE. UU./mundial y descartando betas y demos.
     */
    fun bestMatch(fileBaseName: String, title: String, names: Collection<String>): String? {
        val exact = sanitize(fileBaseName)
        if (exact in names) return exact
        val target = key(title)
        if (target.isEmpty()) return null
        return names.asSequence()
            .map { it to TitleMatcher.score(target, key(it)) }
            .filter { it.second >= MIN_SCORE }
            .maxWithOrNull(compareBy<Pair<String, Double>>({ it.second }, { regionScore(it.first) }, { -it.first.length }))
            ?.first
    }

    private fun regionScore(name: String): Int {
        val n = name.lowercase()
        var score = when {
            "(usa" in n || "usa)" in n || ", usa" in n -> 4
            "(world" in n -> 3
            "europe" in n -> 2
            else -> 0
        }
        if (listOf("(beta", "(proto", "(demo", "(sample", "(kiosk", "(pirate", "(hack").any { it in n }) score -= 10
        return score
    }

    private val ARTICLES = setOf("the", "a", "an", "el", "la", "los", "las")
    private const val MIN_SCORE = 0.7
}
