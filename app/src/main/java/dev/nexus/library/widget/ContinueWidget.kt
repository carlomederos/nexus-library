package dev.nexus.library.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.nexus.library.R
import dev.nexus.library.core.model.Game
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlin.math.min

/**
 * Continuar jugando: tu último juego con su arte y un botón para seguir. Pequeño es un póster; ancho, arte de fondo
 * con la carátula; alto, además, los otros juegos recientes. Si aún no juegas nada, sugiere lo último que agregaste.
 */
class ContinueWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error) {

    override val sizeMode: SizeMode = SizeMode.Exact

    private class Entry(val game: Game, val cover: Bitmap?)

    /** [fresh]: no hay juegos jugados y se muestran los últimos agregados. */
    private class Data(val fresh: Boolean, val main: Entry?, val hero: Bitmap?, val others: List<Entry>)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = safeLoad("Continuar jugando") { load(context) }
        provideContent {
            val data = rememberWidgetData(initial) { safeLoad("Continuar jugando") { load(context) } }
            val main = data?.main
            when {
                data == null -> RetryState(WidgetKind.CONTINUE)
                main == null -> EmptyState(
                    "Continuar jugando",
                    "Tu biblioteca está vacía",
                    "Agrega juegos en Nexus y aquí tendrás el último que jugaste.",
                )
                else -> Content(data, main)
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) =
        showWidgetError(context, appWidgetId, WidgetKind.CONTINUE, throwable)

    private suspend fun load(context: Context): Data = coroutineScope {
        val repo = context.widgetDeps().repository()
        val recent = repo.observeRecentlyPlayed(OTHERS + 1).first()
        val fresh = recent.isEmpty()
        val games = if (!fresh) recent else {
            repo.observeLibrary().first().filter { !it.isHidden }.sortedByDescending { it.addedAt }.take(OTHERS + 1)
        }
        val main = games.firstOrNull()
        // El arte de fondo va bajo un velo oscuro: con 2x de densidad basta y ahorra memoria.
        val heroScale = min(context.density, 2f)
        val cover = async { loadArt(context, main?.coverUrl, context.px(170f), context.px(255f), COVER_CORNER) }
        val hero = async {
            loadArt(context, main?.heroUrl ?: main?.coverUrl, (520 * heroScale).toInt(), (290 * heroScale).toInt())
        }
        val others = games.drop(1).map { game ->
            async { Entry(game, loadArt(context, game.coverUrl, context.px(40f), context.px(60f), COVER_CORNER)) }
        }
        Data(fresh, main?.let { Entry(it, cover.await()) }, hero.await(), others.awaitAll())
    }

    @Composable
    private fun Content(data: Data, main: Entry) {
        val size = LocalSize.current
        when {
            size.width < 200.dp -> Poster(data, main)
            size.height >= 250.dp && data.others.isNotEmpty() -> Tall(data, main, size)
            else -> Wide(data, main, size)
        }
    }

    /** 2×2: la carátula a todo el widget, con el nombre y un botón redondo. */
    @Composable
    private fun Poster(data: Data, main: Entry) {
        val play = playGameAction(LocalContext.current, main.game.id)
        // El fondo (hero) primero: es arte sin texto. Con la carátula, su propio título se asomaba bajo el nuestro.
        val art = (if (main.game.heroUrl != null) data.hero else null) ?: main.cover ?: data.hero
        WidgetRoot(play) {
            FullBleedArt(art, main.game.title)
            Scrim(R.drawable.widget_scrim_bottom)
            Column(GlanceModifier.fillMaxSize().padding(12.dp)) {
                Chip(if (data.fresh) "Nuevo" else "Continuar", onArt = true, dot = WidgetColors.Glow)
                Spacer(GlanceModifier.defaultWeight())
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(GlanceModifier.defaultWeight()) {
                        Text(
                            main.game.title,
                            style = TextStyle(color = WidgetColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            maxLines = if (art == null) 4 else 2,
                        )
                        shortMeta(main.game, data.fresh)?.let {
                            Text(it, style = TextStyle(color = WidgetColors.Muted, fontSize = 11.sp), maxLines = 1)
                        }
                    }
                    Spacer(GlanceModifier.width(8.dp))
                    PlayCircle(38.dp, play)
                }
            }
        }
    }

    /** 4×2: arte de fondo, carátula, nombre, cuándo jugaste y el botón. */
    @Composable
    private fun Wide(data: Data, main: Entry, size: DpSize) {
        val play = playGameAction(LocalContext.current, main.game.id)
        WidgetRoot(play) {
            FullBleedArt(data.hero, null)
            Scrim(R.drawable.widget_scrim_left)
            HeroContent(data, main, play, size.width, size.height)
        }
    }

    /** 4×3 o más: el bloque de arriba como el ancho y, abajo, los otros juegos recientes. */
    @Composable
    private fun Tall(data: Data, main: Entry, size: DpSize) {
        val context = LocalContext.current
        val play = playGameAction(context, main.game.id)
        val columns = if (size.width >= 300.dp) 2 else 1
        val rows = min((data.others.size + columns - 1) / columns, 2)
        val listHeight = LIST_TOP + LIST_LABEL + LIST_GAP + ITEM_HEIGHT * rows + LIST_GAP * (rows - 1) + LIST_BOTTOM
        val heroHeight = size.height - listHeight
        val itemWidth = (size.width - PAD * 2 - LIST_GAP * (columns - 1)) / columns
        // El arte va detrás de todo y se funde hacia abajo, donde está la lista (sin un corte entre las dos partes).
        WidgetRoot(null) {
            FullBleedArt(data.hero, null)
            Scrim(R.drawable.widget_scrim_left)
            Scrim(R.drawable.widget_scrim_tall)
            Column(GlanceModifier.fillMaxSize()) {
                Box(GlanceModifier.fillMaxWidth().height(heroHeight).clickable(play)) {
                    HeroContent(data, main, play, size.width, heroHeight)
                }
                Column(GlanceModifier.fillMaxWidth().padding(start = PAD, end = PAD, top = LIST_TOP)) {
                    WidgetLabel(if (data.fresh) "Más en tu biblioteca" else "También jugaste", icon = R.drawable.ic_widget_clock, tint = WidgetColors.Muted)
                    Spacer(GlanceModifier.height(LIST_GAP))
                    data.others.take(rows * columns).chunked(columns).forEachIndexed { r, line ->
                        if (r > 0) Spacer(GlanceModifier.height(LIST_GAP))
                        Row(GlanceModifier.fillMaxWidth()) {
                            line.forEachIndexed { c, entry ->
                                if (c > 0) Spacer(GlanceModifier.width(LIST_GAP))
                                OtherGame(entry, itemWidth, data.fresh)
                            }
                        }
                    }
                }
            }
        }
    }

    /** Carátula + textos + botón; llena el alto que se le dé. */
    @Composable
    private fun HeroContent(data: Data, main: Entry, play: Action, width: Dp, height: Dp) {
        val compact = height < 150.dp
        val innerHeight = height - PAD * 2
        val coverWidth = minOf(innerHeight * (2f / 3f), width * 0.34f)
        Row(GlanceModifier.fillMaxSize().padding(PAD), verticalAlignment = Alignment.CenterVertically) {
            CoverTile(main.cover, main.game.title, coverWidth, coverWidth * 1.5f, play, radius = 12.dp)
            Spacer(GlanceModifier.width(14.dp))
            Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    WidgetLabel(if (data.fresh) "Para empezar" else "Continuar jugando")
                    val platform = platformName(main.game)
                    if (platform != null && width >= 330.dp && !compact) {
                        Spacer(GlanceModifier.defaultWeight())
                        Chip(platform, onArt = true)
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    main.game.title,
                    style = TextStyle(
                        color = WidgetColors.Text,
                        fontSize = if (compact) 15.sp else if (width >= 330.dp) 20.sp else 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = if (compact) 1 else 2,
                )
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    longMeta(main.game, data.fresh, withPlatform = width < 330.dp || compact),
                    style = TextStyle(color = WidgetColors.Muted, fontSize = if (compact) 11.sp else 12.sp),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.height(if (compact) 6.dp else 12.dp))
                PlayPill(play, if (data.fresh) "Jugar" else "Continuar", compact = compact)
            }
        }
    }

    @Composable
    private fun OtherGame(entry: Entry, width: Dp, fresh: Boolean) {
        val play = playGameAction(LocalContext.current, entry.game.id)
        Row(GlanceModifier.width(width).height(ITEM_HEIGHT).clickable(play), verticalAlignment = Alignment.CenterVertically) {
            CoverTile(entry.cover, entry.game.title, 30.dp, 45.dp, null, radius = 6.dp)
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(
                    entry.game.title,
                    style = TextStyle(color = WidgetColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    shortMeta(entry.game, fresh) ?: "",
                    style = TextStyle(color = WidgetColors.Muted, fontSize = 10.sp),
                    maxLines = 1,
                )
            }
        }
    }

    /** “PS2 · hace 2 h” (o “PS2 · sin jugar”). */
    private fun shortMeta(game: Game, fresh: Boolean): String? =
        listOfNotNull(platformName(game), if (fresh) "sin jugar" else formatAgo(game.lastPlayedAt))
            .joinToString(" · ").ifEmpty { null }

    /** “Jugado hace 2 h · 12,5 h en total”. */
    private fun longMeta(game: Game, fresh: Boolean, withPlatform: Boolean): String {
        val parts = buildList {
            if (withPlatform) platformName(game)?.let(::add)
            if (fresh) add("Aún sin jugar") else formatAgo(game.lastPlayedAt)?.let { add("Jugado $it") }
            if (game.totalPlayTimeMs >= 60_000) add("${formatDurationShort(game.totalPlayTimeMs)} en total")
        }
        return parts.joinToString(" · ")
    }

    private companion object {
        const val OTHERS = 4
        val PAD = 14.dp
        val ITEM_HEIGHT = 45.dp
        val LIST_TOP = 10.dp
        val LIST_LABEL = 14.dp
        val LIST_GAP = 8.dp
        val LIST_BOTTOM = 14.dp
    }
}

class ContinueWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ContinueWidget()
}
