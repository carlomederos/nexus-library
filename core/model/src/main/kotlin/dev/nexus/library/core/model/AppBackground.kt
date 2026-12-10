package dev.nexus.library.core.model

/** Qué se ve detrás de la interfaz. */
enum class BackgroundMode(val label: String) {
    ANIMATED("Animado"),
    SOLID("Oscuro liso"),
    IMAGE("Imagen"),
    VIDEO("Video"),
    ;

    companion object {
        fun fromName(name: String?): BackgroundMode = entries.firstOrNull { it.name == name } ?: ANIMATED
    }
}

/** Fondo elegido por el usuario; [uri] es la imagen o el video (content://) cuando aplica. */
data class AppBackground(val mode: BackgroundMode = BackgroundMode.ANIMATED, val uri: String? = null) {
    /** Imagen o video sin archivo elegido: se usa el fondo animado. */
    val effectiveMode: BackgroundMode
        get() = if ((mode == BackgroundMode.IMAGE || mode == BackgroundMode.VIDEO) && uri == null) BackgroundMode.ANIMATED else mode
}
