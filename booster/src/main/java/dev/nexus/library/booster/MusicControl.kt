package dev.nexus.library.booster

import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.core.content.ContextCompat
import android.content.IntentFilter
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

/** Canción que avisó un reproductor (Spotify con “Estado de transmisión del dispositivo”, Poweramp…). */
data class TrackInfo(
    val title: String,
    val artist: String?,
    val album: String?,
    val source: String,
    val receivedAt: Long,
)

/**
 * Controla la música de otras apps (Spotify, YouTube Music…) sin salir de Nexus ni del juego, enviando las
 * mismas teclas multimedia que unos audífonos. No necesita permisos: a propósito no se usa “Acceso a
 * notificaciones” (Play Protect bloquea las apps instaladas por fuera de la tienda que lo piden).
 */
@Singleton
class MusicControl @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val audio get() = context.getSystemService(AudioManager::class.java)

    private val _track = MutableStateFlow<TrackInfo?>(null)

    /**
     * Canción actual, si el reproductor la anuncia. Sin permisos: Spotify la envía si el usuario activa
     * Ajustes → “Estado de transmisión del dispositivo”; Poweramp, VLC y otros usan el aviso clásico de Android.
     */
    val track: StateFlow<TrackInfo?> = _track.asStateFlow()

    init {
        val filter = IntentFilter().apply {
            addAction(SPOTIFY_METADATA)
            addAction(LEGACY_METADATA)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val title = intent.getStringExtra("track")?.takeIf { it.isNotBlank() } ?: return
                _track.value = TrackInfo(
                    title = title,
                    artist = intent.getStringExtra("artist")?.takeIf { it.isNotBlank() },
                    album = intent.getStringExtra("album")?.takeIf { it.isNotBlank() },
                    source = if (intent.action == SPOTIFY_METADATA) "Spotify" else "Reproductor",
                    receivedAt = System.currentTimeMillis(),
                )
            }
        }
        // Avisos públicos de otras apps: hace falta un receptor exportado (solo escucha estas dos acciones).
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    /** ¿Está sonando música en alguna app? */
    fun isPlaying(): Boolean = audio?.isMusicActive == true

    /** Revisado cada segundo; solo emite cuando cambia. */
    val playingFlow: Flow<Boolean> = flow {
        while (true) {
            emit(isPlaying())
            delay(1_000)
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    fun playPause() = mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

    fun next() = mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)

    fun previous() = mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    private fun mediaKey(code: Int) {
        val now = SystemClock.uptimeMillis()
        audio?.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        audio?.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    private companion object {
        const val SPOTIFY_METADATA = "com.spotify.music.metadatachanged"
        const val LEGACY_METADATA = "com.android.music.metachanged"
    }
}
