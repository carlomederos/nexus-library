package dev.nexus.library.core.model

/** Tamaño de las carátulas en Inicio y Biblioteca, elegido por el usuario. */
enum class CoverSize(val widthDp: Int, val label: String) {
    SMALL(108, "chicas"),
    MEDIUM(140, "medianas"),
    LARGE(184, "grandes"),
    ;

    fun bigger(): CoverSize = entries.getOrElse(ordinal + 1) { this }
    fun smaller(): CoverSize = entries.getOrElse(ordinal - 1) { this }

    companion object {
        fun fromName(name: String?): CoverSize = entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}
