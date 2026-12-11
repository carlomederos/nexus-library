package dev.nexus.library.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.glance.GlanceId
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.unit.ColorProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.nexus.library.MainActivity
import dev.nexus.library.R
import dev.nexus.library.booster.DeviceStatsReader
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal const val WIDGET_TAG = "NexusWidget"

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
    val Muted = ColorProvider(Color(0xFF9AA0B8))
    val Faint = ColorProvider(Color(0xFF6B7089))
    val Glow = ColorProvider(Color(0xFF2EE6A6))
    val Cyan = ColorProvider(Color(0xFF38D9FF))
    val Accent = ColorProvider(Color(0xFFB8A6FF))
    val Warn = ColorProvider(Color(0xFFFFB547))
    val Danger = ColorProvider(Color(0xFFFF5C7A))
    val OnGlow = ColorProvider(Color(0xFF07080C))

    const val GLOW = 0xFF2EE6A6.toInt()
    const val GLOW_LIGHT = 0xFF8CFFD2.toInt()
    const val CYAN = 0xFF38D9FF.toInt()
    const val BLUE = 0xFF3D7BFF.toInt()
    const val ACCENT = 0xFF7C5CFF.toInt()
    const val ACCENT_LIGHT = 0xFFB8A6FF.toInt()
    const val DANGER = 0xFFFF5C7A.toInt()
    const val DANGER_LIGHT = 0xFFFF9A6B.toInt()
    const val WARN = 0xFFFFB547.toInt()
    const val WARN_LIGHT = 0xFFFFDE7A.toInt()
    const val TRACK = 0x29FFFFFF
    const val TRACK_FAINT = 0x12FFFFFF
    const val MUTED = 0xFF9AA0B8.toInt()
    const val FAINT = 0xFF5D6280.toInt()
}

/** Los cuatro widgets, para refrescarlos o reintentar desde un toque. */
internal enum class WidgetKind {
    CONTINUE, FAVORITES, STATUS, PLAYTIME, CONSOLE;

    fun widget(): GlanceAppWidget = when (this) {
        CONTINUE -> ContinueWidget()
        FAVORITES -> FavoritesWidget()
        STATUS -> StatusWidget()
        PLAYTIME -> PlaytimeWidget()
        CONSOLE -> ConsoleWidget()
    }

    val receiver: Class<out GlanceAppWidgetReceiver>
        get() = when (this) {
            CONTINUE -> ContinueWidgetReceiver::class.java
            FAVORITES -> FavoritesWidgetReceiver::class.java
            STATUS -> StatusWidgetReceiver::class.java
            PLAYTIME -> PlaytimeWidgetReceiver::class.java
            CONSOLE -> ConsoleWidgetReceiver::class.java
        }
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

/** Volver a leer los datos de un widget (el de estado al tocarlo, o cualquiera tras un fallo). */
internal fun refreshAction(kind: WidgetKind): Action =
    actionRunCallback<RefreshWidgetCallback>(actionParametersOf(RefreshWidgetCallback.KIND to kind.name))

class RefreshWidgetCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val kind = parameters[KIND]?.let { name -> WidgetKind.entries.firstOrNull { it.name == name } } ?: return
        refreshWidget(context, kind, glanceId)
    }

    companion object {
        val KIND = ActionParameters.Key<String>("nexus.widget.kind")
    }
}

/**
 * Si Glance no logra dibujar un widget, muestra un aviso propio con “toca para reintentar” (en vez del error
 * genérico, que se quedaba ahí hasta la siguiente actualización, 30 minutos después).
 */
internal fun showWidgetError(context: Context, appWidgetId: Int, kind: WidgetKind, error: Throwable) {
    Log.e(WIDGET_TAG, "No se pudo dibujar el widget $kind", error)
    val retry = Intent(context, kind.receiver)
        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId))
    val pending = PendingIntent.getBroadcast(
        context, appWidgetId, retry, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val views = RemoteViews(context.packageName, R.layout.widget_error).apply {
        setOnClickPendingIntent(R.id.widget_error_root, pending)
    }
    runCatching { AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, views) }
}

/**
 * Lee los datos de un widget sin dejarlo colgado: si algo falla o tarda demasiado (por ejemplo, la base de datos
 * aún bloqueada justo después de reiniciar), devuelve null y el widget ofrece reintentar.
 */
internal suspend fun <T> safeLoad(what: String, block: suspend () -> T): T? = try {
    withTimeout(DATA_TIMEOUT_MS) { block() }
} catch (e: TimeoutCancellationException) {
    Log.w(WIDGET_TAG, "$what tardó demasiado", e)
    null
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w(WIDGET_TAG, "No se pudieron leer los datos de $what", e)
    null
}

/**
 * Contador de “vuelve a leer tus datos” en el estado de cada widget. Glance deja abierta la sesión de un widget
 * un rato (unos 45 s) después de dibujarlo, y si en ese rato llega otra actualización solo vuelve a componer con
 * los datos que ya tenía: tocar “actualizar” o “reintentar” no hacía nada. Al subir este contador, la sesión
 * abierta sí relee sus datos ([rememberWidgetData]); si no hay sesión, se abre una nueva que lee de cero.
 */
private val REFRESH_KEY = longPreferencesKey("nexus.widget.refresh")

/** Hace que el widget vuelva a leer sus datos y se redibuje, tenga o no su sesión abierta. */
/** Consola elegida para un widget por consola (id de [Platform]); sin elegir, la que tiene más juegos. */
internal val CONSOLE_KEY = stringPreferencesKey("nexus.widget.console")

/** Guarda la consola de un widget y lo vuelve a cargar con sus juegos. */
internal suspend fun setWidgetConsole(context: Context, glanceId: GlanceId, platformId: String) {
    updateAppWidgetState(context, glanceId) {
        it[CONSOLE_KEY] = platformId
        it[REFRESH_KEY] = (it[REFRESH_KEY] ?: 0L) + 1
    }
    ConsoleWidget().update(context, glanceId)
}

internal suspend fun refreshWidget(context: Context, kind: WidgetKind, glanceId: GlanceId) {
    updateAppWidgetState(context, glanceId) { it[REFRESH_KEY] = (it[REFRESH_KEY] ?: 0L) + 1 }
    kind.widget().update(context, glanceId)
}

/** [refreshWidget] para todos los widgets de Nexus que haya en el escritorio. */
internal suspend fun refreshAllWidgets(context: Context) {
    for (kind in WidgetKind.entries) refreshWidgets(context, kind)
}

/** Relee los datos de todos los widgets de un tipo que estén en el escritorio. */
internal suspend fun refreshWidgets(context: Context, kind: WidgetKind) {
    for (id in GlanceAppWidgetManager(context).getGlanceIds(kind.widget().javaClass)) {
        try {
            refreshWidget(context, kind, id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(WIDGET_TAG, "No se pudo actualizar el widget $kind", e)
        }
    }
}

/** Al conectar o desconectar un control: el widget de Estado muestra (o quita) su batería. */
suspend fun refreshStatusWidgets(context: Context) = refreshWidgets(context, WidgetKind.STATUS)

/**
 * Los datos que dibuja un widget: [initial] (leídos al abrir la sesión) y, cada vez que se pide [refreshWidget]
 * con la sesión todavía abierta, lo que devuelva [load].
 */
@Composable
internal fun <T : Any> rememberWidgetData(initial: T?, load: suspend () -> T?): T? {
    val refresh = currentState(REFRESH_KEY) ?: 0L
    val loadedFor = remember { refresh }
    var data by remember { mutableStateOf(initial) }
    LaunchedEffect(refresh) {
        if (refresh != loadedFor) data = withContext(Dispatchers.IO) { load() }
    }
    return data
}

private const val DATA_TIMEOUT_MS = 15_000L
private const val ART_TIMEOUT_MS = 6_000L

internal val Context.density: Float get() = resources.displayMetrics.density

internal fun Context.px(dp: Float): Int = (dp * density).roundToInt().coerceAtLeast(1)

/** Antes de Android 12 los widgets no recortan esquinas: ahí se dibujan redondeadas en la propia imagen. */
internal val legacyCorners: Boolean get() = Build.VERSION.SDK_INT < 31

/** Radio de las carátulas respecto a su ancho (solo se “hornea” en Android 11 o anterior). */
internal const val COVER_CORNER = 0.09f

/**
 * Arte de un juego recortado a [widthPx]×[heightPx] exactos. Android rechaza un widget cuyas imágenes pasen de
 * cierto tamaño, así que nunca se manda la imagen original. Si la imagen tarda (red lenta) o falla, devuelve null
 * y el widget dibuja su respaldo en vez de quedarse cargando.
 */
internal suspend fun loadArt(context: Context, url: String?, widthPx: Int, heightPx: Int, cornerFraction: Float = 0f): Bitmap? {
    if (url.isNullOrBlank() || widthPx <= 0 || heightPx <= 0) return null
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(widthPx, heightPx)
        .scale(Scale.FILL)
        .precision(Precision.INEXACT)
        .allowHardware(false)
        .build()
    return withContext(Dispatchers.IO) {
        val image = withTimeoutOrNull(ART_TIMEOUT_MS) {
            (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image
        } ?: return@withContext null
        runCatching {
            val radius = if (legacyCorners) widthPx * cornerFraction else 0f
            cropToFill(image.toBitmap(), widthPx, heightPx, radius)
        }.onFailure { Log.w(WIDGET_TAG, "No se pudo preparar una imagen", it) }.getOrNull()
    }
}

/** Escala y recorta [src] al centro para llenar w×h; con [radiusPx] le redondea las esquinas. */
internal fun cropToFill(src: Bitmap, w: Int, h: Int, radiusPx: Float = 0f): Bitmap {
    val out = createBitmap(w, h)
    val scale = max(w / src.width.toFloat(), h / src.height.toFloat())
    val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate((w - src.width * scale) / 2f, (h - src.height * scale) / 2f)
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val canvas = Canvas(out)
    if (radiusPx > 0f) {
        paint.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radiusPx, radiusPx, paint)
    } else {
        canvas.drawBitmap(src, matrix, paint)
    }
    return out
}

internal fun platformName(game: Game): String? = Platform.byId(game.platformId)?.shortName

private val SPANISH: Locale = Locale.forLanguageTag("es")

/** “12 h 30 min”, “45 min”. */
internal fun formatDuration(ms: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    return when {
        minutes < 1 -> "0 min"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

/** Número y unidad por separado, para dibujar el número grande: (“12,5”, “h”) o (“45”, “min”). */
internal fun durationParts(ms: Long): Pair<String, String> {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    if (minutes < 60) return minutes.toString() to "min"
    val hours = minutes / 60.0
    val whole = hours >= 100 || (minutes % 60) < 3 || (minutes % 60) > 57
    return (if (whole) "%.0f".format(SPANISH, hours) else "%.1f".format(SPANISH, hours)) to "h"
}

/** “12,5 h”, “45 min”. */
internal fun formatDurationShort(ms: Long): String = durationParts(ms).let { (value, unit) -> "$value $unit" }

/** “hace 5 min”, “hace 2 h”, “ayer”… en minúsculas, para ir dentro de una frase. */
internal fun formatAgo(timestamp: Long?, now: Long = System.currentTimeMillis()): String? {
    if (timestamp == null) return null
    val minutes = TimeUnit.MILLISECONDS.toMinutes(now - timestamp).coerceAtLeast(0)
    val days = minutes / (24 * 60)
    return when {
        minutes < 2 -> "hace un momento"
        minutes < 60 -> "hace $minutes min"
        minutes < 24 * 60 -> "hace ${minutes / 60} h"
        days < 2 -> "ayer"
        days < 7 -> "hace $days días"
        days < 14 -> "hace 1 semana"
        days < 35 -> "hace ${days / 7} semanas"
        else -> "hace más de un mes"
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

/** 00:00 del día de [time]. */
internal fun startOfDay(time: Long): Long = Calendar.getInstance().apply {
    timeInMillis = time
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Suma [days] días a una medianoche (respeta los cambios de horario). */
internal fun addDays(midnight: Long, days: Int): Long = Calendar.getInstance().apply {
    timeInMillis = midnight
    add(Calendar.DAY_OF_YEAR, days)
}.timeInMillis

/** Anillo de progreso con degradado (los widgets no pueden dibujar libremente, así que va como imagen). */
internal fun ringBitmap(sizePx: Int, fraction: Float, startColor: Int, endColor: Int): Bitmap {
    val bmp = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bmp)
    val stroke = sizePx * 0.095f
    val inset = stroke / 2f + 1f
    val rect = RectF(inset, inset, sizePx - inset, sizePx - inset)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
        color = WidgetColors.TRACK
    }
    canvas.drawArc(rect, 0f, 360f, false, paint)
    val f = fraction.coerceIn(0f, 1f)
    if (f > 0f) {
        val c = sizePx / 2f
        // Con shader, Paint sigue aplicando el alfa de su color: hay que volverlo opaco tras pintar el riel.
        paint.color = OPAQUE
        paint.shader = SweepGradient(c, c, intArrayOf(startColor, endColor, startColor), floatArrayOf(0f, f.coerceAtLeast(0.01f), 1f))
        canvas.rotate(-90f, c, c)
        canvas.drawArc(rect, 0f, 360f * f, false, paint)
    }
    return bmp
}

/** Barra de nivel redondeada con degradado. */
internal fun meterBitmap(widthPx: Int, heightPx: Int, fraction: Float, startColor: Int, endColor: Int): Bitmap {
    val bmp = createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1))
    val canvas = Canvas(bmp)
    val r = heightPx / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = WidgetColors.TRACK }
    canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), r, r, paint)
    val f = fraction.coerceIn(0f, 1f)
    if (f > 0f) {
        val right = max(widthPx * f, heightPx.toFloat())
        paint.color = OPAQUE
        paint.shader = LinearGradient(0f, 0f, right, 0f, startColor, endColor, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, right, heightPx.toFloat()), r, r, paint)
    }
    return bmp
}

private val DAY_LETTERS = listOf("L", "M", "X", "J", "V", "S", "D")

private const val OPAQUE = 0xFFFFFFFF.toInt()

/**
 * Columnas de los 7 días (lunes a domingo): cada día es una cápsula y se llena según lo jugado; hoy va en menta.
 * La escala mínima es 1 h, para que 10 minutos no parezcan un maratón.
 */
internal fun weekChartBitmap(widthPx: Int, heightPx: Int, dayMs: List<Long>, today: Int, density: Float, labels: Boolean = true): Bitmap {
    val bmp = createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1))
    val canvas = Canvas(bmp)
    val labelH = if (labels) 17f * density else 0f
    val top = 1f * density
    val bottom = heightPx - labelH
    val chartH = (bottom - top).coerceAtLeast(1f)
    val scaleMs = max(dayMs.maxOrNull() ?: 0L, TimeUnit.HOURS.toMillis(1)).toFloat()
    val slot = widthPx / 7f
    val barW = min(slot * 0.55f, 22f * density)
    val r = barW / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 10.5f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    for (i in 0 until 7) {
        val cx = slot * i + slot / 2f
        val left = cx - barW / 2f
        val right = cx + barW / 2f
        paint.shader = null
        paint.color = if (i > today) WidgetColors.TRACK_FAINT else WidgetColors.TRACK
        canvas.drawRoundRect(RectF(left, top, right, bottom), r, r, paint)
        val ms = dayMs.getOrElse(i) { 0L }
        if (ms > 0 && i <= today) {
            val barTop = bottom - max(chartH * (ms / scaleMs), barW)
            val (light, deep) = if (i == today) WidgetColors.GLOW_LIGHT to WidgetColors.GLOW else WidgetColors.ACCENT_LIGHT to WidgetColors.ACCENT
            paint.color = OPAQUE
            paint.shader = LinearGradient(0f, barTop, 0f, bottom, light, deep, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(RectF(left, barTop, right, bottom), r, r, paint)
        }
        if (labels) {
            text.color = when {
                i == today -> WidgetColors.GLOW
                i > today -> WidgetColors.FAINT
                else -> WidgetColors.MUTED
            }
            canvas.drawText(DAY_LETTERS[i], cx, heightPx - 3f * density, text)
        }
    }
    return bmp
}
