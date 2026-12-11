package dev.nexus.library.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.nexus.library.R
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first

/**
 * Una consola en el escritorio (SNES, GBA, PSP…): sus juegos en portadas, primero los que jugaste hace poco.
 * Al colocarlo se elige la consola; tocar su nombre la cambia. Sin elegir, muestra la que tiene más juegos.
 */
class ConsoleWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error) {

    override val sizeMode: SizeMode = SizeMode.Exact

    /** [platform] null = biblioteca vacía. [total]: juegos de la consola ([games] son los primeros, hasta [MAX]). */
    private class Data(val platform: Platform?, val total: Int, val games: List<Game>, val covers: List<Bitmap?>)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val chosen = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)[CONSOLE_KEY]
        val initial = safeLoad("Consola") { load(context, chosen) }
        provideContent {
            val console = currentState(CONSOLE_KEY)
            val data = rememberWidgetData(initial) { safeLoad("Consola") { load(context, console) } }
            val choose = chooseConsoleAction(context, appWidgetId)
            val platform = data?.platform
            when {
                data == null -> RetryState(WidgetKind.CONSOLE)
                platform == null -> EmptyState(
                    "Consola",
                    "Aún no hay juegos",
                    "Agrega tus ROMs en Nexus (Ajustes → Emuladores y ROMs) y aquí verás los de una consola.",
                )
                data.games.isEmpty() -> EmptyState(
                    platform.shortName,
                    "No hay juegos de ${platform.name}",
                    "Están ocultos o ya no están en tus carpetas. Toca para elegir otra consola.",
                    onClick = choose,
                    button = "Elegir consola",
                )
                else -> Content(data, platform, choose)
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) =
        showWidgetError(context, appWidgetId, WidgetKind.CONSOLE, throwable)

    private suspend fun load(context: Context, chosen: String?): Data = coroutineScope {
        val library = context.widgetDeps().repository().observeLibrary().first()
        val counts = library.groupingBy { it.platformId }.eachCount()
        val platform = chosen?.let(Platform::byId) ?: defaultConsole(counts)?.let(Platform::byId)
            ?: return@coroutineScope Data(null, 0, emptyList(), emptyList())
        val all = library.filter { it.platformId == platform.id }.sortedWith(
            compareByDescending<Game> { it.lastPlayedAt ?: 0L }
                .thenByDescending { it.isFavorite }
                .thenBy { it.title.lowercase() },
        )
        val games = all.take(MAX)
        val width = context.px(92f).coerceAtMost(300)
        val covers = games.map { game -> async { loadArt(context, game.coverUrl, width, width * 3 / 2, COVER_CORNER) } }.awaitAll()
        Data(platform, all.size, games, covers)
    }

    @Composable
    private fun Content(data: Data, platform: Platform, choose: Action) {
        val size = LocalSize.current
        val grid = CoverGrid.fit(size.width - PAD * 2, size.height - PAD * 2 - HEADER - GAP, data.games.size, GAP, TITLE)
        val accent = ColorProvider(Color(ConsoleStyle.accent(platform.id)))
        val showName = size.width >= 250.dp && platform.name != platform.shortName
        WidgetRoot(null) {
            Column(GlanceModifier.fillMaxSize().padding(PAD)) {
                Row(
                    GlanceModifier.fillMaxWidth().height(HEADER).clickable(choose),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Chip(platform.shortName, dot = accent)
                    Spacer(GlanceModifier.width(8.dp))
                    if (showName) {
                        Text(
                            platform.name,
                            style = TextStyle(color = WidgetColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            maxLines = 1,
                        )
                        Spacer(GlanceModifier.width(4.dp))
                    }
                    // Pista de que se puede cambiar de consola tocando aquí.
                    Text("▾", style = TextStyle(color = WidgetColors.Faint, fontSize = 11.sp), maxLines = 1)
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        if (data.total == 1) "1 juego" else "${data.total} juegos",
                        style = TextStyle(color = WidgetColors.Faint, fontSize = 10.sp, fontFamily = Condensed),
                        maxLines = 1,
                    )
                }
                Spacer(GlanceModifier.height(GAP))
                CoverShelf(data.games, data.covers, grid, GAP, GlanceModifier.fillMaxWidth().defaultWeight())
            }
        }
    }

    private companion object {
        const val MAX = 12
        val PAD = 12.dp
        val HEADER = 20.dp
        val GAP = 8.dp
        val TITLE = 18.dp
    }
}

/** La consola con más juegos (las emuladas antes que Android, que no es “una consola”). */
internal fun defaultConsole(counts: Map<String, Int>): String? =
    counts.filterKeys { it != Platform.ANDROID.id }.maxByOrNull { it.value }?.key ?: counts.keys.firstOrNull()

/** Abre la pantalla para elegir la consola de este widget. */
internal fun chooseConsoleAction(context: Context, appWidgetId: Int): Action =
    actionStartActivity(
        Intent(context, ConsoleWidgetConfigActivity::class.java)
            // Un “data” por widget para que Android no confunda los toques de dos widgets de consola.
            .setData(Uri.parse("nexus://console/$appWidgetId"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
    )

/** Color de acento de cada consola (el punto de su etiqueta en el widget y en el selector). */
internal object ConsoleStyle {
    fun accent(platformId: String): Int = when (platformId) {
        "nes", "3ds", "switch" -> 0xFFFF5C7A
        "snes", "gc" -> 0xFFB8A6FF
        "gb", "gbc", "n64", "android" -> 0xFF2EE6A6
        "gba", "nds" -> 0xFF8C9BFF
        "genesis", "psx", "ps2" -> 0xFF5B8CFF
        "psp", "wii" -> 0xFF38D9FF
        else -> 0xFFB8A6FF
    }.toInt()
}

class ConsoleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ConsoleWidget()
}
