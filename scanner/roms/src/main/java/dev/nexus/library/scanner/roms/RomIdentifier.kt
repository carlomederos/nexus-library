package dev.nexus.library.scanner.roms

import dev.nexus.library.core.model.Platform

/** Archivo encontrado al recorrer una carpeta de ROMs. [dirs] son las subcarpetas desde la raíz elegida. */
data class RomFile(
    val dirs: List<String>,
    val fileName: String,
    val documentId: String,
)

/** ROM reconocida: a qué sistema pertenece y con qué título mostrarla. */
data class IdentifiedRom(
    val documentId: String,
    val fileName: String,
    val platformId: String,
    val title: String,
)

/**
 * Identifica sistema y título de cada archivo. Lógica pura (sin Android) para poder testearla.
 *
 * Sistema, en este orden:
 * 1. el sistema fijado para la carpeta (si el usuario lo eligió),
 * 2. la subcarpeta más cercana cuyo nombre es un alias del sistema (“snes”, “PlayStation 2”…),
 * 3. la extensión, si solo la usa un sistema (.gba, .nds, .cue…).
 * Las extensiones compartidas (.iso, .chd, .zip…) sin carpeta que las aclare se ignoran.
 *
 * Juegos de varios discos/archivos se agrupan en uno solo (prioridad: .m3u > .cue > .chd > resto).
 */
object RomIdentifier {

    private val IGNORED_EXTENSIONS = setOf("bin", "img", "sub", "sav", "srm", "state", "txt", "nfo", "dat", "jpg", "png")

    fun extensionOf(fileName: String): String = fileName.substringAfterLast('.', "").lowercase()

    fun normalizeFolder(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }

    fun platformFor(dirs: List<String>, extension: String, forcedPlatformId: String? = null): String? {
        if (extension.isEmpty() || extension in IGNORED_EXTENSIONS) return null
        if (forcedPlatformId != null) {
            return Platform.byId(forcedPlatformId)?.takeIf { extension in it.extensions }?.id
        }
        for (dir in dirs.asReversed()) {
            val alias = normalizeFolder(dir)
            Platform.EMULATED.firstOrNull { alias in it.folderAliases && extension in it.extensions }
                ?.let { return it.id }
        }
        return Platform.EMULATED.filter { extension in it.extensions }.singleOrNull()?.id
    }

    private val TAGS = Regex("""\s*[\(\[][^\)\]]*[\)\]]""")
    private val LIST_NUMBER = Regex("""^\d{4}\s+-\s+""")
    private val VERSION_SUFFIX = Regex("""\s+[vV]\d+(\.\d+)*$""")
    private val ARTICLE_SUFFIX = Regex("""^(.*), (The|A|An|El|La|Los|Las)\b(.*)$""", RegexOption.IGNORE_CASE)

    /** “Legend of Zelda, The - A Link to the Past (USA) [!].sfc” → “The Legend of Zelda - A Link to the Past”. */
    fun cleanTitle(fileName: String): String {
        var title = fileName.substringBeforeLast('.').let { if (it.isEmpty()) fileName else it }
        title = title.replace(TAGS, "").replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        // “0123 - Pokemon Emerald v1.1” → “Pokemon Emerald” (numeración de packs y versiones sueltas).
        title = title.replace(LIST_NUMBER, "").replace(VERSION_SUFFIX, "").trim()
        ARTICLE_SUFFIX.matchEntire(title)?.let { m ->
            title = "${m.groupValues[2]} ${m.groupValues[1]}${m.groupValues[3]}"
        }
        return title.ifBlank { fileName }
    }

    private fun priority(extension: String) = when (extension) {
        "m3u" -> 0
        "cue" -> 1
        "chd" -> 2
        else -> 3
    }

    fun identify(files: List<RomFile>, forcedPlatformId: String? = null): List<IdentifiedRom> =
        files.asSequence()
            .filterNot { it.fileName.startsWith(".") }
            .mapNotNull { file ->
                val ext = extensionOf(file.fileName)
                val platform = platformFor(file.dirs, ext, forcedPlatformId) ?: return@mapNotNull null
                Triple(file, platform, ext)
            }
            .groupBy { (file, platform, _) ->
                Triple(file.dirs.joinToString("/"), platform, cleanTitle(file.fileName).lowercase())
            }
            .values
            .map { group -> group.minWith(compareBy({ priority(it.third) }, { it.first.fileName })) }
            .map { (file, platform, _) ->
                IdentifiedRom(file.documentId, file.fileName, platform, cleanTitle(file.fileName))
            }
            .sortedBy { it.title.lowercase() }
            .toList()
}
