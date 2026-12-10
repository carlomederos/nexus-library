package dev.nexus.library.scanner.android

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** App lanzable detectada en el teléfono. */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val kind: AppKind,
    val dominantColor: Int?,
)

/**
 * Lee las apps con ícono en el launcher (gracias a `<queries>` del manifest no hace falta
 * QUERY_ALL_PACKAGES) y las clasifica en juego / emulador / otra.
 */
@Singleton
class InstalledAppsScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val pm: PackageManager get() = context.packageManager

    suspend fun scan(): List<InstalledApp> = withContext(Dispatchers.IO) {
        launchableActivities()
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                val appInfo = info.activityInfo.applicationInfo
                val kind = AppClassifier.classify(appInfo.packageName, appInfo.declaresGame())
                InstalledApp(
                    packageName = appInfo.packageName,
                    label = info.loadLabel(pm).toString(),
                    kind = kind,
                    // El color solo importa para juegos; ahorra trabajo con el resto.
                    dominantColor = if (kind == AppKind.GAME) iconColor(info) else null,
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    /** Color dominante del ícono de una app concreta (para juegos agregados a mano). */
    suspend fun dominantColorOf(packageName: String): Int? = withContext(Dispatchers.IO) {
        runCatching { paletteColor(pm.getApplicationIcon(packageName).toBitmap(48, 48)) }.getOrNull()
    }

    private fun launchableActivities(): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
    }

    @Suppress("DEPRECATION")
    private fun ApplicationInfo.declaresGame(): Boolean =
        category == ApplicationInfo.CATEGORY_GAME || (flags and ApplicationInfo.FLAG_IS_GAME) != 0

    private fun iconColor(info: ResolveInfo): Int? =
        runCatching { paletteColor(info.loadIcon(pm).toBitmap(48, 48)) }.getOrNull()

    private fun paletteColor(bitmap: android.graphics.Bitmap): Int {
        val palette = Palette.from(bitmap).maximumColorCount(12).generate()
        return palette.getVibrantColor(palette.getDominantColor(0xFF7C5CFF.toInt()))
    }
}
