package dev.nexus.library.booster

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Modo juego “a mano”: desde el mosaico de ajustes rápidos o la notificación de control conectado. */
object GameMode {
    /** Extra para la pantalla principal de Nexus: activar el modo juego al abrirse. */
    const val EXTRA_START = "dev.nexus.library.extra.START_GAME_MODE"

    /** Abre Nexus y le pide activar el modo juego (lo activa la app ya visible, así puede iniciar su servicio). */
    fun openIntent(context: Context): Intent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.putExtra(EXTRA_START, true)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun tileComponent(context: Context) = ComponentName(context, GameModeTileService::class.java)

    /** Pide redibujar el mosaico (si está en los ajustes rápidos); si no, se actualiza solo al abrir el panel. */
    fun requestTileUpdate(context: Context) {
        try {
            TileService.requestListeningState(context, tileComponent(context))
        } catch (e: RuntimeException) {
            Log.d("NexusBooster", "No se pudo actualizar el mosaico", e)
        }
    }
}

/**
 * Mosaico “Modo juego” de los ajustes rápidos. Apagado: lo activa y abre Nexus para elegir un juego. Encendido
 * (modo manual o una partida): lo apaga y restaura el sistema.
 */
@AndroidEntryPoint
class GameModeTileService : TileService() {

    @Inject lateinit var manager: GameSessionManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch { render(manager.activeSession.first()) }
    }

    /**
     * Decide con lo que muestra el mosaico (lo que el usuario ve al tocarlo), sin esperar a leer nada: Android puede
     * cerrar este servicio justo después del toque, así que apagar corre aparte y abrir Nexus es inmediato.
     */
    override fun onClick() {
        super.onClick()
        when {
            qsTile?.state == Tile.STATE_ACTIVE -> {
                render(null)
                manager.endInBackground()
            }
            isLocked -> unlockAndRun { openNexus() }
            else -> openNexus()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openNexus() {
        val intent = GameMode.openIntent(this) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun render(session: ActiveSession?) {
        val tile = qsTile ?: return
        tile.state = if (session != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                session == null -> null // “Desactivado”, el texto del sistema
                session.isManualOnly -> getString(R.string.game_mode_tile_on)
                else -> session.gameTitle
            }
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
