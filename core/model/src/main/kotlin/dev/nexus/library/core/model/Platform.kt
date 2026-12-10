package dev.nexus.library.core.model

/** Sistema/plataforma de juego. [extensions] se usa al escanear carpetas de ROMs. */
data class Platform(
    val id: String,
    val name: String,
    val shortName: String,
    val extensions: Set<String> = emptySet(),
) {
    companion object {
        val ANDROID = Platform("android", "Android", "Android")

        /** Sistemas soportados de inicio. Las extensiones ambiguas (.iso, .chd, .zip) se resuelven por carpeta. */
        val KNOWN: List<Platform> = listOf(
            ANDROID,
            Platform("nes", "Nintendo Entertainment System", "NES", setOf("nes")),
            Platform("snes", "Super Nintendo", "SNES", setOf("sfc", "smc")),
            Platform("gb", "Game Boy", "GB", setOf("gb")),
            Platform("gbc", "Game Boy Color", "GBC", setOf("gbc")),
            Platform("gba", "Game Boy Advance", "GBA", setOf("gba")),
            Platform("n64", "Nintendo 64", "N64", setOf("n64", "z64", "v64")),
            Platform("nds", "Nintendo DS", "NDS", setOf("nds")),
            Platform("3ds", "Nintendo 3DS", "3DS", setOf("3ds", "cci", "cxi")),
            Platform("gc", "GameCube", "GC", setOf("rvz", "gcz", "iso")),
            Platform("wii", "Wii", "Wii", setOf("wbfs", "rvz", "iso")),
            Platform("switch", "Nintendo Switch", "Switch", setOf("nsp", "xci")),
            Platform("genesis", "Sega Genesis / Mega Drive", "MD", setOf("md", "gen", "smd")),
            Platform("psx", "PlayStation", "PS1", setOf("cue", "chd", "pbp", "m3u")),
            Platform("ps2", "PlayStation 2", "PS2", setOf("iso", "chd")),
            Platform("psp", "PlayStation Portable", "PSP", setOf("iso", "cso", "chd")),
        )

        fun byId(id: String): Platform? = KNOWN.firstOrNull { it.id == id }
    }
}
