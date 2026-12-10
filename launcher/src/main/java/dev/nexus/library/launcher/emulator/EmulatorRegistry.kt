package dev.nexus.library.launcher.emulator

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Emulador compatible con un sistema y si está instalado (con qué paquete). */
data class EmulatorOption(
    val template: EmulatorTemplate,
    val installedPackage: String?,
    /** Núcleo de RetroArch elegido; null = el predeterminado del sistema. */
    val core: String? = null,
) {
    /** Id que se guarda: “retroarch”, “retroarch@gpsp_libretro_android.so” o “app:paquete”. */
    val id: String get() = if (core == null) template.id else "${template.id}@$core"

    /** Nombre para mostrar, con el núcleo cuando importa: “RetroArch · gpSP”. */
    val displayName: String get() = core?.let { "${template.name} · ${coreName(it)}" } ?: template.name

    val isInstalled get() = installedPackage != null

    /** Cualquier app instalada elegida por el usuario (no está en el catálogo de plantillas). */
    val isCustomApp get() = template.id.startsWith(CUSTOM_PREFIX)

    companion object {
        const val CUSTOM_PREFIX = "app:"

        private val CORE_NAMES = mapOf(
            "fceumm" to "FCEUmm", "nestopia" to "Nestopia", "mesen" to "Mesen", "snes9x" to "Snes9x",
            "snes9x2010" to "Snes9x 2010", "bsnes" to "bsnes", "gambatte" to "Gambatte", "sameboy" to "SameBoy",
            "mgba" to "mGBA", "gpsp" to "gpSP", "vba_next" to "VBA Next", "vbam" to "VBA-M",
            "mupen64plus_next_gles3" to "Mupen64Plus-Next", "mupen64plus_next" to "Mupen64Plus-Next (GLES2)",
            "parallel_n64" to "ParaLLEl N64", "melonds" to "melonDS", "melondsds" to "melonDS DS",
            "desmume" to "DeSmuME", "genesis_plus_gx" to "Genesis Plus GX", "picodrive" to "PicoDrive",
            "pcsx_rearmed" to "PCSX ReARMed", "swanstation" to "SwanStation", "mednafen_psx" to "Beetle PSX",
            "ppsspp" to "PPSSPP",
        )

        fun coreName(file: String): String {
            val key = file.removeSuffix(".so").removeSuffix("_android").removeSuffix("_libretro")
            return CORE_NAMES[key] ?: key
        }
    }
}

/** App instalada que se puede usar para abrir ROMs; [looksLikeEmulator] la pone arriba en la lista. */
data class InstalledApp(val packageName: String, val label: String, val looksLikeEmulator: Boolean)

@Singleton
class EmulatorRegistry @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val templates: List<EmulatorTemplate> by lazy {
        val text = context.assets.open("emulators.json").bufferedReader().use { it.readText() }
        json.decodeFromString<EmulatorCatalog>(text).emulators
    }

    fun byId(id: String): EmulatorTemplate? = templates.firstOrNull { it.id == id }

    /** Emuladores del sistema en orden de preferencia, con su estado de instalación (se consulta cada vez). */
    fun optionsFor(platformId: String): List<EmulatorOption> =
        templates.filter { platformId in it.platforms }.flatMap { template ->
            val pkg = installedPackage(template)
            val default = template.cores[platformId]
            // RetroArch: una opción por núcleo, así quien usa otro (o no descargó el de siempre) puede elegirlo.
            val alternatives = template.altCores[platformId].orEmpty().filter { it != default }
            if (default != null && alternatives.isNotEmpty()) {
                listOf(EmulatorOption(template, pkg, default)) + alternatives.map { EmulatorOption(template, pkg, it) }
            } else {
                listOf(EmulatorOption(template, pkg))
            }
        }

    fun installedPackage(template: EmulatorTemplate): String? = template.packages.firstOrNull(::isInstalled)

    /**
     * Emulador para un id guardado (del catálogo o “app:paquete”), solo si está instalado.
     * Así cada quien juega con el que prefiera, esté o no en el catálogo.
     */
    fun resolveInstalled(id: String, platformId: String): EmulatorOption? =
        if (id.startsWith(EmulatorOption.CUSTOM_PREFIX)) customOption(id.removePrefix(EmulatorOption.CUSTOM_PREFIX), platformId)
        else optionsFor(platformId).let { options ->
            // “retroarch” a secas (guardado antes de poder elegir núcleo) = su núcleo predeterminado.
            options.firstOrNull { it.id == id && it.isInstalled }
                ?: options.firstOrNull { it.template.id == id && it.isInstalled }
        }

    fun customOption(packageName: String, platformId: String): EmulatorOption? {
        if (!isInstalled(packageName)) return null
        val template = EmulatorTemplate(
            id = EmulatorOption.CUSTOM_PREFIX + packageName,
            name = labelOf(packageName),
            packages = listOf(packageName),
            data = "{uri}",
            platforms = listOf(platformId),
            clearTask = false,
        )
        return EmulatorOption(template, packageName)
    }

    /** Apps con icono en el cajón (sin Nexus ni las del catálogo); las que parecen emuladores, primero. */
    fun installedApps(): List<InstalledApp> {
        val pm = context.packageManager
        val catalog = templates.flatMap { it.packages }.toSet()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, 0)
            .asSequence()
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != context.packageName && it !in catalog }
            .map { pkg ->
                val label = labelOf(pkg)
                InstalledApp(pkg, label, looksLikeEmulator(pkg, label))
            }
            .sortedWith(compareByDescending<InstalledApp> { it.looksLikeEmulator }.thenBy { it.label.lowercase() })
            .toList()
    }

    /**
     * true si la app se instaló desde Play Store. Importa para RetroArch: esa versión no puede leer ROMs
     * cuando la abre otra app (pantalla negra); la de su web sí.
     */
    fun isFromPlayStore(pkg: String): Boolean = runCatching {
        val pm = context.packageManager
        val installer = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(pkg).installingPackageName
        } else {
            @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
        }
        installer == "com.android.vending"
    }.getOrDefault(false)

    private fun labelOf(pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun isInstalled(pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }

        /** Palabras que empiezan así (“retroarch”, “lemuroid”, “emulator”…). */
        private val PREFIX_HINTS = listOf(
            "emulat", "retro", "lemuroid", "drastic", "ppsspp", "dolphin", "citra", "azahar", "sudachi", "citron",
            "skyline", "strato", "mupen", "melonds", "aether", "nether", "duckstation", "epsxe", "fpse", "snes9x",
            "flycast", "redream", "vita3k", "nostalgia", "pizzaboy", "myboy", "classicboy", "winlator", "dosbox",
            "scummvm", "johnemu", "gamecube", "playstation", "gameboy",
        )

        /** Palabras exactas (cortas, para no confundir apps como “Temu” o “Business”). */
        private val EXACT_HINTS = setOf(
            "emu", "nes", "snes", "gba", "gbc", "n64", "psx", "ps2", "psp", "nds", "3ds", "mame", "yuzu", "suyu",
            "eden", "john", "gb", "md",
        )

        fun looksLikeEmulator(pkg: String, label: String): Boolean {
            val words = "$pkg $label".lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
            return words.any { w -> w in EXACT_HINTS || PREFIX_HINTS.any { w.startsWith(it) } || w.endsWith("emu") && w.length > 5 }
        }
    }
}
