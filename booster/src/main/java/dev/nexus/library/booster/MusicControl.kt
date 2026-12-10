package dev.nexus.library.booster

import java.net.URLEncoder
import java.net.URL
import java.net.HttpURLConnection
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import androidx.core.graphics.scale
import android.graphics.BitmapFactory
import android.graphics.Bitmap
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
    /** Id de Spotify (spotify:track:…) para pedir la portada. */
    val spotifyId: String? = null,
    /** Portada pequeña; llega un momento después que el título. */
    val art: Bitmap? = null,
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
            addAction(SPOTIFY_PLAYBACK)
            addAction(LEGACY_METADATA)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (intent.action == SPOTIFY_PLAYBACK) {
                    // Spotify avisa al instante si suena o se pausó; Android tarda en notarlo (fundido del audio).
                    if (intent.hasExtra("playing")) assume(intent.getBooleanExtra("playing", false), 3_000)
                    return
                }
                val title = intent.getStringExtra("track")?.takeIf { it.isNotBlank() } ?: return
                val id = intent.getStringExtra("id")?.takeIf { intent.action == SPOTIFY_METADATA && it.startsWith("spotify:track:") }
                val previous = _track.value
                _track.value = TrackInfo(
                    title = title,
                    artist = intent.getStringExtra("artist")?.takeIf { it.isNotBlank() },
                    album = intent.getStringExtra("album")?.takeIf { it.isNotBlank() },
                    source = if (intent.action == SPOTIFY_METADATA) "Spotify" else "Reproductor",
                    receivedAt = System.currentTimeMillis(),
                    spotifyId = id,
                    // Misma canción (Spotify reenvía el aviso al pausar): se conserva la portada ya descargada.
                    art = previous?.art?.takeIf { previous.spotifyId != null && previous.spotifyId == id },
                )
                if (id != null && _track.value?.art == null) loadArt(id)
            }
        }
        // Avisos públicos de otras apps: hace falta un receptor exportado (solo escucha estas dos acciones).
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    // Tras pulsar un botón, Android sigue diciendo “sonando” mientras el audio se desvanece (~1 s). Durante un
    // momento se da por buena la acción del usuario para que el icono cambie al instante.
    @Volatile private var assumed = false
    @Volatile private var assumedUntil = 0L

    private fun assume(playing: Boolean, forMs: Long) {
        assumed = playing
        assumedUntil = SystemClock.uptimeMillis() + forMs
    }

    /** ¿Está sonando música en alguna app? */
    fun isPlaying(): Boolean =
        if (SystemClock.uptimeMillis() < assumedUntil) assumed else audio?.isMusicActive == true

    /** Revisado varias veces por segundo (es una consulta barata); solo emite cuando cambia. */
    val playingFlow: Flow<Boolean> = flow {
        while (true) {
            emit(isPlaying())
            delay(300)
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var artJob: Job? = null

    /**
     * Portada desde la página pública de Spotify (oEmbed): no necesita cuenta ni clave. Solo se pide el id de
     * la canción que Spotify ya anunció; si falla (sin internet) se queda la nota ♪.
     */
    private fun loadArt(spotifyId: String) {
        artJob?.cancel()
        artJob = io.launch {
            val art = runCatching {
                val trackUrl = "https://open.spotify.com/track/" + spotifyId.removePrefix("spotify:track:")
                val oembed = httpGet("https://open.spotify.com/oembed?url=" + URLEncoder.encode(trackUrl, "UTF-8"))
                val thumb = Json.parseToJsonElement(String(oembed)).jsonObject["thumbnail_url"]?.jsonPrimitive?.content
                    ?: return@runCatching null
                val bytes = httpGet(thumb)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { b ->
                    if (b.width > 300) b.scale(300, (300f * b.height / b.width).toInt().coerceAtLeast(1)) else b
                }
            }.getOrNull() ?: return@launch
            _track.update { current -> if (current?.spotifyId == spotifyId) current.copy(art = art) else current }
        }
    }

    private fun httpGet(url: String): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 6_000
        conn.readTimeout = 6_000
        return try {
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    fun playPause() {
        assume(!isPlaying(), 2_500)
        mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun next() {
        assume(true, 1_500)
        mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun previous() {
        assume(true, 1_500)
        mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    private fun mediaKey(code: Int) {
        val now = SystemClock.uptimeMillis()
        audio?.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        audio?.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    private companion object {
        const val SPOTIFY_METADATA = "com.spotify.music.metadatachanged"
        const val SPOTIFY_PLAYBACK = "com.spotify.music.playbackstatechanged"
        const val LEGACY_METADATA = "com.android.music.metachanged"
    }
}
