package dev.nexus.library.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.nexus.library.core.model.Game
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Tiempo de juego: horas de esta semana, barras por día y el juego más jugado. */
class PlaytimeWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(DpSize(120.dp, 120.dp), DpSize(250.dp, 120.dp)))

    private class Data(
        val totalMs: Long,
        val sessions: Int,
        val dayMs: List<Long>,
        val today: Int,
        val top: Game?,
        val topMs: Long,
        val topCover: Bitmap?,
        val bars: Bitmap,
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.widgetDeps().repository()
        val now = System.currentTimeMillis()
        val weekStart = startOfWeek(now)
        val sessions = repo.observeSessionsSince(weekStart).first()
        val day = TimeUnit.DAYS.toMillis(1)
        val dayMs = LongArray(7)
        sessions.forEach { s ->
            val index = ((s.startedAt - weekStart) / day).toInt().coerceIn(0, 6)
            dayMs[index] += s.durationMs
        }
        val byGame = sessions.groupBy { it.gameId }.mapValues { (_, list) -> list.sumOf { it.durationMs } }
        val topEntry = byGame.maxByOrNull { it.value }
        val top = topEntry?.let { repo.observeGame(it.key).first() }
        val density = context.resources.displayMetrics.density
        val data = Data(
            totalMs = sessions.sumOf { it.durationMs },
            sessions = sessions.size,
            dayMs = dayMs.toList(),
            today = ((now - weekStart) / day).toInt().coerceIn(0, 6),
            top = top,
            topMs = topEntry?.value ?: 0L,
            topCover = loadBitmap(context, top?.coverUrl, (48 * density).toInt(), (72 * density).toInt()),
            bars = weekBarsBitmap((150 * density).toInt(), (64 * density).toInt(), dayMs.toList(), ((now - weekStart) / day).toInt().coerceIn(0, 6), density),
        )
        provideContent { Content(data) }
    }

    @Composable
    private fun Content(d: Data) {
        val context = LocalContext.current
        val wide = LocalSize.current.width >= 250.dp
        WidgetFrame(openNexusAction(context), padding = 12.dp) {
            WidgetHeader("Esta semana")
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(GlanceModifier.defaultWeight()) {
                    Text(formatHours(d.totalMs), style = TextStyle(color = WidgetColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text(
                        if (d.sessions == 0) "Sin partidas aún" else "${d.sessions} partida${if (d.sessions == 1) "" else "s"}",
                        style = TextStyle(color = WidgetColors.Muted, fontSize = 11.sp),
                        maxLines = 1,
                    )
                    if (d.top != null) {
                        Spacer(GlanceModifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WidgetCover(d.topCover, d.top.title, 22.dp, playGameAction(context, d.top.id))
                            Spacer(GlanceModifier.width(8.dp))
                            Column {
                                Text(d.top.title, style = TextStyle(color = WidgetColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                                Text("Más jugado · ${formatHours(d.topMs)}", style = TextStyle(color = WidgetColors.Accent, fontSize = 10.sp), maxLines = 1)
                            }
                        }
                    }
                }
                if (wide) {
                    Spacer(GlanceModifier.width(10.dp))
                    Image(ImageProvider(d.bars), contentDescription = "Tiempo por día", contentScale = ContentScale.Fit, modifier = GlanceModifier.width(110.dp).height(64.dp))
                }
            }
        }
    }
}

class PlaytimeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = PlaytimeWidget()
}
