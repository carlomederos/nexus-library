package dev.nexus.library.widget

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.nexus.library.R
import dev.nexus.library.core.model.Game

/** Letra estrecha para etiquetas y cifras, al estilo de los paneles de consola. */
internal val Condensed = FontFamily("sans-serif-condensed")

/**
 * Raíz de todos los widgets: fondo de Nexus, esquinas del sistema (Android 12+) y marcado como fondo oficial
 * del widget para que el escritorio lo recorte y anime bien.
 */
@Composable
internal fun WidgetRoot(onClick: Action?, contentAlignment: Alignment = Alignment.TopStart, content: @Composable () -> Unit) {
    var modifier = GlanceModifier.fillMaxSize()
        .appWidgetBackground()
        .cornerRadius(R.dimen.widget_radius)
        .background(ImageProvider(R.drawable.widget_background))
    if (onClick != null) modifier = modifier.clickable(onClick)
    Box(modifier, contentAlignment = contentAlignment) { content() }
}

/** Arte del juego a todo el widget (se recorta al centro). */
@Composable
internal fun FullBleedArt(bitmap: Bitmap?, description: String?) {
    if (bitmap != null) {
        Image(ImageProvider(bitmap), contentDescription = description, modifier = GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Velo de degradado a todo el widget, para que el texto se lea sobre el arte. */
@Composable
internal fun Scrim(drawable: Int) {
    Image(ImageProvider(drawable), contentDescription = null, modifier = GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
}

/** Etiqueta pequeña de sección: logo de Nexus (o un icono) y el título en mayúsculas. */
@Composable
internal fun WidgetLabel(text: String, icon: Int = R.drawable.ic_widget_logo, tint: ColorProvider? = null, color: ColorProvider = WidgetColors.Muted) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            ImageProvider(icon),
            contentDescription = null,
            modifier = GlanceModifier.size(13.dp),
            colorFilter = tint?.let { ColorFilter.tint(it) },
        )
        Spacer(GlanceModifier.width(6.dp))
        Text(
            text.uppercase(),
            style = TextStyle(color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = Condensed),
            maxLines = 1,
        )
    }
}

/** Pastilla con texto; [onArt] la oscurece para leerse sobre cualquier imagen. */
@Composable
internal fun Chip(text: String, onArt: Boolean = false, dot: ColorProvider? = null) {
    Row(
        GlanceModifier
            .background(ImageProvider(if (onArt) R.drawable.widget_chip_dark else R.drawable.widget_chip))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Image(ImageProvider(R.drawable.widget_dot), contentDescription = null, modifier = GlanceModifier.size(6.dp), colorFilter = ColorFilter.tint(dot))
            Spacer(GlanceModifier.width(5.dp))
        }
        Text(
            text.uppercase(),
            style = TextStyle(color = WidgetColors.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = Condensed),
            maxLines = 1,
        )
    }
}

/** Carátula 2:3; sin imagen, un degradado con el nombre del juego (o sus iniciales si es muy pequeña). */
@Composable
internal fun CoverTile(bitmap: Bitmap?, title: String, width: Dp, height: Dp, onClick: Action?, radius: Dp = 10.dp) {
    var modifier = GlanceModifier.size(width, height)
        .cornerRadius(radius)
        .background(ImageProvider(R.drawable.widget_cover_placeholder))
    if (onClick != null) modifier = modifier.clickable(onClick)
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            bitmap != null -> Image(
                ImageProvider(bitmap),
                contentDescription = title,
                modifier = GlanceModifier.fillMaxSize().cornerRadius(radius),
                contentScale = ContentScale.Crop,
            )
            width >= 60.dp -> Text(
                title,
                modifier = GlanceModifier.padding(6.dp),
                style = TextStyle(
                    color = WidgetColors.Text,
                    fontSize = if (width >= 96.dp) 13.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 4,
            )
            else -> Text(
                initials(title),
                style = TextStyle(color = WidgetColors.Text, fontSize = (width.value * 0.32f).sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
    }
}

internal fun initials(title: String): String =
    title.split(' ', ':', '-').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

/** Botón redondo menta con ▶. */
@Composable
internal fun PlayCircle(size: Dp, onClick: Action) {
    Box(
        GlanceModifier.size(size)
            .background(ImageProvider(R.drawable.widget_play_circle))
            .cornerRadius(size / 2)
            .clickable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(ImageProvider(R.drawable.ic_widget_play), contentDescription = "Jugar", modifier = GlanceModifier.size(size * 0.5f))
    }
}

/** Pastilla “▶ Jugar”. */
@Composable
internal fun PlayPill(onClick: Action, label: String = "Jugar", compact: Boolean = false) {
    Row(
        GlanceModifier
            .background(ImageProvider(R.drawable.widget_play_button))
            .cornerRadius(50.dp)
            .clickable(onClick)
            .padding(start = if (compact) 10.dp else 12.dp, end = if (compact) 12.dp else 16.dp, top = if (compact) 5.dp else 8.dp, bottom = if (compact) 5.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(ImageProvider(R.drawable.ic_widget_play), contentDescription = null, modifier = GlanceModifier.size(if (compact) 12.dp else 14.dp))
        Spacer(GlanceModifier.width(5.dp))
        Text(
            label,
            style = TextStyle(color = WidgetColors.OnGlow, fontSize = if (compact) 12.sp else 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
}

/** Cifra grande con su unidad pequeña al lado: “12,5 h”. */
@Composable
internal fun BigNumber(value: String, unit: String, size: TextUnit = 34.sp, color: ColorProvider = WidgetColors.Text) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = TextStyle(color = color, fontSize = size, fontWeight = FontWeight.Bold, fontFamily = Condensed), maxLines = 1)
        Spacer(GlanceModifier.width(3.dp))
        Text(
            unit,
            modifier = GlanceModifier.padding(bottom = (size.value * 0.14f).dp),
            style = TextStyle(color = WidgetColors.Muted, fontSize = (size.value * 0.44f).sp, fontWeight = FontWeight.Bold, fontFamily = Condensed),
            maxLines = 1,
        )
    }
}

/** Sin datos que mostrar: explica qué hacer y, al tocar, abre Nexus (u [onClick], con su [button]). */
@Composable
internal fun EmptyState(label: String, title: String, body: String, onClick: Action? = null, button: String = "Abrir Nexus") {
    val context = LocalContext.current
    WidgetRoot(onClick ?: openNexusAction(context)) {
        Column(GlanceModifier.fillMaxSize().padding(14.dp)) {
            WidgetLabel(label)
            Spacer(GlanceModifier.defaultWeight())
            Text(title, style = TextStyle(color = WidgetColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 2)
            Spacer(GlanceModifier.height(3.dp))
            Text(body, style = TextStyle(color = WidgetColors.Muted, fontSize = 12.sp), maxLines = 3)
            Spacer(GlanceModifier.height(10.dp))
            Chip(button, dot = WidgetColors.Glow)
        }
    }
}

/** Portadas en cuadrícula ([CoverGrid]), centradas en el espacio que queda; cada una abre su juego. */
@Composable
internal fun CoverShelf(games: List<Game>, covers: List<Bitmap?>, grid: CoverGrid, gap: Dp, modifier: GlanceModifier) {
    val context = LocalContext.current
    val rowWidth = grid.tileWidth * grid.columns + gap * (grid.columns - 1)
    Column(modifier, verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        games.take(grid.columns * grid.rows).chunked(grid.columns).forEachIndexed { r, line ->
            if (r > 0) Spacer(GlanceModifier.height(gap))
            Row(GlanceModifier.width(rowWidth)) {
                line.forEachIndexed { c, game ->
                    val play = playGameAction(context, game.id)
                    Column(GlanceModifier.padding(start = if (c == 0) 0.dp else gap).clickable(play)) {
                        CoverTile(covers.getOrNull(r * grid.columns + c), game.title, grid.tileWidth, grid.tileHeight, play)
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
            }
        }
    }
}

/** Los datos no se pudieron leer: un toque vuelve a intentarlo. */
@Composable
internal fun RetryState(kind: WidgetKind) {
    WidgetRoot(refreshAction(kind), contentAlignment = Alignment.Center) {
        Column(GlanceModifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                ImageProvider(R.drawable.ic_widget_refresh),
                contentDescription = null,
                modifier = GlanceModifier.size(22.dp),
                colorFilter = ColorFilter.tint(WidgetColors.Glow),
            )
            Spacer(GlanceModifier.height(8.dp))
            Text(
                "No se pudo cargar",
                style = TextStyle(color = WidgetColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                maxLines = 1,
            )
            Text(
                "Toca para reintentar",
                style = TextStyle(color = WidgetColors.Muted, fontSize = 11.sp, textAlign = TextAlign.Center),
                maxLines = 1,
            )
        }
    }
}
