package dev.nexus.library.core.network.wikipedia

import dev.nexus.library.core.network.steamgriddb.TitleMatcher

/**
 * Elige el artículo de Wikipedia que corresponde a un juego. Es más estricto que la búsqueda de
 * carátulas: una descripción equivocada (p. ej. la de una secuela) es peor que no mostrar ninguna.
 */
object WikiGameMatcher {

    /** “videojuego de 1990”, “videojuego de Pokémon”, “2012 video game”, “video game”. */
    fun isGameDescription(description: String?): Boolean {
        val d = description?.lowercase()?.trim() ?: return false
        if (EXCLUDED.any { it in d }) return false
        return d.startsWith("videojuego") || Regex("\\bvideo ?game\\b").containsMatchIn(d)
    }

    fun bestMatch(title: String, pages: List<WikiSearchPage>): WikiSearchPage? {
        val target = TitleMatcher.normalize(title)
        if (target.isEmpty()) return null
        return pages
            .filter { isGameDescription(it.description) }
            .map { it to similarity(target, TitleMatcher.normalize(it.title)) }
            .filter { it.second >= MIN_SCORE }
            .maxByOrNull { it.second }
            ?.first
    }

    fun releaseYear(description: String?): Int? =
        description?.let { Regex("\\b(19[5-9]\\d|20\\d\\d)\\b").find(it)?.value?.toInt() }

    /** Igualdad exacta o casi todas las palabras en común (sin aceptar prefijos: “Crash Bandicoot” ≠ “Crash Bandicoot 3”). */
    internal fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val wa = a.split(' ').toSet()
        val wb = b.split(' ').toSet()
        val union = wa.union(wb).size.toDouble()
        return if (union == 0.0) 0.0 else wa.intersect(wb).size / union
    }

    private const val MIN_SCORE = 0.8
    private val EXCLUDED = listOf(
        "serie de videojuegos", "franquicia", "personaje", "empresa", "compañía", "desarrolladora",
        "series", "franchise", "character", "company", "developer", "publisher", "disambiguation", "desambiguación",
    )
}
