package dev.nexus.library.widget

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.nexus.library.R

/** Marco común: fondo violeta de Nexus, esquinas redondeadas y relleno. */
@Composable
internal fun WidgetFrame(onClick: Action?, padding: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    var modifier = GlanceModifier.fillMaxSize()
        .background(ImageProvider(R.drawable.widget_background))
        .cornerRadius(24.dp)
    if (onClick != null) modifier = modifier.clickable(onClick)
    Column(modifier.padding(padding), content = content)
}

/** “● NEXUS · título” arriba de cada widget. */
@Composable
internal fun WidgetHeader(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.size(6.dp).cornerRadius(3.dp).background(WidgetColors.Glow)) {}
        Spacer(GlanceModifier.width(6.dp))
        Text(
            "NEXUS · ${title.uppercase()}",
            style = TextStyle(color = WidgetColors.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
}

/** Carátula 2:3 con esquinas redondeadas; sin imagen, degradado con las iniciales. */
@Composable
internal fun WidgetCover(bitmap: Bitmap?, title: String, width: Dp, onClick: Action? = null) {
    val height = width * 1.5f
    var modifier = GlanceModifier.size(width, height).cornerRadius(12.dp)
    if (onClick != null) modifier = modifier.clickable(onClick)
    Box(modifier.background(ImageProvider(R.drawable.widget_cover_placeholder)), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(ImageProvider(bitmap), contentDescription = title, contentScale = ContentScale.Crop, modifier = GlanceModifier.fillMaxSize())
        } else {
            Text(
                initials(title),
                style = TextStyle(color = WidgetColors.Text, fontSize = (width.value / 3).sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

internal fun initials(title: String): String =
    title.split(' ', ':', '-').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

@Composable
internal fun PlayPill(label: String = "▶  Jugar", onClick: Action) {
    Box(
        GlanceModifier
            .background(ImageProvider(R.drawable.widget_play_button))
            .cornerRadius(50.dp)
            .clickable(onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = TextStyle(color = WidgetColors.OnGlow, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

@Composable
internal fun EmptyMessage(title: String, body: String) {
    Text(title, style = TextStyle(color = WidgetColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 2)
    Spacer(GlanceModifier.size(4.dp))
    Text(body, style = TextStyle(color = WidgetColors.Muted, fontSize = 12.sp), maxLines = 3)
}
