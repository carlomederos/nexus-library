package dev.nexus.library.booster

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.scale
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

/** Lo que suena ahora en otra app (Spotify, YouTube Music…). */
data class NowPlaying(
    val title: String,
    val artist: String?,
    val appLabel: String,
    val art: Bitmap?,
    val playing: Boolean,
    val packageName: String,
) {
    /** Para no redibujar cada segundo: la carátula llega como un objeto nuevo en cada lectura. */
    internal val key get() = "$packageName|$title|$artist|$playing"
}

/**
 * Controla la música de otras apps sin salir de Nexus ni del juego.
 * - Pausar, siguiente y anterior funcionan siempre: se envían como las teclas multimedia de unos audífonos.
 * - Ver qué suena (título, artista, carátula) necesita “Acceso a notificaciones”, que el usuario concede una vez.
 */
@Singleton
class MusicControl @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val audio get() = context.getSystemService(AudioManager::class.java)
    private val sessions get() = context.getSystemService(MediaSessionManager::class.java)

    fun hasAccess(): Boolean = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun accessIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun controller(): MediaController? {
        if (!hasAccess()) return null
        val list = runCatching {
            sessions?.getActiveSessions(ComponentName(context, MusicListenerService::class.java))
        }.getOrNull().orEmpty()
        return list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
    }

    fun nowPlaying(): NowPlaying? {
        val c = controller() ?: return null
        val meta = c.metadata ?: return null
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return null
        val art = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        return NowPlaying(
            title = title,
            artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
            appLabel = labelOf(c.packageName),
            art = art?.let(::thumbnail),
            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            packageName = c.packageName,
        )
    }

    /** Lo que suena, revisado cada segundo; solo emite cuando cambia la canción o el estado. */
    val nowPlayingFlow: Flow<NowPlaying?> = flow {
        while (true) {
            emit(runCatching { nowPlaying() }.getOrNull())
            delay(1_000)
        }
    }.distinctUntilChanged { a, b -> a?.key == b?.key }.flowOn(Dispatchers.Default)

    fun playPause() {
        val c = controller()
        if (c != null) {
            if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
        } else {
            mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    fun next() = controller()?.transportControls?.skipToNext() ?: mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)

    fun previous() = controller()?.transportControls?.skipToPrevious() ?: mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    private fun mediaKey(code: Int) {
        val now = SystemClock.uptimeMillis()
        audio?.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        audio?.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    private fun labelOf(pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun thumbnail(b: Bitmap): Bitmap {
        val max = 160
        if (b.width <= max && b.height <= max) return b
        val ratio = max.toFloat() / maxOf(b.width, b.height)
        return b.scale((b.width * ratio).toInt().coerceAtLeast(1), (b.height * ratio).toInt().coerceAtLeast(1))
    }
}

/**
 * Solo existe para que Android nos deje leer las sesiones de música (título y carátula de lo que suena).
 * No lee ni guarda notificaciones.
 */
class MusicListenerService : NotificationListenerService()
