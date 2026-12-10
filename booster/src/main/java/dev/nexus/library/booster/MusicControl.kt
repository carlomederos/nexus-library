package dev.nexus.library.booster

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
}
