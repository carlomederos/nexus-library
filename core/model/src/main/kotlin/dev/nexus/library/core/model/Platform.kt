package dev.nexus.library.core.model

/**
 * Sistema/plataforma de juego.
 * - [extensions]: extensiones de ROM que acepta (sin punto, en minúsculas).
 * - [folderAliases]: nombres de carpeta que identifican el sistema (normalizados: minúsculas, solo letras y números).
 */
data class Platform(
    val id: String,
    val name: String,
    val shortName: String,
    val extensions: Set<String> = emptySet(),
    val folderAliases: Set<String> = emptySet(),
) {
    companion object {
        val ANDROID = Platform("android", "Android", "Android")

        private val ARCHIVES = setOf("zip", "7z")

        /** Sistemas soportados. Las extensiones compartidas (.iso, .chd, .zip…) se resuelven por el nombre de la carpeta. */
        val KNOWN: List<Platform> = listOf(
            ANDROID,
            Platform("nes", "Nintendo Entertainment System", "NES", setOf("nes", "fds", "unf") + ARCHIVES,
                setOf("nes", "famicom", "fc", "nintendo", "nintendoentertainmentsystem")),
            Platform("snes", "Super Nintendo", "SNES", setOf("sfc", "smc") + ARCHIVES,
                setOf("snes", "sfc", "superfamicom", "supernintendo", "supernes")),
            Platform("gb", "Game Boy", "GB", setOf("gb") + ARCHIVES, setOf("gb", "gameboy")),
            Platform("gbc", "Game Boy Color", "GBC", setOf("gbc") + ARCHIVES, setOf("gbc", "gameboycolor")),
            Platform("gba", "Game Boy Advance", "GBA", setOf("gba") + ARCHIVES, setOf("gba", "gameboyadvance")),
            Platform("n64", "Nintendo 64", "N64", setOf("n64", "z64", "v64") + ARCHIVES, setOf("n64", "nintendo64")),
            Platform("nds", "Nintendo DS", "NDS", setOf("nds") + ARCHIVES, setOf("nds", "ds", "nintendods")),
            Platform("3ds", "Nintendo 3DS", "3DS", setOf("3ds", "cci", "cxi", "cia", "3dsx"),
                setOf("3ds", "n3ds", "nintendo3ds")),
            Platform("gc", "GameCube", "GC", setOf("rvz", "gcz", "iso", "ciso"),
                setOf("gc", "gamecube", "ngc", "nintendogamecube")),
            Platform("wii", "Wii", "Wii", setOf("wbfs", "rvz", "iso", "ciso", "wad"), setOf("wii", "nintendowii")),
            Platform("switch", "Nintendo Switch", "Switch", setOf("nsp", "xci", "nca"),
                setOf("switch", "nsw", "nintendoswitch")),
            Platform("genesis", "Sega Genesis / Mega Drive", "MD", setOf("md", "gen", "smd") + ARCHIVES,
                setOf("genesis", "megadrive", "md", "segagenesis", "segamegadrive")),
            Platform("psx", "PlayStation", "PS1", setOf("cue", "chd", "pbp", "m3u", "ecm"),
                setOf("psx", "ps1", "playstation", "playstation1", "sonyplaystation")),
            Platform("ps2", "PlayStation 2", "PS2", setOf("iso", "chd", "cso", "gz"),
                setOf("ps2", "playstation2", "sonyplaystation2")),
            Platform("psp", "PlayStation Portable", "PSP", setOf("iso", "cso", "chd", "pbp"),
                setOf("psp", "playstationportable", "sonypsp")),
        )

        fun byId(id: String): Platform? = KNOWN.firstOrNull { it.id == id }

        /** Sistemas emulados (todos menos Android). */
        val EMULATED: List<Platform> get() = KNOWN.filter { it.id != ANDROID.id }
    }
}
