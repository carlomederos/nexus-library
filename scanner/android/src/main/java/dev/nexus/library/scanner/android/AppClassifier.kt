package dev.nexus.library.scanner.android

/** Qué es una app lanzable, desde el punto de vista de la biblioteca. */
enum class AppKind { GAME, EMULATOR, OTHER }

/**
 * Decide si una app es un juego. Lógica pura (sin Android) para poder testearla.
 *
 * Orden: emulador conocido → juego por categoría del sistema → juego por paquete/prefijo conocido → otra app.
 * Las listas son un punto de partida; el usuario siempre puede agregar o quitar juegos a mano.
 */
object AppClassifier {

    /** Emuladores populares en Android. Se excluyen de “juegos” y se usarán en la Fase 2 para lanzar ROMs. */
    val EMULATOR_PACKAGES: Set<String> = setOf(
        "com.retroarch", "com.retroarch.aarch64", "com.retroarch.ra32",
        "org.ppsspp.ppsspp", "org.ppsspp.ppssppgold",
        "com.github.stenzek.duckstation",
        "xyz.aethersx2.android",
        "org.dolphinemu.dolphinemu", "org.dolphinemu.handheld",
        "com.dsemu.drastic", "me.magnum.melonds",
        "org.citra.citra_emu", "io.github.lime3ds.android", "org.azahar_emu.azahar",
        "org.yuzu.yuzu_emu", "dev.eden.eden_emulator", "org.citron.citron_emu", "org.sudachi.sudachi_emu",
        "com.swordfish.lemuroid",
        "org.mupen64plusae.v3.fzurita", "org.mupen64plusae.v3.fzurita.pro",
        "com.fastemulator.gba", "com.fastemulator.gbc",
        "it.dbtecno.pizzaboygbapro", "it.dbtecno.pizzaboypro",
        "com.explusalpha.Snes9xPlus", "com.explusalpha.NesEmu", "com.explusalpha.Gba",
        "com.explusalpha.MdEmu", "com.explusalpha.GbcEmu",
        "com.flycast.emulator",
        "info.cemu.cemu", "org.vita3k.emulator",
    )

    /** Prefijos de editores cuyos paquetes son (casi) siempre juegos, por si la app no declara su categoría. */
    val GAME_PACKAGE_PREFIXES: List<String> = listOf(
        "com.supercell.", "com.mihoyo.", "com.hoyoverse.", "com.activision.", "com.gameloft.",
        "com.king.", "com.rovio.", "com.kiloo.", "com.innersloth.", "com.mojang.", "com.roblox.",
        "com.netease.", "com.garena.game", "com.dts.freefire", "com.tencent.ig", "com.pubg.",
        "com.miniclip.", "com.playrix.", "com.zynga.", "com.ea.game", "com.square_enix.",
        "com.nintendo.", "com.bandainamcoent.", "com.sega.", "com.krafton.", "com.riotgames.",
        "com.ubisoft.", "com.levelinfinite.", "com.yostar", "com.nexon.", "com.ketchapp.",
        "com.halfbrick.", "com.imangi.", "com.outfit7.", "com.chess.",
    )

    fun classify(packageName: String, declaredGameCategory: Boolean): AppKind {
        val pkg = packageName.lowercase()
        return when {
            packageName in EMULATOR_PACKAGES -> AppKind.EMULATOR
            declaredGameCategory -> AppKind.GAME
            GAME_PACKAGE_PREFIXES.any { pkg.startsWith(it) } -> AppKind.GAME
            else -> AppKind.OTHER
        }
    }
}
