package dev.nexus.library.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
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

    suspend fun setSteamGridDbApiKey(key: String?) {
        context.dataStore.edit { prefs ->
            if (key.isNullOrBlank()) prefs.remove(steamGridDbKey) else prefs[steamGridDbKey] = key.trim()
        }
    }
}
