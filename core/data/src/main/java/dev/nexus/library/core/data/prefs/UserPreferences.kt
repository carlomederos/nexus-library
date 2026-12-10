package dev.nexus.library.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.model.AppBackground
import dev.nexus.library.core.model.BackgroundMode
import dev.nexus.library.core.model.CoverSize
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

/** Ajustes del usuario. La API key se guarda solo en el almacenamiento privado de la app. */
@Singleton
class UserPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val steamGridDbKey = stringPreferencesKey("steamgriddb_api_key")

    val steamGridDbApiKey: Flow<String?> =
        context.dataStore.data.map { it[steamGridDbKey]?.takeIf(String::isNotBlank) }

    suspend fun currentSteamGridDbApiKey(): String? = steamGridDbApiKey.first()

    private val coverSizeKey = stringPreferencesKey("cover_size")

    val coverSize: Flow<CoverSize> = context.dataStore.data.map { CoverSize.fromName(it[coverSizeKey]) }

    /** Agranda o achica las carátulas un paso y devuelve el tamaño nuevo. */
    suspend fun stepCoverSize(bigger: Boolean): CoverSize {
        var result = CoverSize.MEDIUM
        context.dataStore.edit { prefs ->
            val current = CoverSize.fromName(prefs[coverSizeKey])
            result = if (bigger) current.bigger() else current.smaller()
            prefs[coverSizeKey] = result.name
        }
        return result
    }

    private val backgroundModeKey = stringPreferencesKey("background_mode")
    private val backgroundUriKey = stringPreferencesKey("background_uri")

    val background: Flow<AppBackground> = context.dataStore.data.map {
        AppBackground(BackgroundMode.fromName(it[backgroundModeKey]), it[backgroundUriKey])
    }

    suspend fun setBackground(mode: BackgroundMode, uri: String?) {
        context.dataStore.edit {
            it[backgroundModeKey] = mode.name
            if (uri == null) it.remove(backgroundUriKey) else it[backgroundUriKey] = uri
        }
    }

    suspend fun setCoverSize(size: CoverSize) {
        context.dataStore.edit { it[coverSizeKey] = size.name }
    }

    /** Emulador predeterminado por sistema (id de plantilla), elegido por el usuario. */
    val defaultEmulators: Flow<Map<String, String>> = context.dataStore.data.map { prefs ->
        prefs.asMap().mapNotNull { (key, value) ->
            if (key.name.startsWith(EMULATOR_PREFIX)) key.name.removePrefix(EMULATOR_PREFIX) to value.toString() else null
        }.toMap()
    }

    suspend fun defaultEmulatorFor(platformId: String): String? =
        context.dataStore.data.first()[stringPreferencesKey(EMULATOR_PREFIX + platformId)]

    suspend fun setDefaultEmulator(platformId: String, emulatorId: String?) {
        val key = stringPreferencesKey(EMULATOR_PREFIX + platformId)
        context.dataStore.edit { if (emulatorId == null) it.remove(key) else it[key] = emulatorId }
    }

    suspend fun setSteamGridDbApiKey(key: String?) {
        context.dataStore.edit { prefs ->
            if (key.isNullOrBlank()) prefs.remove(steamGridDbKey) else prefs[steamGridDbKey] = key.trim()
        }
    }

    private companion object {
        const val EMULATOR_PREFIX = "emulator_default_"
    }
}
