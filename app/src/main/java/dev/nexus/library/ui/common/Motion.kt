package dev.nexus.library.ui.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay

/**
 * Entrada escalonada: el elemento sube y aparece un poco después que el anterior.
 * Solo se reproduce si [play] es true (p. ej. la primera vez que se muestra la pantalla).
 */
fun Modifier.staggeredEntrance(index: Int, play: Boolean): Modifier = composed {
    val progress = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(STEP_MS * index.coerceAtMost(MAX_STEPS))
            progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 28f * density
    }
}

private const val STEP_MS = 45L
private const val MAX_STEPS = 12

/**
 * Al mover el foco con el mando, desplaza lo justo para que el elemento quede entero y con aire alrededor
 * (incluida la barra de botones de abajo), en vez de pegarlo al borde donde se ve cortado.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ComfortableFocusScroll(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val spec = remember(density) {
        val start = with(density) { 28.dp.toPx() }
        val end = with(density) { 84.dp.toPx() }
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
                val bottomLimit = containerSize - end
                return when {
                    // Más grande que el hueco: alinear arriba.
                    size > bottomLimit - start -> offset - start
                    offset < start -> offset - start
                    offset + size > bottomLimit -> offset + size - bottomLimit
                    else -> 0f
                }
            }
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}
