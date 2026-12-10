package dev.nexus.library.launcher.emulator

import kotlinx.serialization.Serializable

@Serializable
data class EmulatorCatalog(
    val version: Int,
    val emulators: List<EmulatorTemplate>,
)

/** Cómo abrir una ROM en un emulador concreto. Ver `assets/emulators.json`. */
@Serializable
data class EmulatorTemplate(
    val id: String,
    val name: String,
    /** Variantes del mismo emulador (Gold/gratis, 64/32 bits…). Se usa la primera instalada. */
    val packages: List<String>,
    /** Paquete a abrir en Google Play; null si se instala desde la web del emulador. */
    val storePackage: String? = null,
    /** Página de descarga oficial cuando no conviene (o no se puede) instalar desde Play Store. */
    val website: String? = null,
    val activity: String? = null,
    val action: String = "android.intent.action.VIEW",
    val data: String? = null,
    val mimeType: String? = null,
    val extras: Map<String, String> = emptyMap(),
    /** Solo RetroArch: núcleo por sistema para el marcador {core}. */
    val cores: Map<String, String> = emptyMap(),
    /** Solo RetroArch: otros núcleos que el usuario puede preferir por sistema (cada uno es una opción aparte). */
    val altCores: Map<String, List<String>> = emptyMap(),
    val platforms: List<String>,
    val clearTask: Boolean = true,
) {
    val needsRealPath: Boolean
        get() = data?.contains("{path}") == true || extras.values.any { it.contains("{path}") }

    val usesSafUri: Boolean
        get() = data?.contains("{uri}") == true || extras.values.any { it.contains("{uri}") }
}

/** Valores para rellenar los marcadores de una plantilla. */
data class LaunchValues(
    val uri: String,
    val path: String?,
    val packageName: String,
    val core: String?,
)

object TemplateResolver {
    /** Rellena los marcadores. Devuelve null si falta algo que la plantilla necesita (p. ej. la ruta real). */
    fun resolve(value: String, v: LaunchValues): String? {
        if ("{path}" in value && v.path == null) return null
        if ("{core}" in value && v.core == null) return null
        return value
            .replace("{uri}", v.uri)
            .replace("{path}", v.path.orEmpty())
            .replace("{package}", v.packageName)
            .replace("{core}", v.core.orEmpty())
    }
}
