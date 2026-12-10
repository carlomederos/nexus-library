package dev.nexus.library.widget

import android.content.Context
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
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.nexus.library.R
import dev.nexus.library.core.model.Game
import kotlinx.coroutines.flow.first

/** Continuar jugando: tu último juego con un botón que lo abre directo. */
class ContinueWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val game = context.widgetDeps().repository().observeRecentlyPlayed(1).first().firstOrNull()
        val density = context.resources.displayMetrics.density
        val cover = loadBitmap(context, game?.coverUrl, (90 * density).toInt(), (135 * density).toInt())
        val hero = loadBitmap(context, game?.heroUrl ?: game?.coverUrl, (360 * density).toInt(), (180 * density).toInt())
        provideContent { Content(game, cover, hero) }
    }

    @androidx.compose.runtime.Composable
    private fun Content(game: Game?, cover: android.graphics.Bitmap?, hero: android.graphics.Bitmap?) {
        val context = LocalContext.current
        val wide = LocalSize.current.width >= WIDE.width
        if (game == null) {
            WidgetFrame(openNexusAction(context)) {
                WidgetHeader("Continuar")
                Spacer(GlanceModifier.defaultWeight())
                EmptyMessage("Aún no has jugado", "Abre un juego en Nexus y aparecerá aquí.")
            }
            return
        }
        val play = playGameAction(context, game.id)
        Box(
            GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(ImageProvider(R.drawable.widget_background)),
        ) {
            if (hero != null) {
                Image(ImageProvider(hero), contentDescription = null, contentScale = ContentScale.Crop, modifier = GlanceModifier.fillMaxSize().cornerRadius(24.dp))
                Box(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_scrim))) {}
            }
            Row(GlanceModifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (wide) {
                    WidgetCover(cover, game.title, 70.dp, play)
                    Spacer(GlanceModifier.width(14.dp))
                }
                Column(GlanceModifier.defaultWeight().fillMaxSize()) {
                    WidgetHeader("Continuar")
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        game.title,
                        style = TextStyle(color = WidgetColors.Text, fontSize = if (wide) 18.sp else 15.sp, fontWeight = FontWeight.Bold),
                        maxLines = 2,
                    )
                    Text(
                        listOf(formatAgo(game.lastPlayedAt), game.totalPlayTimeMs.takeIf { it > 0 }?.let(::formatHours))
                            .filterNotNull().joinToString(" · "),
                        style = TextStyle(color = WidgetColors.Muted, fontSize = 11.sp),
                        maxLines = 1,
                    )
                    Spacer(GlanceModifier.height(10.dp))
                    PlayPill(onClick = play)
                }
            }
        }
    }

    companion object {
        val SMALL = DpSize(120.dp, 120.dp)
        val WIDE = DpSize(250.dp, 120.dp)
    }
}

class ContinueWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ContinueWidget()
}
