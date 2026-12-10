package dev.nexus.library.scanner.roms

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** ROM lista para guardar: URI del documento (con permiso por la carpeta), sistema y título. */
data class ScannedRom(
    val documentUri: String,
    val fileName: String,
    val platformId: String,
    val title: String,
)

/**
 * Recorre una carpeta elegida con el Storage Access Framework. Consulta DocumentsContract
 * directamente (mucho más rápido que DocumentFile en carpetas grandes).
 */
@Singleton
class SafRomScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun scan(treeUri: Uri, forcedPlatformId: String?): List<ScannedRom> = withContext(Dispatchers.IO) {
        val files = mutableListOf<RomFile>()
        walk(treeUri, DocumentsContract.getTreeDocumentId(treeUri), emptyList(), files)
        RomIdentifier.identify(files, forcedPlatformId).map {
            ScannedRom(
                documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, it.documentId).toString(),
                fileName = it.fileName,
                platformId = it.platformId,
                title = it.title,
            )
        }
    }

    private suspend fun walk(treeUri: Uri, parentId: String, dirs: List<String>, out: MutableList<RomFile>) {
        if (dirs.size > MAX_DEPTH) return
        currentCoroutineContext().ensureActive()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val subdirs = mutableListOf<Pair<String, String>>()
        context.contentResolver.query(children, PROJECTION, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                if (name.startsWith(".")) continue
                if (c.getString(2) == Document.MIME_TYPE_DIR) subdirs += id to name
                else out += RomFile(dirs, name, id)
            }
        }
        for ((id, name) in subdirs) walk(treeUri, id, dirs + name, out)
    }

    private companion object {
        const val MAX_DEPTH = 5
        val PROJECTION = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
    }
}
