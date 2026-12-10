package dev.nexus.library.booster

/** Qué hace el modo juego. Todo se revierte al terminar la sesión. */
data class BoosterSettings(
    val enabled: Boolean = true,
    /** “No molestar” en modo prioridad: sin notificaciones ni banners (alarmas y prioritarios según tu sistema). */
    val doNotDisturb: Boolean = true,
    /** La pantalla no se apaga durante cutscenes o pausas. */
    val keepScreenOn: Boolean = true,
    /** Desactiva el brillo automático y fija este nivel (evita saltos y algo de calor). */
    val lockBrightness: Boolean = false,
    val brightnessPercent: Int = 70,
    /** Desactiva la rotación automática mientras juegas. */
    val lockRotation: Boolean = false,
    /** Burbuja flotante con batería, temperatura y duración de la sesión. */
    val overlay: Boolean = false,
    /** Notificación si el teléfono se calienta demasiado. */
    val thermalWarning: Boolean = true,
)
