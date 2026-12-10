package dev.nexus.library.navigation

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import dev.nexus.library.booster.NowPlaying
import dev.nexus.library.core.designsystem.theme.NexusColors

/** Acciones de música que la barra le pide al shell. */
class MusicActions(
    val playPause: () -> Unit,
    val next: () -> Unit,
    val previous: () -> Unit,
    val hasAccess: () -> Boolean,
    val requestAccess: () -> Unit,
)

/**
 * Música en la barra superior: carátula y botón de pausa de lo que suena en otra app (Spotify, YouTube Music…).
 * Al tocarla se abre un mini reproductor con anterior / pausa / siguiente.
 */
@Composable
internal fun MusicChip(nowPlaying: NowPlaying?, compact: Boolean, actions: MusicActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(NexusColors.Surface.copy(alpha = 0.85f))
                .border(1.dp, if (open) NexusColors.Glow.copy(alpha = 0.6f) else NexusColors.Outline, RoundedCornerShape(50))
                .focusProperties { canFocus = false }
                .clickable(remember { MutableInteractionSource() }, indication = null) { open = !open }
                .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Artwork(nowPlaying, 30.dp)
            if (nowPlaying != null && !compact) {
                Text(
                    nowPlaying.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = NexusColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 130.dp),
                )
            }
            if (nowPlaying != null) {
                MediaIcon(if (nowPlaying.playing) MediaKind.Pause else MediaKind.Play, NexusColors.TextPrimary, 14.dp)
            }
        }
        if (open) {
            val gap = with(LocalDensity.current) { 52.dp.roundToPx() }
            val appear = remember { MutableTransitionState(false).apply { targetState = true } }
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, gap),
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = true),
            ) {
                AnimatedVisibility(
                    visibleState = appear,
                    enter = fadeIn(tween(160)) + scaleIn(tween(200), initialScale = 0.92f, transformOrigin = TransformOrigin(1f, 0f)),
                ) {
                    MusicPanel(nowPlaying, actions)
                }
            }
        }
    }
}

@Composable
private fun MusicPanel(nowPlaying: NowPlaying?, actions: MusicActions) {
    val hasAccess = remember { actions.hasAccess() }
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .width(320.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(NexusColors.Surface.copy(alpha = 0.97f))
            .border(1.dp, NexusColors.Outline, RoundedCornerShape(18.dp))
            .padding(18.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(nowPlaying, 64.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    nowPlaying?.title ?: "Música",
                    style = MaterialTheme.typography.titleMedium,
                    color = NexusColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    nowPlaying?.let { listOfNotNull(it.artist, it.appLabel).joinToString(" · ") }
                        ?: "Controla lo que suena en Spotify, YouTube Music y otras apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexusColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            RoundControl(MediaKind.Previous, primary = false, onClick = actions.previous)
            RoundControl(if (nowPlaying?.playing == true) MediaKind.Pause else MediaKind.Play, primary = true, onClick = actions.playPause)
            RoundControl(MediaKind.Next, primary = false, onClick = actions.next)
        }
        if (!hasAccess) {
            Text(
                "Los botones ya funcionan. Para ver qué canción suena, permite a Nexus el “Acceso a notificaciones” " +
                    "(solo lee la música, nada más).",
                style = MaterialTheme.typography.bodySmall,
                color = NexusColors.TextMuted,
            )
            TextButton(onClick = actions.requestAccess) { Text("Permitir acceso", color = NexusColors.Glow) }
        }
    }
}

@Composable
private fun RoundControl(kind: MediaKind, primary: Boolean, onClick: () -> Unit) {
    val size = if (primary) 56.dp else 44.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (primary) Brush.horizontalGradient(listOf(NexusColors.Glow, NexusColors.GlowCyan))
                else Brush.linearGradient(listOf(NexusColors.SurfaceHigh, NexusColors.SurfaceHigh)),
            )
            .clickable(onClick = onClick),
    ) {
        MediaIcon(kind, if (primary) NexusColors.Void else NexusColors.TextPrimary, if (primary) 20.dp else 16.dp)
    }
}

@Composable
private fun Artwork(nowPlaying: NowPlaying?, size: Dp) {
    val shape = if (size > 40.dp) RoundedCornerShape(12.dp) else CircleShape
    val art = nowPlaying?.art
    val image = remember(art) { art?.asImageBitmap() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(NexusColors.Accent, NexusColors.GlowCyan))),
    ) {
        if (image != null) {
            Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        } else {
            Text("♪", color = NexusColors.Void, style = if (size > 40.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium)
        }
    }
}

internal enum class MediaKind { Play, Pause, Next, Previous }

/** Iconos multimedia dibujados (sin depender de emojis, que cambian según el teléfono). */
@Composable
internal fun MediaIcon(kind: MediaKind, color: Color, size: Dp) {
    Canvas(Modifier.size(size)) { drawMedia(kind, color) }
}

private fun DrawScope.drawMedia(kind: MediaKind, color: Color) {
    val w = size.width
    val h = size.height
    fun triangle(left: Float, right: Float, pointRight: Boolean) = Path().apply {
        if (pointRight) {
            moveTo(left, 0f); lineTo(right, h / 2); lineTo(left, h)
        } else {
            moveTo(right, 0f); lineTo(left, h / 2); lineTo(right, h)
        }
        close()
    }
    when (kind) {
        MediaKind.Play -> drawPath(triangle(w * 0.12f, w * 0.95f, true), color)
        MediaKind.Pause -> {
            drawRect(color, Offset(w * 0.12f, 0f), androidx.compose.ui.geometry.Size(w * 0.28f, h))
            drawRect(color, Offset(w * 0.6f, 0f), androidx.compose.ui.geometry.Size(w * 0.28f, h))
        }
        MediaKind.Next -> {
            drawPath(triangle(0f, w * 0.78f, true), color)
            drawRect(color, Offset(w * 0.8f, 0f), androidx.compose.ui.geometry.Size(w * 0.18f, h))
        }
        MediaKind.Previous -> {
            drawRect(color, Offset(0f, 0f), androidx.compose.ui.geometry.Size(w * 0.18f, h))
            drawPath(triangle(w * 0.22f, w, false), color)
        }
    }
}
