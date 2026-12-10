package dev.nexus.library.booster

import android.app.NotificationManager
import android.content.Context
import android.provider.Settings
import android.util.Log
import android.view.Surface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

/** Valores del sistema antes de la sesión, para restaurarlos exactamente igual. null = no se tocó. */
@Serializable
data class SavedSystemState(
    val interruptionFilter: Int? = null,
    val brightnessMode: Int? = null,
    val brightness: Int? = null,
    val screenOffTimeout: Int? = null,
    val accelerometerRotation: Int? = null,
    val userRotation: Int? = null,
)

/**
 * Aplica y revierte ajustes reales del sistema (sin root). Solo toca lo que tiene permiso;
 * lo que no, se omite sin fallar.
 */
@Singleton
class SystemTweaks @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissions: BoosterPermissions,
) {
    private val notifications get() = context.getSystemService(NotificationManager::class.java)
    private val resolver get() = context.contentResolver

    fun apply(settings: BoosterSettings): SavedSystemState {
        var saved = SavedSystemState()
        if (settings.doNotDisturb && permissions.hasDndAccess()) {
            val current = notifications.currentInterruptionFilter
            // Si el usuario ya tenía “No molestar” más estricto, no se cambia ni se restaura.
            if (current == NotificationManager.INTERRUPTION_FILTER_ALL) {
                safely("dnd") { notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
                    ?.let { saved = saved.copy(interruptionFilter = current) }
            }
        }
        if (permissions.canWriteSettings()) {
            if (settings.keepScreenOn) {
                val current = Settings.System.getInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, DEFAULT_TIMEOUT_MS)
                if (current < GAME_TIMEOUT_MS) {
                    safely("timeout") { Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, GAME_TIMEOUT_MS) }
                        ?.let { saved = saved.copy(screenOffTimeout = current) }
                }
            }
            if (settings.lockBrightness) {
                val mode = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
                val level = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                safely("brightness") {
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, percentToLevel(settings.brightnessPercent))
                }?.let { saved = saved.copy(brightnessMode = mode, brightness = level) }
            }
            if (settings.lockRotation) {
                // Juegos en horizontal: se apaga el giro automático y se fija la pantalla acostada. Así los
                // emuladores que siguen la rotación del sistema (melonDS, RetroArch…) abren siempre en horizontal.
                val rotation = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 1)
                val user = Settings.System.getInt(resolver, Settings.System.USER_ROTATION, Surface.ROTATION_0)
                safely("rotation") {
                    Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                    Settings.System.putInt(resolver, Settings.System.USER_ROTATION, Surface.ROTATION_90)
                }?.let { saved = saved.copy(accelerometerRotation = rotation, userRotation = user) }
            }
        }
        return saved
    }

    fun restore(saved: SavedSystemState) {
        saved.interruptionFilter?.let { filter ->
            if (permissions.hasDndAccess()) safely("dnd-restore") { notifications.setInterruptionFilter(filter) }
        }
        if (!permissions.canWriteSettings()) return
        saved.screenOffTimeout?.let { v -> safely("timeout-restore") { Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, v) } }
        saved.brightness?.let { v -> safely("brightness-restore") { Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, v) } }
        saved.brightnessMode?.let { v -> safely("mode-restore") { Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, v) } }
        saved.userRotation?.let { v -> safely("user-rotation-restore") { Settings.System.putInt(resolver, Settings.System.USER_ROTATION, v) } }
        saved.accelerometerRotation?.let { v -> safely("rotation-restore") { Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, v) } }
    }

    private inline fun safely(what: String, block: () -> Unit): Unit? = try {
        block()
    } catch (e: SecurityException) {
        Log.w("NexusBooster", "No se pudo aplicar $what", e)
        null
    } catch (e: IllegalArgumentException) {
        Log.w("NexusBooster", "Valor inválido en $what", e)
        null
    }

    companion object {
        const val GAME_TIMEOUT_MS = 30 * 60 * 1000
        private const val DEFAULT_TIMEOUT_MS = 60_000

        fun percentToLevel(percent: Int): Int = (percent.coerceIn(5, 100) * 255 + 50) / 100
    }
}
