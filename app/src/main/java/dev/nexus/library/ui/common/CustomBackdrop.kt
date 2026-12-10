package dev.nexus.library.ui.common

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import android.view.Surface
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
 * Video en bucle, sin sonido y recortado para llenar la pantalla. Se pausa cuando la app pasa a segundo plano
 * (o mientras juegas) y sigue al volver.
 */
@Composable
private fun LoopingVideo(uri: Uri, modifier: Modifier = Modifier) {
    val player = remember(uri) { LoopingPlayer(uri) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> player.resume()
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
    AndroidView(factory = { context -> TextureView(context).also { player.attach(it) } }, modifier = modifier)
}

private class LoopingPlayer(private val uri: Uri) : TextureView.SurfaceTextureListener {
    private var mediaPlayer: MediaPlayer? = null
    private var surface: Surface? = null
    private var view: TextureView? = null
    private var prepared = false
    private var wantsPlay = true

    fun attach(textureView: TextureView) {
        view = textureView
        textureView.surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        val context = view?.context ?: return
        val s = Surface(texture).also { surface = it }
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(context, uri)
                setSurface(s)
                isLooping = true
                setVolume(0f, 0f)
                setOnVideoSizeChangedListener { _, w, h -> cropToFill(w, h) }
                setOnPreparedListener {
                    prepared = true
                    cropToFill(it.videoWidth, it.videoHeight)
                    if (wantsPlay) it.start()
                }
                setOnErrorListener { _, what, extra ->
                    Log.w("Nexus", "No se pudo reproducir el video de fondo ($what/$extra)")
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            // Archivo borrado o permiso perdido: se queda el fondo oscuro.
            Log.w("Nexus", "No se pudo abrir el video de fondo", e)
        }
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
        mediaPlayer?.let { if (prepared) cropToFill(it.videoWidth, it.videoHeight) }
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    /** Escala tipo “recortar”: el video llena la pantalla sin deformarse. */
    private fun cropToFill(videoW: Int, videoH: Int) {
        val v = view ?: return
        if (videoW <= 0 || videoH <= 0 || v.width == 0 || v.height == 0) return
        val viewW = v.width.toFloat()
        val viewH = v.height.toFloat()
        val scale = maxOf(viewW / videoW, viewH / videoH)
        v.setTransform(Matrix().apply { setScale(videoW * scale / viewW, videoH * scale / viewH, viewW / 2, viewH / 2) })
    }

    fun pause() {
        wantsPlay = false
        mediaPlayer?.let { if (prepared && it.isPlaying) it.pause() }
    }

    fun resume() {
        wantsPlay = true
        mediaPlayer?.let { if (prepared && !it.isPlaying) it.start() }
    }

    fun release() {
        prepared = false
        mediaPlayer?.release()
        mediaPlayer = null
        surface?.release()
        surface = null
    }
}
