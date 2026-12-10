package dev.nexus.library.ui.stats

import dev.nexus.library.ui.common.RightStickScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.nexus.library.core.designsystem.image.AppIcon
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.ui.common.formatPlayTime

@Composable
fun StatsScreen(onOpenGame: (String) -> Unit, viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val scroll = rememberScrollState()
    RightStickScroll(scroll)
    Column(
        Modifier
            .verticalScroll(scroll)
            .padding(horizontal = 32.dp, vertical = 8.dp)
            .widthIn(max = 760.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state.isEmpty) {
            Card {
                Text("Aún no hay partidas registradas", style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
                Text(
                    "Abre un juego con JUGAR y tu tiempo aparecerá aquí. Con el permiso “Acceso a uso de apps” (pestaña Booster) el conteo es exacto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexusColors.TextSecondary,
                )
            }
            return@Column
        }

        Card {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Total", shortTime(state.totalMs))
                Stat("Esta semana", shortTime(state.weekMs))
                Stat("Partidas", state.weekSessions.toString())
                Stat("Juegos", state.gamesPlayed.toString())
            }
        }

        Card {
            Title("Últimos 7 días")
            val max = state.days.maxOf { it.ms }.coerceAtLeast(1)
            Row(
                Modifier.fillMaxWidth().height(140.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                state.days.forEach { day ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight((day.ms.toFloat() / max).coerceIn(0.03f, 1f) * 0.8f)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (day.isToday) NexusColors.Glow else NexusColors.Accent.copy(alpha = 0.7f)),
                        )
                        Text(
                            day.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (day.isToday) NexusColors.TextPrimary else NexusColors.TextMuted,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }

        if (state.topGames.isNotEmpty()) {
            Card {
                Title("Más jugados")
                val max = state.topGames.first().ms.coerceAtLeast(1)
                state.topGames.forEach { ranked ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenGame(ranked.game.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val pkg = ranked.game.packageName
                        if (pkg != null) {
                            AsyncImage(model = AppIcon(pkg), contentDescription = null, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)))
                        } else {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(NexusColors.SurfaceHigh))
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(ranked.game.title, style = MaterialTheme.typography.bodyLarge, color = NexusColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Bar(ranked.ms.toFloat() / max)
                        }
                        Text(shortTime(ranked.ms), style = MaterialTheme.typography.bodyMedium, color = NexusColors.TextSecondary)
                    }
                }
            }
        }

        if (state.platforms.size > 1) {
            Card {
                Title("Por sistema")
                val max = state.platforms.first().ms.coerceAtLeast(1)
                state.platforms.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(p.name, style = MaterialTheme.typography.bodyLarge, color = NexusColors.TextPrimary)
                            Bar(p.ms.toFloat() / max)
                        }
                        Text(shortTime(p.ms), style = MaterialTheme.typography.bodyMedium, color = NexusColors.TextSecondary)
                    }
                }
            }
        }
    }
}

private fun shortTime(ms: Long): String = formatPlayTime(ms) ?: if (ms > 0) "<1 min" else "0 min"

@Composable
private fun Bar(fraction: Float) {
    Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(NexusColors.SurfaceHigh)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().background(NexusColors.Glow))
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(NexusColors.Surface.copy(alpha = 0.75f))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = NexusColors.TextMuted, maxLines = 1, softWrap = false)
        Text(value, style = MaterialTheme.typography.titleLarge, color = NexusColors.TextPrimary)
    }
}
