package dev.nexus.library.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.width
import dev.nexus.library.core.model.Game
import kotlinx.coroutines.flow.first

/** Favoritos: portadas de tus favoritos; cada una abre su juego. Sin favoritos, muestra los recientes. */
class FavoritesWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(DpSize(180.dp, 120.dp), DpSize(250.dp, 120.dp), DpSize(250.dp, 230.dp), DpSize(330.dp, 230.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.widgetDeps().repository()
        val favorites = repo.observeLibrary().first().filter { it.isFavorite }
            .sortedByDescending { it.lastPlayedAt ?: 0L }
        val fromFavorites = favorites.isNotEmpty()
        val games = (if (fromFavorites) favorites else repo.observeRecentlyPlayed(MAX).first()).take(MAX)
        val density = context.resources.displayMetrics.density
        val covers = games.associate { it.id to loadBitmap(context, it.coverUrl, (64 * density).toInt(), (96 * density).toInt()) }
        provideContent { Content(games, covers, fromFavorites) }
    }

    @Composable
    private fun Content(games: List<Game>, covers: Map<String, Bitmap?>, fromFavorites: Boolean) {
        val context = LocalContext.current
        val size = LocalSize.current
        WidgetFrame(if (games.isEmpty()) openNexusAction(context) else null, padding = 12.dp) {
            WidgetHeader(if (fromFavorites) "Favoritos" else "Recientes")
            if (games.isEmpty()) {
                Spacer(GlanceModifier.defaultWeight())
                EmptyMessage("Sin favoritos aún", "Marca juegos con ★ (o X en el mando) en Nexus.")
                return@WidgetFrame
            }
            Spacer(GlanceModifier.height(8.dp))
            // Cuántas portadas caben: columnas por ancho y filas por alto.
            val coverW = 52.dp
            val gap = 8.dp
            val columns = (((size.width - 24.dp + gap) / (coverW + gap)).toInt()).coerceIn(2, 6)
            val rows = if (size.height >= 220.dp) 2 else 1
            games.take(columns * rows).chunked(columns).forEachIndexed { r, rowGames ->
                if (r > 0) Spacer(GlanceModifier.height(gap))
                Row {
                    rowGames.forEachIndexed { i, game ->
                        if (i > 0) Spacer(GlanceModifier.width(gap))
                        WidgetCover(covers[game.id], game.title, coverW, playGameAction(context, game.id))
                    }
                }
            }
        }
    }

    private companion object {
        const val MAX = 12
    }
}

class FavoritesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = FavoritesWidget()
}
