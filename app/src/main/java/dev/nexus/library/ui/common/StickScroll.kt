package dev.nexus.library.ui.common

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.abs

/** Palanca derecha, eje vertical: -1 (arriba) … 1 (abajo); 0 dentro de la zona muerta. */
val LocalRightStickY = staticCompositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }

/**
 * Mientras la palanca derecha esté arriba o abajo, desplaza [state] sin mover el foco (como la rueda del
 * mouse). Cuanto más se empuja, más rápido: así siempre se puede volver al principio de una pantalla larga.
 */
@Composable
fun RightStickScroll(state: ScrollableState) {
    val stick = LocalRightStickY.current
    val maxSpeed = with(LocalDensity.current) { MAX_DP_PER_SECOND * density }
    LaunchedEffect(state, stick) {
        snapshotFlow { stick.value != 0f }.distinctUntilChanged().collectLatest { active ->
            if (!active) return@collectLatest
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val seconds = (now - last) / 1_000_000_000f
                last = now
                val v = stick.value
                if (v == 0f) break
                // Curva cuadrática: toques suaves desplazan poco, a fondo va rápido.
                state.scrollBy(v * abs(v) * maxSpeed * seconds)
            }
        }
    }
}

private const val MAX_DP_PER_SECOND = 1600f
