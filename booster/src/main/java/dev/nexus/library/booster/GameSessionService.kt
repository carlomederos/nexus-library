package dev.nexus.library.booster

import kotlinx.coroutines.flow.combine
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Servicio en primer plano mientras se juega: detecta cuándo sales del juego (con “Acceso a uso”),
 * muestra el overlay y avisa si el teléfono se calienta. Al terminar, el manager restaura todo.
 */
@AndroidEntryPoint
class GameSessionService : Service() {

    @Inject lateinit var manager: GameSessionManager
    @Inject lateinit var store: BoosterStore
    @Inject lateinit var permissions: BoosterPermissions
    @Inject lateinit var statsReader: DeviceStatsReader
    @Inject lateinit var detector: ForegroundAppDetector
    @Inject lateinit var music: MusicControl

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loop: Job? = null
    private var overlay: SessionOverlay? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_END) {
            scope.launch {
                withContext(NonCancellable) { manager.end() }
                stopSelf()
            }
            return START_NOT_STICKY
        }
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "tu juego"
        ensureChannels()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, sessionNotification(title), type)
        if (loop == null) loop = scope.launch { watch() }
        return START_NOT_STICKY
    }

    private suspend fun watch() {
        val session = store.currentSession() ?: return stopSelf()
        val settings = store.settings.first()
        if (settings.overlay && permissions.canDrawOverlays()) {
            overlay = SessionOverlay(this, session.gameTitle, music).also { it.show() }
        }
        // La música se refleja en la burbuja en cuanto cambia (pausa, canción nueva, portada), sin esperar al ciclo.
        val musicJob = scope.launch {
            combine(music.playingFlow, music.track) { playing, track -> playing to track }.collect { (playing, track) ->
                overlay?.updateMusic(playing, track?.title, track?.art)
            }
        }
        var lastSeenInGame = session.startedAt
        var warned = false
        while (scope.isActive) {
            // ¿La sesión terminó desde otro lado (p. ej. al volver a Nexus)?
            if (store.currentSession()?.startedAt != session.startedAt) break

            val now = System.currentTimeMillis()
            val foreground = withContext(Dispatchers.IO) { detector.foregroundPackage(since = session.startedAt, now = now) }
            if (foreground == session.packageName) lastSeenInGame = now
            if (SessionRules.shouldEnd(foreground, session.packageName, packageName, now, lastSeenInGame)) {
                // Se cuenta hasta la última vez que se vio el juego, no el margen de espera.
                withContext(NonCancellable) { manager.end(endedAt = lastSeenInGame) }
                break
            }

            val stats = statsReader.read()
            overlay?.update(stats, now - session.startedAt)
            if (settings.thermalWarning && stats.thermal.isConcerning && !warned && permissions.canPostNotifications()) {
                warned = true
                getSystemService(NotificationManager::class.java).notify(THERMAL_ID, thermalNotification(stats))
            }
            delay(POLL_MS)
        }
        musicJob.cancel()
        stopSelf()
    }

    override fun onDestroy() {
        overlay?.hide()
        overlay = null
        scope.cancel()
        super.onDestroy()
    }

    private fun ensureChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SESSION, "Sesión de juego", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Se muestra mientras el modo juego está activo"
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_THERMAL, "Avisos de temperatura", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    private fun sessionNotification(title: String): Notification {
        val endIntent = PendingIntent.getService(
            this, 0,
            Intent(this, GameSessionService::class.java).setAction(ACTION_END),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val openApp = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 1, it, PendingIntent.FLAG_IMMUTABLE)
        }
        return NotificationCompat.Builder(this, CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_stat_game)
            .setContentTitle("Modo juego activo")
            .setContentText("Jugando $title")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openApp)
            .addAction(0, "Terminar sesión", endIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun thermalNotification(stats: DeviceStats): Notification =
        NotificationCompat.Builder(this, CHANNEL_THERMAL)
            .setSmallIcon(R.drawable.ic_stat_game)
            .setContentTitle("Tu teléfono está ${stats.thermal.label.lowercase()}")
            .setContentText(
                "Considera bajar la calidad gráfica o tomar un descanso" +
                    (stats.batteryTempC?.let { " (batería a %.1f°C)".format(it) } ?: ""),
            )
            .setAutoCancel(true)
            .build()

    companion object {
        private const val ACTION_END = "dev.nexus.library.booster.END_SESSION"
        private const val EXTRA_TITLE = "title"
        private const val CHANNEL_SESSION = "game_session"
        private const val CHANNEL_THERMAL = "thermal_warning"
        private const val NOTIFICATION_ID = 4201
        private const val THERMAL_ID = 4202
        private const val POLL_MS = 3_000L

        fun startIntent(context: Context, title: String): Intent =
            Intent(context, GameSessionService::class.java).putExtra(EXTRA_TITLE, title)
    }
}
