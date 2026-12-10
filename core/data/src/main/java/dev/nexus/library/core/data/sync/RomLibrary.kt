package dev.nexus.library.core.data.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.database.dao.RomFolderDao
import dev.nexus.library.core.database.entity.RomFolderEntity
import dev.nexus.library.core.database.entity.asEntity
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.scanner.roms.SafRomScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class RomFolder(
    val uri: String,
    /** Nombre legible, p. ej. “ROMs/snes” o “SD · Juegos”. */
    val displayName: String,
    val platformId: String?,
    val lastScanAt: Long?,
)

data class RomScanResult(val found: Int, val added: Int, val missing: Int, val failedFolders: List<String>)

/**
 * Carpetas de ROMs (elegidas con el Storage Access Framework) y su sincronización con la biblioteca.
 * Los archivos que desaparecen se marcan como no instalados (conservan favoritos e historial).
 */
@Singleton
class RomLibrary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanner: SafRomScanner,
    private val folderDao: RomFolderDao,
    private val gameDao: GameDao,
) {
    private val mutex = Mutex()

    val folders: Flow<List<RomFolder>> = folderDao.observeAll().map { list -> list.map { it.toModel() } }

    /** Cantidad de ROMs disponibles por sistema. */
    val romCounts: Flow<Map<String, Int>> =
        gameDao.observeRomCounts().map { list -> list.associate { it.platformId to it.count } }

    /** Guarda la carpeta elegida (con permiso persistente) y la escanea. */
    suspend fun addFolder(treeUri: Uri, platformId: String? = null): RomScanResult {
        context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        folderDao.upsert(RomFolderEntity(uri = treeUri.toString(), platformId = platformId, lastScanAt = null))
        return scanAll()
    }

    suspend fun removeFolder(uri: String) = mutex.withLock {
        val ids = gameDao.romIdsWithUriPrefix(documentPrefix(uri))
        setInstalled(ids, installed = false)
        folderDao.delete(uri)
        runCatching {
            context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Escanea todas las carpetas si el último escaneo tiene más de [maxAgeMs]. */
    suspend fun scanIfStale(maxAgeMs: Long, now: Long = System.currentTimeMillis()): RomScanResult? {
        val stale = folderDao.getAll().any { (it.lastScanAt ?: 0L) < now - maxAgeMs }
        return if (stale) scanAll(now) else null
    }

    suspend fun scanAll(now: Long = System.currentTimeMillis()): RomScanResult = mutex.withLock {
        var found = 0
        var added = 0
        var missing = 0
        val failed = mutableListOf<String>()
        for (folder in folderDao.getAll()) {
            try {
                val roms = scanner.scan(Uri.parse(folder.uri), folder.platformId)
                val games = roms.map {
                    Game(
                        id = romId(it.documentUri),
                        title = it.title,
                        type = GameType.ROM,
                        platformId = it.platformId,
                        romUri = it.documentUri,
                        addedAt = now,
                    )
                }
                val existing = gameDao.romIdsWithUriPrefix(documentPrefix(folder.uri)).toSet()
                val foundIds = games.map { it.id }.toSet()
                gameDao.insertIfAbsent(games.map { it.asEntity() })
                setInstalled(foundIds, installed = true)
                val gone = existing - foundIds
                setInstalled(gone, installed = false)
                folderDao.markScanned(folder.uri, now)
                found += games.size
                added += (foundIds - existing).size
                missing += gone.size
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Normalmente: se perdió el permiso (carpeta borrada o SD extraída).
                failed += displayName(folder.uri)
            }
        }
        RomScanResult(found, added, missing, failed)
    }

    /** En lotes: Android 8 limita SQLite a 999 parámetros por consulta. */
    private suspend fun setInstalled(ids: Collection<String>, installed: Boolean) {
        ids.chunked(500).forEach { gameDao.setInstalledByIds(it, installed) }
    }

    private fun RomFolderEntity.toModel() = RomFolder(uri, displayName(uri), platformId, lastScanAt)

    companion object {
        fun romId(documentUri: String): String {
            val digest = MessageDigest.getInstance("SHA-1").digest(documentUri.toByteArray())
            return Game.romId(digest.joinToString("") { "%02x".format(it) }.take(24))
        }

        /** Los documentos de un árbol SAF tienen URI “<treeUri>/document/<id>”. */
        fun documentPrefix(treeUri: String) = "$treeUri/document/"

        /** “primary:ROMs/snes” → “ROMs/snes”; otro volumen → “SD · Juegos”. */
        fun displayName(treeUri: String): String {
            val docId = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(treeUri)) }.getOrNull()
                ?: return treeUri
            val volume = docId.substringBefore(':')
            val path = docId.substringAfter(':', "").ifEmpty { "/" }
            return if (volume == "primary") path else "SD · $path"
        }
    }
}
