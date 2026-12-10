package dev.nexus.library.widget

import android.content.Context
import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import dev.nexus.library.booster.DeviceStats
import dev.nexus.library.booster.ThermalLevel
import java.util.Date

/** Estado del teléfono: batería, temperatura y RAM en anillos, como la barra de Nexus. Tócalo para actualizar. */
class StatusWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(DpSize(120.dp, 120.dp), DpSize(250.dp, 120.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val stats = context.widgetDeps().stats().read()
        val ringPx = (56 * context.resources.displayMetrics.density).toInt()
        val battery = stats.batteryPercent
        val rings = Rings(
            battery = ringBitmap(ringPx, (battery ?: 0) / 100f, when {
                stats.charging -> WidgetColors.GLOW
                (battery ?: 100) <= 15 -> WidgetColors.DANGER
                else -> WidgetColors.CYAN
            }),
            temp = ringBitmap(ringPx, ((stats.batteryTempC ?: 20f) - 20f) / 30f, tempColor(stats.thermal)),
            ram = ringBitmap(ringPx, (stats.ramPercent ?: 0) / 100f, if ((stats.ramPercent ?: 0) >= 85) WidgetColors.DANGER else WidgetColors.ACCENT),
        )
        val updated = DateFormat.getTimeFormat(context).format(Date())
        provideContent { Content(stats, rings, updated) }
    }

    private class Rings(val battery: Bitmap, val temp: Bitmap, val ram: Bitmap)

    @Composable
    private fun Content(stats: DeviceStats, rings: Rings, updated: String) {
        val wide = LocalSize.current.width >= 250.dp
        WidgetFrame(actionRunCallback<RefreshStatus>(), padding = 12.dp) {
            WidgetHeader("Estado")
            Spacer(GlanceModifier.defaultWeight())
            val ring = if (wide) 56.dp else 40.dp
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Gauge(rings.battery, ring, stats.batteryPercent?.let { "$it%" } ?: "—", if (stats.charging) "Cargando" else "Batería", wide)
                Spacer(GlanceModifier.defaultWeight())
                Gauge(rings.temp, ring, stats.batteryTempC?.let { "%.0f°".format(it) } ?: "—", stats.thermal.label, wide)
                if (wide) {
                    Spacer(GlanceModifier.defaultWeight())
                    Gauge(rings.ram, ring, stats.ramPercent?.let { "$it%" } ?: "—", "RAM", wide)
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Text(
                (if (stats.thermal.isConcerning) "Se está calentando · " else "") + "Actualizado $updated · toca para refrescar",
                style = TextStyle(color = WidgetColors.Muted, fontSize = 9.sp),
                maxLines = 1,
            )
        }
    }

    @Composable
    private fun Gauge(ring: Bitmap, size: Dp, value: String, label: String, showLabel: Boolean) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(GlanceModifier.size(size), contentAlignment = Alignment.Center) {
                Image(ImageProvider(ring), contentDescription = label, modifier = GlanceModifier.size(size))
                Text(
                    value,
                    style = TextStyle(color = WidgetColors.Text, fontSize = if (size > 48.dp) 13.sp else 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
            if (showLabel) {
                Spacer(GlanceModifier.height(4.dp))
                Text(label, style = TextStyle(color = WidgetColors.Muted, fontSize = 10.sp), maxLines = 1)
            }
        }
    }

    private fun tempColor(level: ThermalLevel) = when (level) {
        ThermalLevel.NORMAL -> WidgetColors.GLOW
        ThermalLevel.WARM -> WidgetColors.WARN
        ThermalLevel.HOT, ThermalLevel.CRITICAL -> WidgetColors.DANGER
    }
}

/** Tocar el widget de estado lo vuelve a leer. */
class RefreshStatus : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        StatusWidget().update(context, glanceId)
    }
}

class StatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = StatusWidget()
}
