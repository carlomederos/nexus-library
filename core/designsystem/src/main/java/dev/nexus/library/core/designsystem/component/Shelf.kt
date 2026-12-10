package dev.nexus.library.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.model.Game

/** Fila horizontal de juegos con título (estilo “estante” de consola). */
@Composable
fun Shelf(
    title: String,
    games: List<Game>,
    onGameClick: (Game) -> Unit,
    modifier: Modifier = Modifier,
    onGameFocused: (Game) -> Unit = {},
) {
    Column(modifier = modifier) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = NexusColors.TextSecondary,
            modifier = Modifier.padding(start = 32.dp, bottom = 12.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(games, key = { it.id }) { game ->
                GameCard(game = game, onClick = { onGameClick(game) }, onFocused = onGameFocused)
            }
        }
    }
}
