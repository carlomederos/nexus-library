package dev.nexus.library.ui.detail

import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.nexus.library.core.designsystem.component.GameCard
import dev.nexus.library.core.designsystem.component.NexusButton
import dev.nexus.library.core.designsystem.component.NexusButtonStyle
import dev.nexus.library.core.designsystem.component.NexusCutShape
import dev.nexus.library.core.designsystem.component.PadButton
import dev.nexus.library.core.designsystem.component.PlatformBadge
import dev.nexus.library.core.designsystem.component.SectionHeader
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import dev.nexus.library.ui.common.CollectMessages
import dev.nexus.library.ui.common.OnFavoriteButton
import dev.nexus.library.ui.common.formatPlayTime
import dev.nexus.library.ui.common.relativeTimeEs
import dev.nexus.library.ui.common.staggeredEntrance

@Composable
fun GameDetailScreen(
    onBack: () -> Unit,
    viewModel: GameDetailViewModel = hiltViewModel(),
) {
    val game by viewModel.game.collectAsStateWithLifecycle()
    CollectMessages(viewModel.messages)
    OnFavoriteButton(viewModel::toggleFavorite)
    val current = game ?: return

    Box(Modifier.fillMaxSize()) {
        Backdrop(current)
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth > 640.dp
            // Teléfono en horizontal: carátula más chica para que JUGAR quepa sin desplazarse.
            val short = maxHeight < 520.dp
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 32.dp, end = 32.dp, top = 12.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                NexusButton("Volver", onClick = onBack, leading = "‹", glyph = PadButton.B)
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(if (short) 32.dp else 44.dp)) {
                        AnimatedCover(current, if (short) 150.dp else 230.dp, viewModel::play)
                        Info(current, viewModel, short, Modifier.weight(1f))
                    }
                } else {
                    AnimatedCover(current, 180.dp, viewModel::play)
                    Info(current, viewModel, short, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** La carátula entra deslizándose desde la izquierda. */
@Composable
private fun AnimatedCover(game: Game, width: androidx.compose.ui.unit.Dp, onPlay: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
    GameCard(
        game = game,
        onClick = onPlay,
        width = width,
        showTitle = false,
        modifier = Modifier.graphicsLayer {
            alpha = progress.value
            translationX = (1f - progress.value) * -60f * density
            rotationY = (1f - progress.value) * 18f
        },
    )
}

/** Fondo: banner del juego (o su carátula difuminada, o su color) fundido con el fondo de la app. */
@Composable
private fun Backdrop(game: Game) {
    val tint = game.dominantColor?.let(::Color) ?: NexusColors.Accent
    Box(Modifier.fillMaxSize()) {
        when {
            game.heroUrl != null -> AsyncImage(
                model = game.heroUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(440.dp),
            )
            game.coverUrl != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> AsyncImage(
                model = game.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.55f,
                modifier = Modifier.fillMaxWidth().height(440.dp).blur(48.dp),
            )
            else -> Box(
                Modifier.fillMaxWidth().height(440.dp)
                    .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.6f), Color.Transparent))),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to NexusColors.Background.copy(alpha = 0.2f),
                    0.5f to NexusColors.Background.copy(alpha = 0.85f),
                    1f to NexusColors.Background,
                ),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to NexusColors.Void.copy(alpha = 0.7f), 0.6f to Color.Transparent),
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Info(game: Game, viewModel: GameDetailViewModel, short: Boolean, modifier: Modifier) {
    val playFocus = remember { FocusRequester() }
    // Con mando, el foco empieza en “Jugar”.
    LaunchedEffect(game.id) { runCatching { playFocus.requestFocus() } }
    val platform = Platform.byId(game.platformId)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.staggeredEntrance(0, true),
        ) {
            PlatformBadge(platform?.name ?: game.platformId)
            game.releaseYear?.let { PlatformBadge(it.toString()) }
            if (game.isFavorite) Text("★ Favorito", style = MaterialTheme.typography.labelMedium, color = NexusColors.PadY)
        }
        Column(Modifier.staggeredEntrance(1, true)) {
            if (game.logoUrl != null) {
                AsyncImage(
                    model = game.logoUrl,
                    contentDescription = game.title,
                    modifier = Modifier.height(if (short) 64.dp else 96.dp).widthIn(max = 420.dp),
                )
            } else {
                Text(
                    game.title,
                    style = if (short) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium,
                    color = NexusColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.staggeredEntrance(2, true).padding(vertical = 4.dp),
        ) {
            NexusButton(
                "Jugar",
                onClick = viewModel::play,
                style = NexusButtonStyle.Primary,
                glyph = PadButton.A,
                leading = "▶",
                large = !short,
                pulse = true,
                modifier = Modifier.focusRequester(playFocus),
            )
            NexusButton(
                "Favorito",
                onClick = viewModel::toggleFavorite,
                glyph = PadButton.X,
                leading = if (game.isFavorite) "★" else "☆",
                textColor = if (game.isFavorite) NexusColors.PadY else null,
                large = !short,
            )
            NexusButton(if (game.isHidden) "Mostrar" else "Ocultar", onClick = viewModel::toggleHidden, large = !short)
            NexusButton("Actualizar info", onClick = viewModel::refreshData, leading = "⟳", large = !short)
        }

        val emulator by viewModel.emulator.collectAsStateWithLifecycle()
        emulator?.let { EmulatorPicker(it, viewModel::chooseEmulator) }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.staggeredEntrance(3, true),
        ) {
            StatTile("Tiempo jugado", formatPlayTime(game.totalPlayTimeMs) ?: "—")
            StatTile("Última partida", game.lastPlayedAt?.let { relativeTimeEs(it, System.currentTimeMillis()) } ?: "Nunca")
            game.releaseYear?.let { StatTile("Lanzamiento", it.toString()) }
            StatTile("Sistema", platform?.shortName ?: game.platformId.uppercase())
        }

        game.description?.let { Description(it, game.infoSourceUrl, Modifier.staggeredEntrance(4, true)) }
    }
}

/** Resumen del juego: 4 líneas y “Leer más” para el resto; cita la fuente (Wikipedia, CC BY-SA). */
@Composable
private fun Description(text: String, sourceUrl: String?, modifier: Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    Column(modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader("Acerca del juego", modifier = Modifier.padding(top = 8.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = NexusColors.TextSecondary,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.animateContentSize(tween(300)),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            LinkText(if (expanded) "Leer menos ▴" else "Leer más ▾", NexusColors.Glow) { expanded = !expanded }
            if (sourceUrl != null) {
                LinkText("Fuente: Wikipedia (CC BY-SA)", NexusColors.TextMuted) {
                    runCatching { uriHandler.openUri(sourceUrl) }
                }
            }
        }
    }
}

@Composable
private fun LinkText(label: String, color: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = if (focused) NexusColors.TextPrimary else color,
        textDecoration = if (focused) TextDecoration.Underline else null,
        modifier = Modifier
            .background(if (focused) NexusColors.SurfaceHigh else Color.Transparent, NexusCutShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

/** Dato en formato “HUD”: etiqueta pequeña arriba y valor grande. */
@Composable
private fun StatTile(label: String, value: String) {
    Column(
        Modifier
            .background(NexusColors.Surface.copy(alpha = 0.75f), NexusCutShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = NexusColors.TextMuted)
        Text(value, style = MaterialTheme.typography.titleLarge, color = NexusColors.TextPrimary, maxLines = 1)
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
