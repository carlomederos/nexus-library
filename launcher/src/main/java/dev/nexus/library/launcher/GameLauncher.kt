package dev.nexus.library.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LaunchResult {
    data object Launched : LaunchResult
    data object NotInstalled : LaunchResult
    data object RomsNotSupportedYet : LaunchResult
    data class Failed(val reason: String) : LaunchResult
}

/** Abre un juego. Los nativos se abren directo; las ROMs llegarán en la Fase 2 (plantillas de emulador). */
@Singleton
class GameLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: GameRepository,
) {
    suspend fun launch(game: Game): LaunchResult {
        val result = when (game.type) {
            GameType.NATIVE -> launchNative(game)
            GameType.ROM -> LaunchResult.RomsNotSupportedYet
        }
        if (result == LaunchResult.Launched) repository.markPlayed(game.id)
        return result
    }

    private fun launchNative(game: Game): LaunchResult {
        val pkg = game.packageName ?: return LaunchResult.NotInstalled
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return LaunchResult.NotInstalled
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            context.startActivity(intent)
            LaunchResult.Launched
        } catch (e: ActivityNotFoundException) {
            LaunchResult.NotInstalled
        } catch (e: SecurityException) {
            LaunchResult.Failed(e.message ?: "Sin permiso para abrir la app")
        }
    }
}
