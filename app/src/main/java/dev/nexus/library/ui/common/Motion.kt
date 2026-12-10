package dev.nexus.library.ui.common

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
