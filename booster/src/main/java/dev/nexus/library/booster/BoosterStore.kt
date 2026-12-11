package dev.nexus.library.booster

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.boosterStore: DataStore<Preferences> by preferencesDataStore(name = "booster")

/** Sesión en curso. Se guarda en disco para poder restaurar el sistema aunque Android cierre la app. */
@Serializable
data class ActiveSession(
    val gameId: String,
    val gameTitle: String,
    /** Paquete que estará en primer plano: el juego o el emulador. */
    val packageName: String,
    val startedAt: Long,
    val saved: SavedSystemState,
    /**
     * Desde cuándo está el modo juego activado a mano (mosaico de ajustes rápidos), o null. Ese modo sigue
     * activo entre partidas: al terminar un juego se vuelve a él en vez de restaurar el sistema.
     */
    val manualSince: Long? = null,
) {
    /** Modo juego manual sin ninguna partida en curso. */
    val isManualOnly: Boolean get() = gameId.isEmpty()

    companion object {
        fun manual(since: Long, saved: SavedSystemState) =
            ActiveSession(gameId = "", gameTitle = "", packageName = "", startedAt = since, saved = saved, manualSince = since)
    }
}

@Singleton
class BoosterStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val enabled = booleanPreferencesKey("enabled")
        val dnd = booleanPreferencesKey("dnd")
        val screenOn = booleanPreferencesKey("screen_on")
        val lockBrightness = booleanPreferencesKey("lock_brightness")
        val brightness = intPreferencesKey("brightness_percent")
        val lockRotation = booleanPreferencesKey("lock_rotation")
        val overlay = booleanPreferencesKey("overlay")
        val thermal = booleanPreferencesKey("thermal_warning")
        val active = stringPreferencesKey("active_session")
    }

    val settings: Flow<BoosterSettings> = context.boosterStore.data.map { p ->
        val d = BoosterSettings()
        BoosterSettings(
            enabled = p[Keys.enabled] ?: d.enabled,
            doNotDisturb = p[Keys.dnd] ?: d.doNotDisturb,
            keepScreenOn = p[Keys.screenOn] ?: d.keepScreenOn,
            lockBrightness = p[Keys.lockBrightness] ?: d.lockBrightness,
            brightnessPercent = p[Keys.brightness] ?: d.brightnessPercent,
            lockRotation = p[Keys.lockRotation] ?: d.lockRotation,
            overlay = p[Keys.overlay] ?: d.overlay,
            thermalWarning = p[Keys.thermal] ?: d.thermalWarning,
        )
    }

    suspend fun update(transform: (BoosterSettings) -> BoosterSettings) {
        val s = transform(settings.first())
        context.boosterStore.edit { p ->
            p[Keys.enabled] = s.enabled
            p[Keys.dnd] = s.doNotDisturb
            p[Keys.screenOn] = s.keepScreenOn
            p[Keys.lockBrightness] = s.lockBrightness
            p[Keys.brightness] = s.brightnessPercent.coerceIn(5, 100)
            p[Keys.lockRotation] = s.lockRotation
            p[Keys.overlay] = s.overlay
            p[Keys.thermal] = s.thermalWarning
        }
    }

    val activeSession: Flow<ActiveSession?> = context.boosterStore.data.map { p ->
        p[Keys.active]?.let { runCatching { json.decodeFromString<ActiveSession>(it) }.getOrNull() }
    }

    suspend fun currentSession(): ActiveSession? = activeSession.first()

    suspend fun setActiveSession(session: ActiveSession?) {
        context.boosterStore.edit { p ->
            if (session == null) p.remove(Keys.active) else p[Keys.active] = json.encodeToString(ActiveSession.serializer(), session)
        }
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
