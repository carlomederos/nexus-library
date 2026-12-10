package dev.nexus.library.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.unit.ColorProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.nexus.library.MainActivity
import dev.nexus.library.booster.DeviceStatsReader
import dev.nexus.library.core.data.repository.GameRepository
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Acceso a los datos de Nexus desde los widgets (no son clases de Hilt). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetDeps {
    fun repository(): GameRepository
    fun stats(): DeviceStatsReader
}

internal fun Context.widgetDeps(): WidgetDeps = EntryPointAccessors.fromApplication(applicationContext, WidgetDeps::class.java)

/** Colores de Nexus para los widgets. */
internal object WidgetColors {
    val Text = ColorProvider(Color(0xFFF2F4FA))
    val Muted = ColorProvider(Color(0xFF8A90A6))
    val Glow = ColorProvider(Color(0xFF2EE6A6))
    val Accent = ColorProvider(Color(0xFFB8A6FF))
    val OnGlow = ColorProvider(Color(0xFF07080C))
    const val GLOW = 0xFF2EE6A6.toInt()
    const val CYAN = 0xFF38D9FF.toInt()
    const val ACCENT = 0xFF7C5CFF.toInt()
    const val DANGER = 0xFFFF5C7A.toInt()
    const val WARN = 0xFFFFB547.toInt()
    const val TRACK = 0xFF2A3042.toInt()
    const val MUTED = 0xFF8A90A6.toInt()
}

/** Tocar el widget: abre el juego directo (con Booster) a través de [WidgetLaunchActivity]. */
internal fun playGameAction(context: Context, gameId: String): Action =
    actionStartActivity(
        Intent(context, WidgetLaunchActivity::class.java)
            // Un “data” distinto por juego para que Android no mezcle los toques de cada portada.
            .setData(Uri.parse("nexus://play/" + Uri.encode(gameId)))
            .putExtra(WidgetLaunchActivity.EXTRA_GAME_ID, gameId),
    )

internal fun openNexusAction(context: Context): Action =
    actionStartActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

/** Carátula como Bitmap pequeño (los widgets tienen un límite de memoria para imágenes). */
internal suspend fun loadBitmap(context: Context, url: String?, widthPx: Int, heightPx: Int): Bitmap? {
    if (url.isNullOrBlank()) return null
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(widthPx, heightPx)
        .allowHardware(false)
        .build()
    val result = runCatching { SingletonImageLoader.get(context).execute(request) }.getOrNull()
    return (result as? SuccessResult)?.image?.toBitmap()
}

internal fun formatHours(ms: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    return when {
        minutes < 1 -> "0 min"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

internal fun formatAgo(timestamp: Long?, now: Long = System.currentTimeMillis()): String {
    if (timestamp == null) return "Sin jugar"
    val minutes = TimeUnit.MILLISECONDS.toMinutes(now - timestamp)
    return when {
        minutes < 2 -> "Hace un momento"
        minutes < 60 -> "Hace $minutes min"
        minutes < 24 * 60 -> "Hace ${minutes / 60} h"
        minutes < 48 * 60 -> "Ayer"
        else -> "Hace ${minutes / (24 * 60)} días"
    }
}

/** Lunes de esta semana a las 00:00. */
internal fun startOfWeek(now: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
    timeInMillis = now
    firstDayOfWeek = Calendar.MONDAY
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
    if (timeInMillis > now) add(Calendar.WEEK_OF_YEAR, -1)
}.timeInMillis

/** Anillo de progreso dibujado como imagen (los widgets no pueden dibujar libremente). */
internal fun ringBitmap(sizePx: Int, fraction: Float, color: Int): Bitmap {
    val bmp = createBitmap(sizePx, sizePx)
    val c = Canvas(bmp)
    val stroke = sizePx * 0.11f
    val r = RectF(stroke / 2, stroke / 2, sizePx - stroke / 2, sizePx - stroke / 2)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
    paint.color = WidgetColors.TRACK
    c.drawArc(r, 0f, 360f, false, paint)
    paint.color = color
    c.drawArc(r, -90f, 360f * fraction.coerceIn(0f, 1f), false, paint)
    return bmp
}

/** Barras de los 7 días (lunes a domingo); [today] se resalta. */
internal fun weekBarsBitmap(widthPx: Int, heightPx: Int, dayMs: List<Long>, today: Int, density: Float): Bitmap {
    val bmp = createBitmap(widthPx, heightPx)
    val c = Canvas(bmp)
    val labels = listOf("L", "M", "M", "J", "V", "S", "D")
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f * density; textAlign = Paint.Align.CENTER; color = WidgetColors.MUTED }
    val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    val labelH = 14f * density
    val maxMs = (dayMs.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val slot = widthPx / 7f
    val barW = slot * 0.5f
    val chartH = heightPx - labelH - 2 * density
    for (i in 0 until 7) {
        val cx = slot * i + slot / 2
        val fraction = dayMs.getOrElse(i) { 0L }.toFloat() / maxMs
        val h = (chartH * fraction).coerceAtLeast(3f * density)
        bar.color = when {
            i == today -> WidgetColors.GLOW
            dayMs.getOrElse(i) { 0L } > 0 -> WidgetColors.ACCENT
            else -> WidgetColors.TRACK
        }
        c.drawRoundRect(RectF(cx - barW / 2, chartH - h, cx + barW / 2, chartH), barW / 2, barW / 2, bar)
        text.color = if (i == today) WidgetColors.GLOW else WidgetColors.MUTED
        c.drawText(labels[i], cx, heightPx - 2 * density, text)
    }
    return bmp
}
