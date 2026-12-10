package dev.nexus.library.core.network.steamgriddb

import java.text.Normalizer

/** Elige el resultado de búsqueda que realmente corresponde al juego (evita carátulas equivocadas). */
object TitleMatcher {

    fun normalize(title: String): String =
        Normalizer.normalize(title, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")              // acentos
            .lowercase()
            .replace(Regex("[™®©]"), "")
            .replace(Regex("[\\(\\[].*?[\\)\\]]"), " ")  // (USA), [!], (Rev 1)…
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    fun bestMatch(title: String, results: List<SgdbGame>): SgdbGame? {
        val target = normalize(title)
        if (target.isEmpty()) return null
        val scored = results.map { it to score(target, normalize(it.name)) }
        return scored.filter { it.second >= MIN_SCORE }.maxByOrNull { it.second }?.first
    }

    /** 1.0 = idéntico. Combina igualdad exacta, prefijo (subtítulos) y similitud de palabras (Jaccard). */
    internal fun score(a: String, b: String): Double {
        if (a == b) return 1.0
        if (b.startsWith("$a ") || a.startsWith("$b ")) return 0.9
        val wa = a.split(' ').toSet()
        val wb = b.split(' ').toSet()
        val inter = wa.intersect(wb).size.toDouble()
        val union = wa.union(wb).size.toDouble()
        return if (union == 0.0) 0.0 else inter / union
    }

    private const val MIN_SCORE = 0.6
}
