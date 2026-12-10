package dev.nexus.library.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.model.Game

/** Fila horizontal de juegos (estilo “estante” de consola) con encabezado de neón y contador. */
@Composable
fun Shelf(
    title: String,
    games: List<Game>,
    onGameClick: (Game) -> Unit,
    modifier: Modifier = Modifier,
    onGameFocused: (Game) -> Unit = {},
    cardWidth: Dp = 140.dp,
) {
    Column(modifier = modifier) {
        SectionHeader(title, count = games.size, modifier = Modifier.padding(start = 32.dp, bottom = 6.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(cardWidth * 0.16f),
        ) {
            items(games, key = { it.id }) { game ->
                GameCard(
                    game = game,
                    onClick = { onGameClick(game) },
                    onFocused = onGameFocused,
                    width = cardWidth,
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

/** Encabezado de sección: barra de acento, título en mayúsculas y contador opcional. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, count: Int? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(4.dp)
                .height(18.dp)
                .background(Brush.verticalGradient(listOf(NexusColors.Glow, NexusColors.GlowCyan)), RoundedCornerShape(2.dp)),
        )
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = NexusColors.TextPrimary,
            modifier = Modifier.padding(start = 10.dp),
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = NexusColors.TextMuted,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}
