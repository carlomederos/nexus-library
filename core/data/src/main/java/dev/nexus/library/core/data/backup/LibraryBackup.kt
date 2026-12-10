package dev.nexus.library.core.data.backup

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.database.entity.PlaySessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Copia de seguridad de lo que el usuario decidió o acumuló: favoritos, ocultos, emulador por juego,
 * tiempo jugado, partidas y emulador predeterminado por sistema.
 * No incluye la API key (es un secreto) ni las carpetas de ROMs (sus permisos son de cada teléfono).
 */
@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val exportedAt: Long,
    val games: List<BackupGame>,
    val sessions: List<BackupSession>,
    val defaultEmulators: Map<String, String> = emptyMap(),
) {
    companion object {
        const val FORMAT = "nexus-library-backup"
        const val VERSION = 1
    }
}

@Serializable
data class BackupGame(
    val id: String,
    val title: String,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val emulatorOverrideId: String? = null,
    val totalPlayTimeMs: Long = 0,
    val lastPlayedAt: Long? = null,
    val coverUrl: String? = null,
    val heroUrl: String? = null,
    val logoUrl: String? = null,
)

@Serializable
data class BackupSession(val gameId: String, val startedAt: Long, val endedAt: Long)

data class RestoreResult(val restored: Int, val notInLibrary: Int, val sessionsAdded: Int)

class InvalidBackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

object BackupCodec {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    fun encode(file: BackupFile): String = json.encodeToString(BackupFile.serializer(), file)

    fun decode(text: String): BackupFile {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: SerializationException) {
            throw InvalidBackupException("El archivo no es una copia de Nexus", e)
        } catch (e: IllegalArgumentException) {
            throw InvalidBackupException("El archivo no es una copia de Nexus", e)
        }
        if (file.format != BackupFile.FORMAT) throw InvalidBackupException("El archivo no es una copia de Nexus")
        if (file.version > BackupFile.VERSION) throw InvalidBackupException("La copia es de una versión más nueva de Nexus")
        return file
    }

    /** Partidas de la copia que aún no están en la base (misma partida = mismo juego y mismo inicio). */
    fun newSessions(backup: List<BackupSession>, existingStarts: Map<String, Set<Long>>): List<BackupSession> =
        backup.filter { it.startedAt !in existingStarts[it.gameId].orEmpty() }
            .distinctBy { it.gameId to it.startedAt }
}

@Singleton
class LibraryBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gameDao: GameDao,
    private val prefs: UserPreferences,
) {
    suspend fun export(target: Uri, now: Long = System.currentTimeMillis()): Int = withContext(Dispatchers.IO) {
        val games = gameDao.getAll().map {
            BackupGame(
                id = it.id, title = it.title, isFavorite = it.isFavorite, isHidden = it.isHidden,
                emulatorOverrideId = it.emulatorOverrideId, totalPlayTimeMs = it.totalPlayTimeMs,
                lastPlayedAt = it.lastPlayedAt, coverUrl = it.coverUrl, heroUrl = it.heroUrl, logoUrl = it.logoUrl,
            )
        }
        val sessions = gameDao.allSessions().mapNotNull { s -> s.endedAt?.let { BackupSession(s.gameId, s.startedAt, it) } }
        val file = BackupFile(exportedAt = now, games = games, sessions = sessions, defaultEmulators = prefs.defaultEmulators.first())
        val out = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("No se pudo escribir el archivo")
        out.bufferedWriter().use { it.write(BackupCodec.encode(file)) }
        games.size
    }

    suspend fun restore(source: Uri): RestoreResult = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(source) ?: throw IOException("No se pudo leer el archivo")
        val file = BackupCodec.decode(input.bufferedReader().use { it.readText() })

        val inLibrary = gameDao.getAll().map { it.id }.toSet()
        var restored = 0
        file.games.filter { it.id in inLibrary }.forEach { g ->
            gameDao.restoreGameState(
                g.id, g.isFavorite, g.isHidden, g.emulatorOverrideId, g.totalPlayTimeMs, g.lastPlayedAt,
                g.coverUrl, g.heroUrl, g.logoUrl,
            )
            restored++
        }
        val candidates = file.sessions.filter { it.gameId in inLibrary }
        val existing = candidates.map { it.gameId }.distinct().associateWith { gameDao.sessionStarts(it).toSet() }
        val added = BackupCodec.newSessions(candidates, existing)
        added.forEach { gameDao.insertPlaySession(PlaySessionEntity(gameId = it.gameId, startedAt = it.startedAt, endedAt = it.endedAt)) }
        file.defaultEmulators.forEach { (platform, emulator) -> prefs.setDefaultEmulator(platform, emulator) }

        RestoreResult(restored = restored, notInLibrary = file.games.size - restored, sessionsAdded = added.size)
    }
}
