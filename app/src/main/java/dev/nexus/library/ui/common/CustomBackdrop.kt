package dev.nexus.library.ui.common

import androidx.compose.ui.platform.LocalContext
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.VideoSize
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.model.AppBackground
import dev.nexus.library.core.model.BackgroundMode

/** Imagen o video elegidos por el usuario detrás de la interfaz, con un velo oscuro para que todo se lea. */
@Composable
fun CustomBackdrop(background: AppBackground) {
    val uri = background.uri?.let(Uri::parse) ?: return
    when (background.effectiveMode) {
        BackgroundMode.IMAGE -> AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        BackgroundMode.VIDEO -> LoopingVideo(uri, Modifier.fillMaxSize())
        else -> return
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to NexusColors.Void.copy(alpha = 0.55f),
                    0.5f to NexusColors.Void.copy(alpha = 0.62f),
                    1f to NexusColors.Void.copy(alpha = 0.88f),
                ),
            ),
    )
}

/**
 * Video en bucle infinito, sin sonido y recortado para llenar la pantalla. ExoPlayer deja cargado el
 * inicio antes de que termine, así el salto del final al principio no se detiene (como un fondo animado).
 * Se pausa cuando la app pasa a segundo plano (o mientras juegas) y sigue al volver.
 */
@Composable
private fun LoopingVideo(uri: Uri, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            // Sin pista de audio: no se decodifica ni roba el audio a otras apps.
            trackSelectionParameters = trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    Log.w("Nexus", "No se pudo reproducir el video de fondo", error)
                }
            })
            prepare()
            playWhenReady = true
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> player.play()
                Lifecycle.Event.ON_STOP -> player.pause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.release()
        }
    }
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).also { view ->
                player.setVideoTextureView(view)
                player.addListener(object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: VideoSize) = view.cropToFill(videoSize.width, videoSize.height)
                })
                view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                    (v as TextureView).cropToFill(player.videoSize.width, player.videoSize.height)
                }
            }
        },
        modifier = modifier,
    )
}

/** Escala tipo “recortar”: el video llena la pantalla sin deformarse. */
private fun TextureView.cropToFill(videoW: Int, videoH: Int) {
    if (videoW <= 0 || videoH <= 0 || width == 0 || height == 0) return
    val viewW = width.toFloat()
    val viewH = height.toFloat()
    val scale = maxOf(viewW / videoW, viewH / videoH)
    setTransform(Matrix().apply { setScale(videoW * scale / viewW, videoH * scale / viewH, viewW / 2, viewH / 2) })
}
