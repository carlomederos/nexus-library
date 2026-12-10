package dev.nexus.library.booster

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Permisos especiales que usa el booster. Cada uno se concede una vez desde la pantalla del sistema. */
enum class BoosterPermission(val title: String, val reason: String) {
    DND("Acceso a “No molestar”", "Para silenciar notificaciones mientras juegas."),
    WRITE_SETTINGS("Modificar ajustes del sistema", "Para el brillo fijo, la pantalla encendida y la rotación."),
    USAGE("Acceso a uso de apps", "Para saber cuándo sales del juego, restaurar todo y contar tu tiempo jugado."),
    OVERLAY("Mostrar sobre otras apps", "Para la burbuja de rendimiento durante el juego."),
    NOTIFICATIONS("Notificaciones", "Para la notificación de sesión y el aviso de temperatura."),
}

@Singleton
class BoosterPermissions @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun hasDndAccess(): Boolean =
        context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun canWriteSettings(): Boolean = Settings.System.canWrite(context)

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Sin optimización de batería, el sistema no cierra el servicio de sesión a mitad de partida. */
    fun isIgnoringBatteryOptimizations(): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    /** Lista del sistema donde el usuario puede quitar la optimización (no pide el permiso directo, restringido en Play). */
    fun batteryOptimizationIntent(): Intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun isGranted(permission: BoosterPermission): Boolean = when (permission) {
        BoosterPermission.DND -> hasDndAccess()
        BoosterPermission.WRITE_SETTINGS -> canWriteSettings()
        BoosterPermission.USAGE -> hasUsageAccess()
        BoosterPermission.OVERLAY -> canDrawOverlays()
        BoosterPermission.NOTIFICATIONS -> canPostNotifications()
    }

    /** Pantalla del sistema donde se concede. NOTIFICATIONS se pide con el diálogo normal (ver la UI). */
    fun settingsIntent(permission: BoosterPermission): Intent {
        val pkg = "package:${context.packageName}".toUri()
        return when (permission) {
            BoosterPermission.DND -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            BoosterPermission.WRITE_SETTINGS -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkg)
            BoosterPermission.USAGE -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            BoosterPermission.OVERLAY -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg)
            BoosterPermission.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    }
}
