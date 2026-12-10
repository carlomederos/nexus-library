package dev.nexus.library.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import dev.nexus.library.R
import dev.nexus.library.core.model.Game
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlin.math.min

/**
 * Favoritos: tus portadas en una cuadrícula que llena el widget (más grande = más juegos, nunca huecos enormes).
 * Primero van tus favoritos; si sobra espacio se completa con lo que jugaste hace poco y, al final, con lo último
 * que agregaste. Cada portada abre su juego.
 */
class FavoritesWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error) {

    override val sizeMode: SizeMode = SizeMode.Exact

    /** [favorites]: cuántos de [games] (los primeros) son favoritos; [recent]: cuántos más son recientes. */
    private class Data(val favorites: Int, val recent: Int, val games: List<Game>, val covers: List<Bitmap?>)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = safeLoad("Favoritos") { load(context) }
        provideContent {
            val data = rememberWidgetData(initial) { safeLoad("Favoritos") { load(context) } }
            when {
                data == null -> RetryState(WidgetKind.FAVORITES)
                data.games.isEmpty() -> EmptyState(
                    "Favoritos",
                    "Aún no hay juegos",
                    "Agrega juegos en Nexus y marca tus favoritos con ★ para tenerlos aquí.",
                )
                else -> Content(data)
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) =
        showWidgetError(context, appWidgetId, WidgetKind.FAVORITES, throwable)

    private suspend fun load(context: Context): Data = coroutineScope {
        val repo = context.widgetDeps().repository()
        val library = repo.observeLibrary().first().filter { !it.isHidden }
        val favorites = library.filter { it.isFavorite }.sortedByDescending { it.lastPlayedAt ?: it.addedAt }.take(MAX)
        val taken = favorites.mapTo(HashSet()) { it.id }
        val recent = repo.observeRecentlyPlayed(MAX).first().filter { !it.isHidden && taken.add(it.id) }
            .take(MAX - favorites.size)
        val newest = library.sortedByDescending { it.addedAt }.filter { taken.add(it.id) }
            .take(MAX - favorites.size - recent.size)
        val games = favorites + recent + newest
        val width = context.px(92f).coerceAtMost(300)
        val covers = games.map { game -> async { loadArt(context, game.coverUrl, width, width * 3 / 2, COVER_CORNER) } }.awaitAll()
        Data(favorites.size, recent.size, games, covers)
    }

    @Composable
    private fun Content(data: Data) {
        val context = LocalContext.current
        val size = LocalSize.current
        val gridWidth = size.width - PAD * 2
        val gridHeight = size.height - PAD * 2 - HEADER - GAP
        val grid = CoverGrid.fit(gridWidth, gridHeight, data.games.size, GAP, TITLE)
        val shown = data.games.take(grid.columns * grid.rows)
        val rowWidth = grid.tileWidth * grid.columns + GAP * (grid.columns - 1)
        val favorites = min(data.favorites, shown.size)
        val label = when {
            favorites == shown.size -> "Favoritos"
            favorites > 0 -> if (size.width >= 300.dp) "Favoritos y recientes" else "Tus juegos"
            data.recent > 0 -> "Recientes"
            else -> "Tu biblioteca"
        }
        WidgetRoot(null) {
            Column(GlanceModifier.fillMaxSize().padding(PAD)) {
                Row(
                    GlanceModifier.fillMaxWidth().height(HEADER).clickable(openNexusAction(context)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WidgetLabel(
                        label,
                        icon = if (favorites > 0) R.drawable.ic_widget_star else R.drawable.ic_widget_logo,
                        tint = if (favorites > 0) WidgetColors.Warn else null,
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        if (size.width >= 300.dp) "Abrir Nexus  ›" else "›",
                        style = TextStyle(color = WidgetColors.Faint, fontSize = 10.sp, fontFamily = Condensed),
                        maxLines = 1,
                    )
                }
                Spacer(GlanceModifier.height(GAP))
                Column(
                    GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    shown.chunked(grid.columns).forEachIndexed { r, line ->
                        if (r > 0) Spacer(GlanceModifier.height(GAP))
                        Row(GlanceModifier.width(rowWidth)) {
                            line.forEachIndexed { c, game ->
                                val index = r * grid.columns + c
                                Tile(game, data.covers[index], grid, first = c == 0)
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Tile(game: Game, cover: Bitmap?, grid: CoverGrid, first: Boolean) {
        val play = playGameAction(LocalContext.current, game.id)
        Column(GlanceModifier.padding(start = if (first) 0.dp else GAP).clickable(play)) {
            CoverTile(cover, game.title, grid.tileWidth, grid.tileHeight, play)
            if (grid.titles) {
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    game.title,
                    modifier = GlanceModifier.width(grid.tileWidth),
                    style = TextStyle(color = WidgetColors.Muted, fontSize = 10.sp, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
    }

    private companion object {
        const val MAX = 12
        val PAD = 12.dp
        val HEADER = 18.dp
        val GAP = 8.dp
        val TITLE = 18.dp
    }
}

/** Cuadrícula de carátulas 2:3 que mejor llena un espacio: primero mostrar más juegos, sin bajar de 64 dp. */
internal data class CoverGrid(val columns: Int, val rows: Int, val tileWidth: Dp, val tileHeight: Dp, val titles: Boolean) {
    companion object {
        private val MIN_TILE = 64.dp
        private val COMFY_TILE = 100.dp

        fun fit(width: Dp, height: Dp, count: Int, gap: Dp, titleHeight: Dp): CoverGrid {
            val plain = best(width, height, count, gap, 0.dp)
            val titled = best(width, height, count, gap, titleHeight)
            // Con nombres debajo si caben los mismos juegos (ayudan cuando una carátula falta o se parece a otra).
            return if (titled != null && plain != null && titled.columns * titled.rows >= min(count, plain.columns * plain.rows)) {
                titled.copy(titles = true)
            } else {
                plain ?: CoverGrid(1, 1, minOf(width, height / 1.5f), minOf(width, height / 1.5f) * 1.5f, false)
            }
        }

        private fun best(width: Dp, height: Dp, count: Int, gap: Dp, extra: Dp): CoverGrid? {
            var best: CoverGrid? = null
            var bestScore = 0f
            for (rows in 1..3) for (columns in 1..6) {
                val byWidth = (width - gap * (columns - 1)) / columns
                val byHeight = ((height - gap * (rows - 1)) / rows - extra) / 1.5f
                val tile = minOf(byWidth, byHeight)
                if (tile < MIN_TILE) continue
                val slots = rows * columns
                val shown = min(count, slots)
                if (shown <= (rows - 1) * columns) continue // sin filas vacías
                val score = shown * minOf(tile, COMFY_TILE).value
                if (score > bestScore + 0.5f) {
                    bestScore = score
                    best = CoverGrid(columns, rows, tile, tile * 1.5f, false)
                }
            }
            return best
        }
    }
}

class FavoritesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = FavoritesWidget()
}
