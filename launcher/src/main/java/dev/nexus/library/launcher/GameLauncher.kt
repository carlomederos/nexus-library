package dev.nexus.library.launcher

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.booster.GameSessionManager
import dev.nexus.library.core.data.prefs.UserPreferences
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.core.model.Platform
import dev.nexus.library.launcher.emulator.EmulatorOption
import dev.nexus.library.launcher.emulator.EmulatorRegistry
import dev.nexus.library.launcher.emulator.EmulatorTemplate
import dev.nexus.library.launcher.emulator.LaunchValues
import dev.nexus.library.launcher.emulator.SafPaths
import dev.nexus.library.launcher.emulator.TemplateResolver
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LaunchResult {
    data object Launched : LaunchResult
    data object NotInstalled : LaunchResult
    /** No hay ningún emulador instalado para el sistema. [suggestion] es el recomendado para instalar. */
    data class NoEmulator(val platformName: String, val suggestion: EmulatorTemplate?) : LaunchResult
    /** El emulador necesita una ruta real y la ROM está en un almacenamiento que no la tiene. */
    data class NeedsRealPath(val emulatorName: String) : LaunchResult
    data class Failed(val reason: String) : LaunchResult
}

/** Abre juegos: los nativos directamente y las ROMs en su emulador (según plantillas de emulators.json). */
@Singleton
class GameLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: GameRepository,
    private val registry: EmulatorRegistry,
    private val prefs: UserPreferences,
    private val sessions: GameSessionManager,
) {
    /** [emulatorId]: jugar esta vez con otro emulador (del catálogo o “app:paquete”) sin cambiar el guardado. */
    suspend fun launch(game: Game, emulatorId: String? = null): LaunchResult {
        val result = when (game.type) {
            GameType.NATIVE -> launchNative(game)
            GameType.ROM -> launchRom(game, emulatorId?.let { registry.resolveInstalled(it, game.platformId) })
        }
        if (result == LaunchResult.Launched) repository.markPlayed(game.id)
        return result
    }

    /** Emulador que se usará para un juego: el elegido para el juego, el del sistema o el primero instalado. */
    suspend fun resolveEmulator(game: Game): EmulatorOption? {
        val preferredIds = listOfNotNull(game.emulatorOverrideId, prefs.defaultEmulatorFor(game.platformId))
        return preferredIds.firstNotNullOfOrNull { id -> registry.resolveInstalled(id, game.platformId) }
            ?: registry.optionsFor(game.platformId).firstOrNull { it.isInstalled }
    }

    private suspend fun launchNative(game: Game): LaunchResult {
        val pkg = game.packageName ?: return LaunchResult.NotInstalled
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return LaunchResult.NotInstalled
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        sessions.start(game, pkg)
        return start(intent)?.also { sessions.cancel() } ?: LaunchResult.Launched
    }

    private suspend fun launchRom(game: Game, chosen: EmulatorOption? = null): LaunchResult {
        val romUri = game.romUri?.let(Uri::parse) ?: return LaunchResult.NotInstalled
        val emulator = chosen ?: resolveEmulator(game) ?: return LaunchResult.NoEmulator(
            platformName = Platform.byId(game.platformId)?.name ?: game.platformId,
            suggestion = registry.optionsFor(game.platformId).firstOrNull()?.template,
        )
        val template = emulator.template
        val pkg = emulator.installedPackage!!
        if (emulator.isCustomApp) return launchWithApp(game, pkg, romUri)
        val values = LaunchValues(
            uri = romUri.toString(),
            path = realPath(romUri),
            packageName = pkg,
            core = emulator.core ?: template.cores[game.platformId],
        )
        if (template.needsRealPath && values.path == null) return LaunchResult.NeedsRealPath(template.name)

        val intent = buildIntent(template, values, romUri)
            ?: return LaunchResult.Failed("La plantilla de ${template.name} no es válida para este sistema")
        // El modo juego se activa antes de abrir el emulador (así ya entra con “No molestar”).
        sessions.start(game, pkg)
        val failure = start(intent) ?: return LaunchResult.Launched

        // Si la actividad de la plantilla ya no existe (cambió en una versión nueva), se intenta
        // el modo genérico: “abrir este archivo con el emulador”.
        if (failure is LaunchResult.Failed && template.activity != null) {
            val generic = Intent(Intent.ACTION_VIEW)
                .setDataAndType(romUri, "*/*")
                .setPackage(pkg)
            grantRead(generic, romUri)
            generic.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (start(generic) == null) return LaunchResult.Launched
        }
        sessions.cancel()
        return failure
    }

    /**
     * App elegida por el usuario que no está en el catálogo: se le pide abrir el archivo como lo haría
     * “Abrir con…”. Si no acepta archivos, al menos se abre la app para elegir el juego desde ella.
     */
    private suspend fun launchWithApp(game: Game, pkg: String, romUri: Uri): LaunchResult {
        val type = context.contentResolver.getType(romUri)
        val attempts = listOfNotNull(
            type?.let { Intent(Intent.ACTION_VIEW).setDataAndType(romUri, it) },
            Intent(Intent.ACTION_VIEW).setDataAndType(romUri, "application/octet-stream"),
            Intent(Intent.ACTION_VIEW).setDataAndType(romUri, "*/*"),
            Intent(Intent.ACTION_VIEW, romUri),
        ).map { it.setPackage(pkg).also { i -> grantRead(i, romUri) } }
        val intent = attempts.firstOrNull { it.resolveActivity(context.packageManager) != null }
            ?: context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return LaunchResult.NotInstalled
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        sessions.start(game, pkg)
        return start(intent)?.also { sessions.cancel() } ?: LaunchResult.Launched
    }

    private fun buildIntent(template: EmulatorTemplate, values: LaunchValues, romUri: Uri): Intent? {
        val intent = Intent(template.action)
        if (template.activity != null) intent.setClassName(values.packageName, template.activity)
        else intent.setPackage(values.packageName)

        template.data?.let { raw ->
            val data = Uri.parse(TemplateResolver.resolve(raw, values) ?: return null)
            if (template.mimeType != null) intent.setDataAndType(data, template.mimeType) else intent.data = data
        }
        for ((key, raw) in template.extras) {
            intent.putExtra(key, TemplateResolver.resolve(raw, values) ?: return null)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (template.clearTask) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (template.usesSafUri) grantRead(intent, romUri)
        return intent
    }

    /** Concede al emulador permiso de lectura sobre la ROM, también cuando la URI va en un extra. */
    private fun grantRead(intent: Intent, uri: Uri) {
        intent.clipData = ClipData.newRawUri("rom", uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
    }

    private fun realPath(documentUri: Uri): String? {
        if (documentUri.authority != SafPaths.EXTERNAL_STORAGE_AUTHORITY) return null
        val docId = runCatching { DocumentsContract.getDocumentId(documentUri) }.getOrNull() ?: return null
        return SafPaths.documentIdToPath(docId)
    }

    /** Devuelve null si se abrió, o el error. */
    private fun start(intent: Intent): LaunchResult? = try {
        context.startActivity(intent)
        null
    } catch (e: ActivityNotFoundException) {
        LaunchResult.Failed("no se encontró la pantalla del emulador")
    } catch (e: SecurityException) {
        LaunchResult.Failed(e.message ?: "sin permiso para abrir la app")
    }

    /** Intent para instalar un emulador desde la tienda (o la web si no hay tienda). */
    fun storeIntent(packageName: String): Intent {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (market.resolveActivity(context.packageManager) != null) market
        else Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
