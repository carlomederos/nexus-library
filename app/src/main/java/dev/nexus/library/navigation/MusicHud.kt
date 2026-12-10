package dev.nexus.library.navigation

import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeOut
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.widthIn
import dev.nexus.library.booster.TrackInfo
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import dev.nexus.library.core.designsystem.theme.NexusColors

/** Acciones de música que la barra le pide al shell. */
class MusicActions(
    val playPause: () -> Unit,
    val next: () -> Unit,
    val previous: () -> Unit,
)

/**
 * Música en la barra superior: nota, la canción (si el reproductor la anuncia, como Spotify) y pausa/reproducir.
 * Al tocarla se abre un mini reproductor con anterior / pausa / siguiente.
 */
@Composable
internal fun MusicChip(playing: Boolean, track: TrackInfo?, compact: Boolean, actions: MusicActions) {
    var open by remember { mutableStateOf(false) }
    // Solo se ve mientras algo suena; al pausar se queda 30 s (o mientras el panel siga abierto) para poder reanudar.
    var recentlyPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(playing) {
        if (playing) recentlyPlaying = true else { delay(30_000); recentlyPlaying = false }
    }
    val visible = playing || recentlyPlaying || open
    AnimatedVisibility(visible, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
    Box(Modifier.padding(end = if (compact) 8.dp else 10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(NexusColors.Surface.copy(alpha = 0.85f))
                .border(1.dp, if (open) NexusColors.Glow.copy(alpha = 0.6f) else NexusColors.Outline, RoundedCornerShape(50))
                .focusProperties { canFocus = false }
                .clickable(remember { MutableInteractionSource() }, indication = null) { open = !open }
                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        ) {
            NoteBadge(playing, 30.dp, track?.art)
            track?.let {
                Column(Modifier.widthIn(max = if (compact) 110.dp else 170.dp)) {
                    Text(it.title, style = MaterialTheme.typography.labelMedium, color = NexusColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    it.artist?.let { artist ->
                        Text(artist, style = MaterialTheme.typography.labelSmall, color = NexusColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            MediaIcon(if (playing) MediaKind.Pause else MediaKind.Play, NexusColors.TextPrimary, 14.dp)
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
                    MusicPanel(playing, track, actions)
                }
            }
        }
    }
    }
}

@Composable
private fun MusicPanel(playing: Boolean, track: TrackInfo?, actions: MusicActions) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .width(300.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(NexusColors.Surface.copy(alpha = 0.97f))
            .border(1.dp, NexusColors.Outline, RoundedCornerShape(18.dp))
            .padding(18.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            NoteBadge(playing, 56.dp, track?.art)
            Column(Modifier.weight(1f)) {
                Text(
                    track?.title ?: if (playing) "Sonando" else "Música en pausa",
                    style = MaterialTheme.typography.titleMedium,
                    color = NexusColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    track?.let { listOfNotNull(it.artist, it.album).joinToString(" · ").ifEmpty { it.source } }
                        ?: "Controla Spotify, YouTube Music y otras apps. Select del mando: pausa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexusColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                track?.let {
                    Text("vía ${it.source}" + if (playing) "" else " · en pausa", style = MaterialTheme.typography.labelSmall, color = NexusColors.TextMuted)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            RoundControl(MediaKind.Previous, primary = false, onClick = actions.previous)
            RoundControl(if (playing) MediaKind.Pause else MediaKind.Play, primary = true, onClick = actions.playPause)
            RoundControl(MediaKind.Next, primary = false, onClick = actions.next)
        }
        if (track == null) {
            Text(
                "¿Usas Spotify? Para ver aquí la canción y su portada: en Spotify ve a Configuración → Reproducción, " +
                    "activa “Mostrar lo que escuchas” (Device Broadcast Status) y cambia de canción.",
                style = MaterialTheme.typography.bodySmall,
                color = NexusColors.TextMuted,
            )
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

/** Nota musical sobre degradado; brilla (verde) mientras suena algo. */
@Composable
private fun NoteBadge(playing: Boolean, size: Dp, art: android.graphics.Bitmap? = null) {
    val image = remember(art) { art?.asImageBitmap() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(if (size > 40.dp) RoundedCornerShape(14.dp) else CircleShape)
            .background(
                Brush.linearGradient(
                    if (playing) listOf(NexusColors.Glow, NexusColors.GlowCyan) else listOf(NexusColors.Accent, NexusColors.SurfaceHigh),
                ),
            ),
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
