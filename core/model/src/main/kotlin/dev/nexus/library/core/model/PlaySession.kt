package dev.nexus.library.core.model

/** Una partida terminada. */
data class PlaySession(
    val gameId: String,
    val startedAt: Long,
    val endedAt: Long,
) {
    val durationMs: Long get() = (endedAt - startedAt).coerceAtLeast(0)
}
