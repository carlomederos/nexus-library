package dev.nexus.library.launcher.emulator

import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Emulador compatible con un sistema y si está instalado (con qué paquete). */
data class EmulatorOption(
    val template: EmulatorTemplate,
    val installedPackage: String?,
) {
    val isInstalled get() = installedPackage != null
}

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
        templates.filter { platformId in it.platforms }.map { EmulatorOption(it, installedPackage(it)) }

    fun installedPackage(template: EmulatorTemplate): String? = template.packages.firstOrNull(::isInstalled)

    private fun isInstalled(pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
