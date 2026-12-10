package dev.nexus.library.booster

/**
 * Icono que se transforma de ▶ (t = 0) a ❚❚ (t = 1): el triángulo se parte en dos cuadriláteros que se
 * convierten en las dos barras. Lo usan la burbuja (Canvas) y la barra de Nexus (Compose).
 */
object PlayPauseMorph {
    // Cada cuadrilátero: x,y de arriba-izq, arriba-der, abajo-der, abajo-izq, en una caja de 0..1.
    private val PLAY = floatArrayOf(
        0.15f, 0f, 0.55f, 0.25f, 0.55f, 0.75f, 0.15f, 1f,
        0.55f, 0.25f, 0.95f, 0.5f, 0.95f, 0.5f, 0.55f, 0.75f,
    )
    private val PAUSE = floatArrayOf(
        0.12f, 0f, 0.4f, 0f, 0.4f, 1f, 0.12f, 1f,
        0.6f, 0f, 0.88f, 0f, 0.88f, 1f, 0.6f, 1f,
    )

    /** 16 valores (dos cuadriláteros) ya escalados a la caja [left, top, left+size, top+size]. */
    fun points(t: Float, left: Float, top: Float, size: Float, out: FloatArray = FloatArray(16)): FloatArray {
        val k = t.coerceIn(0f, 1f)
        for (i in 0 until 16) {
            val v = PLAY[i] + (PAUSE[i] - PLAY[i]) * k
            out[i] = (if (i % 2 == 0) left else top) + v * size
        }
        return out
    }
}
