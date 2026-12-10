package dev.nexus.library.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.nexus.library.core.designsystem.component.GameCard
import dev.nexus.library.core.designsystem.component.PlatformBadge
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import dev.nexus.library.ui.common.CollectMessages
import dev.nexus.library.ui.common.formatPlayTime
import dev.nexus.library.ui.common.relativeTimeEs

@Composable
fun GameDetailScreen(
    onBack: () -> Unit,
    viewModel: GameDetailViewModel = hiltViewModel(),
) {
    val game by viewModel.game.collectAsStateWithLifecycle()
    CollectMessages(viewModel.messages)
    val current = game ?: return

    Box(Modifier.fillMaxSize()) {
        Backdrop(current)
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth > 640.dp
            // Teléfono en horizontal: carátula más chica para que JUGAR quepa sin desplazarse.
            val short = maxHeight < 480.dp
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp, vertical = 16.dp),
            ) {
                TextButton(onClick = onBack) {
                    Text("‹  Volver", color = NexusColors.TextSecondary, style = MaterialTheme.typography.titleMedium)
                }
                if (wide) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (short) 32.dp else 40.dp),
                        verticalAlignment = if (short) Alignment.Top else Alignment.Bottom,
                    ) {
                        GameCard(game = current, onClick = viewModel::play, width = if (short) 140.dp else 220.dp, showTitle = false)
                        Info(current, viewModel, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        GameCard(game = current, onClick = viewModel::play, width = 180.dp, showTitle = false)
                        Info(current, viewModel, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/** Fondo: banner del juego (o su color) difuminado hacia el fondo de la app. */
@Composable
private fun Backdrop(game: Game) {
    val tint = game.dominantColor?.let(::Color) ?: NexusColors.Accent
    Box(Modifier.fillMaxSize()) {
        if (game.heroUrl != null) {
            AsyncImage(
                model = game.heroUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(420.dp),
            )
        } else {
            Box(
                Modifier.fillMaxWidth().height(420.dp)
                    .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.55f), Color.Transparent))),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to NexusColors.Background.copy(alpha = 0.25f),
                    0.45f to NexusColors.Background.copy(alpha = 0.85f),
                    1f to NexusColors.Background,
                ),
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Info(game: Game, viewModel: GameDetailViewModel, modifier: Modifier) {
    val playFocus = remember { FocusRequester() }
    // Con mando, el foco empieza en “Jugar”.
    LaunchedEffect(game.id) { runCatching { playFocus.requestFocus() } }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PlatformBadge(Platform.byId(game.platformId)?.name ?: game.platformId)
        if (game.logoUrl != null) {
            AsyncImage(
                model = game.logoUrl,
                contentDescription = game.title,
                modifier = Modifier.height(96.dp).widthIn(max = 420.dp),
            )
        }
        Text(
            game.title,
            style = if (game.logoUrl != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displayMedium,
            color = NexusColors.TextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(statsLine(game), style = MaterialTheme.typography.bodyLarge, color = NexusColors.TextSecondary)
        val emulator by viewModel.emulator.collectAsStateWithLifecycle()
        emulator?.let { EmulatorPicker(it, viewModel::chooseEmulator) }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = viewModel::play,
                colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
                contentPadding = PaddingValues(horizontal = 44.dp, vertical = 16.dp),
                modifier = Modifier.focusRequester(playFocus),
            ) { Text("JUGAR", style = MaterialTheme.typography.titleMedium) }

            DetailAction(if (game.isFavorite) "★ Favorito" else "☆ Favorito", viewModel::toggleFavorite)
            DetailAction(if (game.isHidden) "Mostrar" else "Ocultar", viewModel::toggleHidden)
            DetailAction("Buscar carátula", viewModel::searchArtwork)
        }
    }
}

@Composable
private fun EmulatorPicker(choice: EmulatorChoice, onChoose: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    if (choice.current == null) {
        Text(
            "⚠ No hay emulador instalado para este sistema. Instálalo desde Ajustes → Emuladores y ROMs.",
            style = MaterialTheme.typography.bodyMedium,
            color = NexusColors.Warning,
        )
        return
    }
    Box {
        TextButton(onClick = { open = true }, enabled = choice.installed.size > 1 || choice.isOverride) {
            Text(
                "Se abre con: ${choice.current.template.name}" + if (choice.installed.size > 1 || choice.isOverride) "  ▾" else "",
                style = MaterialTheme.typography.titleMedium,
                color = NexusColors.Glow,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choice.installed.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.template.name) },
                    onClick = { open = false; onChoose(option.template.id) },
                )
            }
            if (choice.isOverride) {
                DropdownMenuItem(
                    text = { Text("Usar el predeterminado del sistema") },
                    onClick = { open = false; onChoose(null) },
                )
            }
        }
    }
}

@Composable
private fun DetailAction(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        Text(label, color = NexusColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
    }
}

private fun statsLine(game: Game): String {
    val last = game.lastPlayedAt?.let { "Jugado " + relativeTimeEs(it, System.currentTimeMillis()) } ?: "Nunca jugado"
    val total = formatPlayTime(game.totalPlayTimeMs)
    return if (total != null) "$last · $total en total" else last
}
