package dev.nexus.library.core.model

/** Un juego de la biblioteca: puede ser una app Android instalada o una ROM de emulador. */
data class Game(
    val id: String,
    val title: String,
    val type: GameType,
    val platformId: String,
    val packageName: String? = null,
    val romUri: String? = null,
    /** Emulador elegido solo para este juego (si es null se usa el predeterminado del sistema). */
    val emulatorOverrideId: String? = null,
    val coverUrl: String? = null,
    val heroUrl: String? = null,
    val logoUrl: String? = null,
    val dominantColor: Int? = null,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    /** Solo juegos nativos: false si la app se desinstaló (se conservan favoritos y tiempo jugado). */
    val isInstalled: Boolean = true,
    val addedAt: Long = 0L,
    val lastPlayedAt: Long? = null,
    val totalPlayTimeMs: Long = 0L,
    /** Resumen del juego (de Wikipedia); null si aún no se buscó o no se encontró. */
    val description: String? = null,
    val releaseYear: Int? = null,
    /** Artículo del que sale [description], para citar la fuente. */
    val infoSourceUrl: String? = null,
) {
    companion object {
        fun nativeId(packageName: String) = "apk:$packageName"
        fun romId(hash: String) = "rom:$hash"
    }
}

enum class GameType { NATIVE, ROM }
