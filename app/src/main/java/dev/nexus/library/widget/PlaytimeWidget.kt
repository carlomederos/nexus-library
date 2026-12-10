package dev.nexus.library.widget

import android.content.Context
import android.graphics.Bitmap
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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.TextAlign
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.nexus.library.R
import dev.nexus.library.core.model.Game
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Tiempo de juego: horas de esta semana comparadas con la pasada, tu racha de días seguidos, las columnas de
 * cada día y, en grande, tus juegos más jugados. Tocarlo abre Nexus.
 */
class PlaytimeWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error) {

    override val sizeMode: SizeMode = SizeMode.Exact

    private class Top(val game: Game, val ms: Long, val cover: Bitmap?)

    private class Data(
        val weekMs: Long,
        val sessions: Int,
        val dayMs: List<Long>,
        val today: Int,
        /** Lo jugado la semana pasada hasta el mismo día y hora, para comparar parejo. */
        val lastWeekSoFarMs: Long,
        val streak: Int,
        val playedToday: Boolean,
        val top: List<Top>,
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = safeLoad("Tiempo de juego") { load(context) }
        provideContent {
            val data = rememberWidgetData(initial) { safeLoad("Tiempo de juego") { load(context) } }
            if (data == null) RetryState(WidgetKind.PLAYTIME) else Content(data)
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) =
        showWidgetError(context, appWidgetId, WidgetKind.PLAYTIME, throwable)

    private suspend fun load(context: Context): Data = coroutineScope {
        val repo = context.widgetDeps().repository()
        val now = System.currentTimeMillis()
        val weekStart = startOfWeek(now)
        val lastWeekStart = addDays(weekStart, -7)
        val todayStart = startOfDay(now)
        val since = minOf(lastWeekStart, addDays(todayStart, -STREAK_DAYS))
        val all = repo.observeSessionsSince(since).first()
        val week = all.filter { it.startedAt >= weekStart }

        val dayStarts = (0..7).map { addDays(weekStart, it) }
        val dayMs = LongArray(7)
        week.forEach { s ->
            val index = (0 until 7).firstOrNull { s.startedAt < dayStarts[it + 1] } ?: 6
            dayMs[index] += s.durationMs
        }
        val today = (0 until 7).firstOrNull { now < dayStarts[it + 1] } ?: 6

        val lastWeekCut = lastWeekStart + (now - weekStart)
        val lastWeekSoFar = all.filter { it.startedAt in lastWeekStart until lastWeekCut }.sumOf { it.durationMs }

        // Racha: días seguidos con al menos una partida, contando hasta hoy (o hasta ayer si hoy aún no juegas).
        val playedDays = all.map { startOfDay(it.startedAt) }.toSet()
        val playedToday = todayStart in playedDays
        var day = if (playedToday) todayStart else addDays(todayStart, -1)
        var streak = 0
        while (day in playedDays) {
            streak++
            day = addDays(day, -1)
        }

        val byGame = week.groupBy { it.gameId }.mapValues { (_, list) -> list.sumOf { it.durationMs } }
            .entries.sortedByDescending { it.value }.take(TOP)
        val coverWidth = context.px(28f)
        val top = byGame.map { (gameId, ms) ->
            async {
                repo.observeGame(gameId).first()?.let { game ->
                    Top(game, ms, loadArt(context, game.coverUrl, coverWidth, coverWidth * 3 / 2, COVER_CORNER))
                }
            }
        }.awaitAll().filterNotNull()

        Data(
            weekMs = week.sumOf { it.durationMs },
            sessions = week.size,
            dayMs = dayMs.toList(),
            today = today,
            lastWeekSoFarMs = lastWeekSoFar,
            streak = streak,
            playedToday = playedToday,
            top = top,
        )
    }

    @Composable
    private fun Content(data: Data) {
        val size = LocalSize.current
        WidgetRoot(openNexusAction(LocalContext.current)) {
            when {
                size.width < 240.dp -> Small(data, size)
                size.height >= 250.dp -> Large(data, size)
                else -> Wide(data, size)
            }
        }
    }

    /** 2×2: la cifra grande, la comparación y las columnas de la semana. */
    @Composable
    private fun Small(data: Data, size: DpSize) {
        val chartWidth = size.width - PAD * 2
        val chartHeight = (size.height - PAD * 2 - 14.dp - 44.dp - 16.dp - 22.dp).coerceIn(36.dp, 84.dp)
        Column(GlanceModifier.fillMaxSize().padding(PAD)) {
            WidgetLabel("Esta semana")
            Spacer(GlanceModifier.defaultWeight())
            Total(data, 34.sp)
            Comparison(data)
            Spacer(GlanceModifier.defaultWeight())
            Chart(data, chartWidth, chartHeight)
        }
    }

    /** 4×2: datos a la izquierda y las columnas grandes a la derecha. */
    @Composable
    private fun Wide(data: Data, size: DpSize) {
        val inner = size.width - PAD * 2
        val leftWidth = inner * 0.47f
        val chartWidth = inner - leftWidth - 14.dp
        Row(GlanceModifier.fillMaxSize().padding(PAD)) {
            Column(GlanceModifier.width(leftWidth).fillMaxHeight()) {
                WidgetLabel("Esta semana")
                Spacer(GlanceModifier.defaultWeight())
                Total(data, 36.sp)
                Comparison(data)
                Spacer(GlanceModifier.height(6.dp))
                Streak(data)
                Spacer(GlanceModifier.defaultWeight())
                data.top.firstOrNull()?.let { MostPlayed(it) }
            }
            Spacer(GlanceModifier.width(14.dp))
            Chart(data, chartWidth, size.height - PAD * 2)
        }
    }

    /** 4×3 o más: todo, más la lista de los más jugados. */
    @Composable
    private fun Large(data: Data, size: DpSize) {
        val inner = size.width - PAD * 2
        val fixed = PAD * 2 + 16.dp + 8.dp + NUMBER_ROW + 12.dp
        val listRow = 36.dp + 8.dp
        val topRows = if (data.top.isEmpty()) 0 else ((size.height - fixed - MIN_CHART - 12.dp - 22.dp) / listRow).toInt().coerceIn(0, data.top.size)
        val listHeight = if (topRows == 0) 0.dp else 12.dp + 22.dp + listRow * topRows - 8.dp
        val chartHeight = size.height - fixed - listHeight
        val maxTop = data.top.maxOfOrNull { it.ms } ?: 1L
        Column(GlanceModifier.fillMaxSize().padding(PAD)) {
            Row(GlanceModifier.fillMaxWidth().height(16.dp), verticalAlignment = Alignment.CenterVertically) {
                WidgetLabel("Tiempo de juego")
                Spacer(GlanceModifier.defaultWeight())
                Text("Esta semana", style = TextStyle(color = WidgetColors.Faint, fontSize = 10.sp, fontFamily = Condensed), maxLines = 1)
            }
            Spacer(GlanceModifier.height(8.dp))
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column {
                    Total(data, 36.sp)
                    Comparison(data)
                }
                Spacer(GlanceModifier.defaultWeight())
                Column(horizontalAlignment = Alignment.End) {
                    if (data.streak >= 2) StreakBadge(data)
                    if (hasComparison(data)) {
                        Text(sessionsText(data.sessions), style = TextStyle(color = WidgetColors.Muted, fontSize = 11.sp), maxLines = 1)
                    }
                }
            }
            Spacer(GlanceModifier.height(12.dp))
            Chart(data, inner, chartHeight)
            if (topRows > 0) {
                Spacer(GlanceModifier.height(12.dp))
                WidgetLabel("Más jugados", icon = R.drawable.ic_widget_gamepad, tint = WidgetColors.Muted)
                Spacer(GlanceModifier.height(8.dp))
                Column(GlanceModifier.fillMaxWidth()) {
                    data.top.take(topRows).forEachIndexed { i, top ->
                        if (i > 0) Spacer(GlanceModifier.height(8.dp))
                        TopRow(top, maxTop, inner)
                    }
                }
            }
        }
    }

    @Composable
    private fun Total(data: Data, size: TextUnit) {
        val (value, unit) = durationParts(data.weekMs)
        BigNumber(value, unit, size)
    }

    @Composable
    private fun Comparison(data: Data) {
        val (text, color) = comparison(data)
        Text(text, style = TextStyle(color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }

    /** Racha si la hay; si no, cuántas partidas (cuando la línea de arriba no lo dijo ya). */
    @Composable
    private fun Streak(data: Data) {
        when {
            data.streak >= 2 -> StreakBadge(data)
            hasComparison(data) -> Text(sessionsText(data.sessions), style = TextStyle(color = WidgetColors.Muted, fontSize = 11.sp), maxLines = 1)
        }
    }

    @Composable
    private fun StreakBadge(data: Data) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(R.drawable.ic_widget_flame), contentDescription = null, modifier = GlanceModifier.size(13.dp), colorFilter = ColorFilter.tint(WidgetColors.Warn))
            Spacer(GlanceModifier.width(4.dp))
            Text(
                "${data.streak} días seguidos",
                style = TextStyle(color = WidgetColors.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
    }

    @Composable
    private fun Chart(data: Data, width: Dp, height: Dp) {
        val context = LocalContext.current
        val widthPx = context.px(width.value)
        val heightPx = context.px(height.value)
        val bitmap = remember(data.dayMs, data.today, widthPx, heightPx) {
            weekChartBitmap(widthPx, heightPx, data.dayMs, data.today, context.density)
        }
        Image(
            ImageProvider(bitmap),
            contentDescription = "Tiempo jugado cada día de esta semana",
            modifier = GlanceModifier.size(width, height),
            contentScale = ContentScale.FillBounds,
        )
    }

    /** El más jugado de la semana, pequeño (en el ancho). */
    @Composable
    private fun MostPlayed(top: Top) {
        val play = playGameAction(LocalContext.current, top.game.id)
        Row(GlanceModifier.fillMaxWidth().clickable(play), verticalAlignment = Alignment.CenterVertically) {
            CoverTile(top.cover, top.game.title, 22.dp, 33.dp, null, radius = 5.dp)
            Spacer(GlanceModifier.width(8.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text("MÁS JUGADO", style = TextStyle(color = WidgetColors.Faint, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = Condensed), maxLines = 1)
                Text(top.game.title, style = TextStyle(color = WidgetColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            }
        }
    }

    /** Fila de la lista de más jugados: carátula, nombre, barra proporcional y horas. */
    @Composable
    private fun TopRow(top: Top, maxMs: Long, width: Dp) {
        val context = LocalContext.current
        val play = playGameAction(context, top.game.id)
        val barWidth = (width - 24.dp - 10.dp - 10.dp - 52.dp).coerceAtLeast(20.dp)
        val barPx = context.px(barWidth.value)
        val fraction = top.ms.toFloat() / maxMs.coerceAtLeast(1L)
        val bar = remember(fraction, barPx) { meterBitmap(barPx, context.px(4f), fraction, WidgetColors.ACCENT, WidgetColors.ACCENT_LIGHT) }
        Row(GlanceModifier.width(width).height(36.dp).clickable(play), verticalAlignment = Alignment.CenterVertically) {
            CoverTile(top.cover, top.game.title, 24.dp, 36.dp, null, radius = 5.dp)
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.width(barWidth)) {
                Text(top.game.title, style = TextStyle(color = WidgetColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Spacer(GlanceModifier.height(5.dp))
                Image(ImageProvider(bar), contentDescription = null, modifier = GlanceModifier.width(barWidth).height(4.dp), contentScale = ContentScale.FillBounds)
            }
            Spacer(GlanceModifier.width(10.dp))
            Text(
                formatDurationShort(top.ms),
                modifier = GlanceModifier.width(52.dp),
                style = TextStyle(color = WidgetColors.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = Condensed, textAlign = TextAlign.End),
                maxLines = 1,
            )
        }
    }

    /** Hay con qué comparar: jugaste esta semana y también la anterior hasta este punto. */
    private fun hasComparison(data: Data) = data.weekMs > 0 && data.lastWeekSoFarMs >= TimeUnit.MINUTES.toMillis(5)

    private fun comparison(data: Data): Pair<String, ColorProvider> = when {
        data.weekMs == 0L -> "Aún sin jugar esta semana" to WidgetColors.Muted
        !hasComparison(data) -> sessionsText(data.sessions) to WidgetColors.Muted
        else -> {
            val change = ((data.weekMs - data.lastWeekSoFarMs) * 100.0 / data.lastWeekSoFarMs).roundToInt()
            if (change >= 0) "▲ $change % vs. la semana pasada" to WidgetColors.Glow
            else "▼ ${-change} % vs. la semana pasada" to WidgetColors.Muted
        }
    }

    private fun sessionsText(sessions: Int) = when (sessions) {
        0 -> "Sin partidas"
        1 -> "1 partida"
        else -> "$sessions partidas"
    }

    private companion object {
        const val TOP = 3
        const val STREAK_DAYS = 60
        val PAD = 14.dp
        val MIN_CHART = 56.dp
        val NUMBER_ROW = 64.dp
    }
}

class PlaytimeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = PlaytimeWidget()
}
