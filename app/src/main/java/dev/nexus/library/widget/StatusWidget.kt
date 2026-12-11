package dev.nexus.library.widget

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.nexus.library.R
import dev.nexus.library.booster.DeviceStats
import dev.nexus.library.booster.ThermalLevel
import dev.nexus.library.input.ControllerInfo
import dev.nexus.library.input.Controllers
import java.util.Date
import kotlin.math.roundToInt

/**
 * Estado del teléfono antes de jugar: un veredicto (“Listo para jugar”, “Se está calentando”…) y batería,
 * temperatura, RAM y espacio libre; con un control conectado, su batería ocupa el lugar del espacio libre.
 * Pequeño, en barras; ancho, en anillos; alto, en tarjetas. Tócalo para actualizarlo.
 */
class StatusWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error) {

    override val sizeMode: SizeMode = SizeMode.Exact

    private class Data(
        val stats: DeviceStats,
        val storageFree: Long?,
        val storageTotal: Long?,
        val ramUsed: Long?,
        val ramTotal: Long?,
        val controller: ControllerInfo?,
        val updated: String,
    )

    /** Un dato: [label] corto (barras y anillos) y [title]/[detail] para las tarjetas del tamaño grande. */
    private class Metric(
        val icon: Int,
        val label: String,
        val title: String,
        val detail: String?,
        val value: String,
        val fraction: Float,
        val start: Int,
        val end: Int,
        val tint: ColorProvider,
    )

    private class Verdict(val title: String, val color: ColorProvider)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = safeLoad("Estado") { load(context) }
        provideContent {
            val data = rememberWidgetData(initial) { safeLoad("Estado") { load(context) } }
            if (data == null) RetryState(WidgetKind.STATUS) else Content(data)
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) =
        showWidgetError(context, appWidgetId, WidgetKind.STATUS, throwable)

    private fun load(context: Context): Data {
        val stats = context.widgetDeps().stats().read()
        val storage = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val memory = runCatching {
            ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(it) }
        }.getOrNull()?.takeIf { it.totalMem > 0 }
        return Data(
            stats = stats,
            storageFree = storage?.availableBytes,
            storageTotal = storage?.totalBytes,
            ramUsed = memory?.let { it.totalMem - it.availMem },
            ramTotal = memory?.totalMem,
            controller = runCatching { Controllers.connected().firstOrNull() }.getOrNull(),
            updated = DateFormat.getTimeFormat(context).format(Date()),
        )
    }

    @Composable
    private fun Content(data: Data) {
        val size = LocalSize.current
        val verdict = verdict(data.stats, data.controller)
        val metrics = metrics(data)
        WidgetRoot(refreshAction(WidgetKind.STATUS)) {
            when {
                size.width < 240.dp -> Compact(data, verdict, metrics, size)
                size.height >= 250.dp -> Tiles(data, verdict, metrics, size)
                else -> Rings(data, verdict, metrics, size)
            }
        }
    }

    /** 2×2: veredicto grande y una barra por dato. */
    @Composable
    private fun Compact(data: Data, verdict: Verdict, metrics: List<Metric>, size: DpSize) {
        val barWidth = size.width - PAD * 2
        val rows = if (size.height >= 240.dp) metrics.size else minOf(3, metrics.size)
        Column(GlanceModifier.fillMaxSize().padding(PAD)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                WidgetLabel("Estado")
                Spacer(GlanceModifier.defaultWeight())
                RefreshIcon()
            }
            Spacer(GlanceModifier.height(6.dp))
            VerdictLine(verdict, 15.sp)
            Spacer(GlanceModifier.defaultWeight())
            Column(GlanceModifier.fillMaxWidth()) {
                metrics.take(rows).forEachIndexed { i, metric ->
                    if (i > 0) Spacer(GlanceModifier.height(8.dp))
                    MeterRow(metric, barWidth)
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Text(
                "Actualizado ${data.updated}",
                style = TextStyle(color = WidgetColors.Faint, fontSize = 9.sp),
                maxLines = 1,
            )
        }
    }

    /** 4×2 o más: veredicto arriba y un anillo por dato. */
    @Composable
    private fun Rings(data: Data, verdict: Verdict, metrics: List<Metric>, size: DpSize) {
        val shown = if (size.width >= 320.dp) metrics else metrics.take(3)
        val slot = (size.width - PAD * 2) / shown.size
        val byHeight = size.height - PAD * 2 - 18.dp - 14.dp - 26.dp - 16.dp
        val ring = minOf(slot - 14.dp, byHeight, 96.dp).coerceAtLeast(40.dp)
        Column(GlanceModifier.fillMaxSize().padding(PAD)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                WidgetLabel(if (size.width >= 340.dp) "Estado del teléfono" else "Estado")
                Spacer(GlanceModifier.defaultWeight())
                Chip(verdict.title, dot = verdict.color)
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                shown.forEach { metric -> Gauge(metric, ring, GlanceModifier.defaultWeight()) }
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Actualizado ${data.updated} · toca para actualizar",
                    style = TextStyle(color = WidgetColors.Faint, fontSize = 9.sp),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.defaultWeight())
                RefreshIcon()
            }
        }
    }

    /** 4×3 o más: una tarjeta por dato (anillo con su icono, cifra grande y detalle), en cuadrícula de 2×2. */
    @Composable
    private fun Tiles(data: Data, verdict: Verdict, metrics: List<Metric>, size: DpSize) {
        val inner = size.width - PAD * 2
        val cellWidth = (inner - GAP) / 2
        val gridHeight = size.height - PAD * 2 - 18.dp - 12.dp - 10.dp - 12.dp
        val cellHeight = ((gridHeight - GAP) / 2).coerceAtMost(110.dp)
        val ring = minOf(cellHeight - 24.dp, cellWidth * 0.34f, 68.dp).coerceAtLeast(36.dp)
        val cells = metrics.take(4)
        Column(GlanceModifier.fillMaxSize().padding(PAD)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                WidgetLabel(if (size.width >= 340.dp) "Estado del teléfono" else "Estado")
                Spacer(GlanceModifier.defaultWeight())
                Chip(verdict.title, dot = verdict.color)
            }
            Spacer(GlanceModifier.defaultWeight())
            Column(GlanceModifier.fillMaxWidth()) {
                cells.chunked(2).forEachIndexed { r, pair ->
                    if (r > 0) Spacer(GlanceModifier.height(GAP))
                    Row(GlanceModifier.fillMaxWidth()) {
                        pair.forEachIndexed { c, metric ->
                            if (c > 0) Spacer(GlanceModifier.width(GAP))
                            Tile(metric, cellWidth, cellHeight, ring)
                        }
                    }
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Actualizado ${data.updated} · toca para actualizar",
                    style = TextStyle(color = WidgetColors.Faint, fontSize = 9.sp),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.defaultWeight())
                RefreshIcon()
            }
        }
    }

    @Composable
    private fun Tile(metric: Metric, width: Dp, height: Dp, ring: Dp) {
        val context = LocalContext.current
        val px = context.px(ring.value)
        val bitmap = remember(metric.fraction, metric.start, px) { ringBitmap(px, metric.fraction, metric.start, metric.end) }
        Row(
            GlanceModifier.size(width, height)
                .background(ImageProvider(R.drawable.widget_tile))
                .cornerRadius(R.dimen.widget_inner_radius)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(GlanceModifier.size(ring), contentAlignment = Alignment.Center) {
                Image(ImageProvider(bitmap), contentDescription = null, modifier = GlanceModifier.size(ring))
                Image(
                    ImageProvider(metric.icon),
                    contentDescription = null,
                    modifier = GlanceModifier.size(ring * 0.34f),
                    colorFilter = ColorFilter.tint(metric.tint),
                )
            }
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(
                    metric.value,
                    style = TextStyle(color = WidgetColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = Condensed),
                    maxLines = 1,
                )
                Text(metric.title, style = TextStyle(color = WidgetColors.Muted, fontSize = 11.sp), maxLines = 1)
                metric.detail?.let {
                    Text(it, style = TextStyle(color = WidgetColors.Faint, fontSize = 10.sp), maxLines = 1)
                }
            }
        }
    }

    @Composable
    private fun Gauge(metric: Metric, ring: Dp, modifier: GlanceModifier) {
        val context = LocalContext.current
        val px = context.px(ring.value)
        val bitmap = remember(metric.fraction, metric.start, px) { ringBitmap(px, metric.fraction, metric.start, metric.end) }
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(GlanceModifier.size(ring), contentAlignment = Alignment.Center) {
                Image(ImageProvider(bitmap), contentDescription = "${metric.label}: ${metric.value}", modifier = GlanceModifier.size(ring))
                Text(
                    metric.value,
                    style = TextStyle(
                        color = WidgetColors.Text,
                        fontSize = (ring.value * 0.22f).coerceIn(11f, 19f).sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = Condensed,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(metric.icon), contentDescription = null, modifier = GlanceModifier.size(11.dp), colorFilter = ColorFilter.tint(metric.tint))
                Spacer(GlanceModifier.width(4.dp))
                Text(metric.label, style = TextStyle(color = WidgetColors.Muted, fontSize = 10.sp), maxLines = 1)
            }
        }
    }

    @Composable
    private fun MeterRow(metric: Metric, width: Dp) {
        val context = LocalContext.current
        val widthPx = context.px(width.value)
        val bar = remember(metric.fraction, metric.start, widthPx) { meterBitmap(widthPx, context.px(5f), metric.fraction, metric.start, metric.end) }
        Column(GlanceModifier.width(width)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(metric.icon), contentDescription = null, modifier = GlanceModifier.size(12.dp), colorFilter = ColorFilter.tint(metric.tint))
                Spacer(GlanceModifier.width(5.dp))
                Text(metric.label, style = TextStyle(color = WidgetColors.Muted, fontSize = 11.sp), maxLines = 1)
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    metric.value,
                    style = TextStyle(color = WidgetColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = Condensed),
                    maxLines = 1,
                )
            }
            Spacer(GlanceModifier.height(4.dp))
            Image(ImageProvider(bar), contentDescription = null, modifier = GlanceModifier.width(width).height(5.dp), contentScale = ContentScale.FillBounds)
        }
    }

    @Composable
    private fun VerdictLine(verdict: Verdict, size: TextUnit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(R.drawable.widget_dot), contentDescription = null, modifier = GlanceModifier.size(8.dp), colorFilter = ColorFilter.tint(verdict.color))
            Spacer(GlanceModifier.width(7.dp))
            Text(verdict.title, style = TextStyle(color = WidgetColors.Text, fontSize = size, fontWeight = FontWeight.Bold), maxLines = 1)
        }
    }

    @Composable
    private fun RefreshIcon() {
        Image(
            ImageProvider(R.drawable.ic_widget_refresh),
            contentDescription = "Actualizar",
            modifier = GlanceModifier.size(13.dp),
            colorFilter = ColorFilter.tint(WidgetColors.Faint),
        )
    }

    private fun verdict(s: DeviceStats, controller: ControllerInfo?): Verdict {
        val battery = s.batteryPercent
        val ram = s.ramPercent ?: 0
        val pad = controller?.batteryPercent?.takeUnless { controller.charging }
        return when {
            s.thermal >= ThermalLevel.HOT -> Verdict("Se está calentando", WidgetColors.Danger)
            battery != null && battery <= 15 && !s.charging -> Verdict("Batería baja", WidgetColors.Danger)
            pad != null && pad <= 10 -> Verdict("Carga el control", WidgetColors.Danger)
            s.thermal == ThermalLevel.WARM -> Verdict("Un poco tibio", WidgetColors.Warn)
            ram >= 90 -> Verdict("RAM casi llena", WidgetColors.Warn)
            pad != null && pad <= 20 -> Verdict("Carga el control", WidgetColors.Warn)
            battery != null && battery <= 30 && !s.charging -> Verdict("Batería a medias", WidgetColors.Warn)
            else -> Verdict("Listo para jugar", WidgetColors.Glow)
        }
    }

    private fun metrics(data: Data): List<Metric> {
        val s = data.stats
        val battery = s.batteryPercent
        val low = battery != null && battery <= 15 && !s.charging
        val temp = s.batteryTempC
        val ram = s.ramPercent
        return buildList {
            add(
                Metric(
                    icon = if (s.charging) R.drawable.ic_widget_bolt else R.drawable.ic_widget_battery,
                    label = if (s.charging) "Cargando" else "Batería",
                    title = "Batería",
                    detail = when {
                        s.charging -> "Cargando"
                        low -> "Conecta el cargador"
                        else -> null
                    },
                    value = battery?.let { "$it%" } ?: "—",
                    fraction = (battery ?: 0) / 100f,
                    start = if (s.charging) WidgetColors.GLOW else if (low) WidgetColors.DANGER else WidgetColors.CYAN,
                    end = if (s.charging) WidgetColors.CYAN else if (low) WidgetColors.DANGER_LIGHT else WidgetColors.BLUE,
                    tint = if (low) WidgetColors.Danger else if (s.charging) WidgetColors.Glow else WidgetColors.Cyan,
                ),
            )
            // El control va junto a la batería del teléfono: las dos cargas, lado a lado.
            data.controller?.let { add(controllerMetric(it)) }
            val (tStart, tEnd, tTint) = when (s.thermal) {
                ThermalLevel.NORMAL -> Triple(WidgetColors.GLOW, WidgetColors.GLOW_LIGHT, WidgetColors.Glow)
                ThermalLevel.WARM -> Triple(WidgetColors.WARN, WidgetColors.WARN_LIGHT, WidgetColors.Warn)
                ThermalLevel.HOT, ThermalLevel.CRITICAL -> Triple(WidgetColors.DANGER, WidgetColors.DANGER_LIGHT, WidgetColors.Danger)
            }
            add(
                Metric(
                    icon = R.drawable.ic_widget_thermo,
                    label = if (s.thermal == ThermalLevel.NORMAL) "Temp." else s.thermal.label,
                    title = "Temperatura",
                    detail = s.thermal.label,
                    value = temp?.let { "${it.roundToInt()}°" } ?: "—",
                    fraction = ((temp ?: 20f) - 20f) / 30f,
                    start = tStart,
                    end = tEnd,
                    tint = tTint,
                ),
            )
            val ramHigh = (ram ?: 0) >= 85
            add(
                Metric(
                    icon = R.drawable.ic_widget_memory,
                    label = "RAM",
                    title = "RAM en uso",
                    detail = if (data.ramUsed != null && data.ramTotal != null) {
                        "${formatGb(data.ramUsed, unit = false)} de ${formatGb(data.ramTotal)}"
                    } else {
                        null
                    },
                    value = ram?.let { "$it%" } ?: "—",
                    fraction = (ram ?: 0) / 100f,
                    start = if (ramHigh) WidgetColors.WARN else WidgetColors.ACCENT,
                    end = if (ramHigh) WidgetColors.DANGER_LIGHT else WidgetColors.ACCENT_LIGHT,
                    tint = if (ramHigh) WidgetColors.Warn else WidgetColors.Accent,
                ),
            )
            val free = data.storageFree
            val total = data.storageTotal
            // Con control, su batería importa más que el espacio libre (que casi no cambia).
            if (free != null && total != null && total > 0 && data.controller == null) {
                val used = 1f - free.toFloat() / total
                add(
                    Metric(
                        icon = R.drawable.ic_widget_storage,
                        label = "Libre",
                        title = "Espacio libre",
                        detail = "de ${formatBytes(total)}",
                        value = formatBytes(free),
                        fraction = used,
                        start = if (used >= 0.9f) WidgetColors.WARN else WidgetColors.ACCENT_LIGHT,
                        end = if (used >= 0.9f) WidgetColors.DANGER_LIGHT else WidgetColors.CYAN,
                        tint = if (used >= 0.9f) WidgetColors.Warn else WidgetColors.Muted,
                    ),
                )
            }
        }
    }

    /** Batería del control; si no la informa, solo que está conectado (anillo lleno con ✓). */
    private fun controllerMetric(c: ControllerInfo): Metric {
        val percent = c.batteryPercent
        val low = percent != null && percent <= 20 && !c.charging
        val (start, end, tint) = when {
            low -> Triple(WidgetColors.WARN, WidgetColors.DANGER_LIGHT, WidgetColors.Warn)
            percent == null -> Triple(WidgetColors.ACCENT, WidgetColors.ACCENT_LIGHT, WidgetColors.Accent)
            else -> Triple(WidgetColors.GLOW, WidgetColors.CYAN, WidgetColors.Glow)
        }
        return Metric(
            icon = R.drawable.ic_widget_gamepad,
            label = "Control",
            title = "Control",
            detail = if (c.charging) "Cargando" else c.name,
            value = percent?.let { "$it%" } ?: "✓",
            fraction = (percent ?: 100) / 100f,
            start = start,
            end = end,
            tint = tint,
        )
    }

    /** “3,4 GB” (con un decimal, para la RAM). */
    private fun formatGb(bytes: Long, unit: Boolean = true): String =
        "%.1f".format(java.util.Locale.forLanguageTag("es"), bytes / 1_073_741_824.0) + if (unit) " GB" else ""

    /** “45 GB”, “820 MB”. */
    private fun formatBytes(bytes: Long): String {
        val gb = bytes / 1_000_000_000.0
        return if (gb >= 1) "${gb.roundToInt()} GB" else "${(bytes / 1_000_000.0).roundToInt()} MB"
    }

    private companion object {
        val PAD = 14.dp
        val GAP = 8.dp
    }
}

class StatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = StatusWidget()
}
