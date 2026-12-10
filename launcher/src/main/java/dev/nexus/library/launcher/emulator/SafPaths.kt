package dev.nexus.library.launcher.emulator

/**
 * Convierte el ID de documento del proveedor de almacenamiento externo a ruta real,
 * para emuladores que solo aceptan rutas (RetroArch, DraStic).
 * “primary:ROMs/gba/x.gba” → “/storage/emulated/0/ROMs/gba/x.gba”
 * “1A2B-3C4D:ROMs/x.iso”   → “/storage/1A2B-3C4D/ROMs/x.iso”
 */
object SafPaths {
    const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    fun documentIdToPath(documentId: String, primaryRoot: String = "/storage/emulated/0"): String? {
        val volume = documentId.substringBefore(':', missingDelimiterValue = "")
        if (volume.isEmpty()) return null
        val relative = documentId.substringAfter(':')
        val root = if (volume == "primary") primaryRoot else "/storage/$volume"
        return if (relative.isEmpty()) root else "$root/$relative"
    }
}
