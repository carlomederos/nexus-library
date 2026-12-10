package dev.nexus.library.ui.home

import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.focusable
import dev.nexus.library.core.designsystem.component.LocalGamepadActive
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import dev.nexus.library.input.ShellCommand
import dev.nexus.library.input.LocalShellCommands
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.blur
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import dev.nexus.library.core.designsystem.component.NexusButton
import dev.nexus.library.core.designsystem.component.NexusButtonStyle
import dev.nexus.library.core.designsystem.component.PlatformBadge
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.Platform
import dev.nexus.library.ui.common.formatPlayTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private val PageShape = RoundedCornerShape(22.dp)
private const val AUTO_ADVANCE_MS = 7_000L

/**
 * Carrusel de destacados: la tarjeta central es grande y las vecinas asoman a los lados, más pequeñas.
 * Avanza solo cada pocos segundos hasta que el usuario lo toca o le pone el foco con el mando.
 */
@Composable
fun FeaturedCarousel(
    games: List<Game>,
    height: Dp,
    compact: Boolean,
    onOpen: (Game) -> Unit,
    onPlay: (Game) -> Unit,
    onCurrentChange: (Game) -> Unit,
    modifier: Modifier = Modifier,
    onFocusEnter: () -> Unit = {},
) {
    // Carrusel circular: hay muchísimas páginas “virtuales” que repiten la lista; se empieza a la mitad, así que
    // después del último juego sigue el primero (y antes del primero, el último) con la misma animación.
    val count = games.size
    val loop = count > 1
    val virtualPages = if (loop) count * LOOP_LAPS else count
    val startPage = if (loop) (virtualPages / 2).let { it - it % count } else 0
    fun real(page: Int) = if (count == 0) 0 else page.mod(count)
    val pager = rememberPagerState(initialPage = startPage) { virtualPages }
    // Con mando, todo el carrusel es UN solo punto de foco: así nunca se pierde al cambiar de juego.
    // ← → mueven entre Jugar, Detalles y el juego anterior/siguiente; A activa el botón marcado.
    val carouselFocus = remember { FocusRequester() }
    var selectedButton by remember { mutableIntStateOf(0) } // 0 = Jugar, 1 = Detalles
    val scope = rememberCoroutineScope()
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    var focusInside by remember { mutableStateOf(false) }
    var userTouched by remember { mutableStateOf(false) }
    if (dragged) userTouched = true
    val currentChange by rememberUpdatedState(onCurrentChange)

    LaunchedEffect(pager, games) {
        snapshotFlow { pager.currentPage }.collect { games.getOrNull(real(it))?.let(currentChange) }
    }
    fun goTo(target: Int) {
        if (target !in 0 until virtualPages) return
        userTouched = true
        selectedButton = 0
        scope.launch { pager.animateScrollToPage(target, animationSpec = tween(420)) }
    }
    // Palanca derecha: cambiar de juego directamente, esté donde esté el foco.
    val commands = LocalShellCommands.current
    LaunchedEffect(commands, pager, games) {
        commands.collect { command ->
            when (command) {
                ShellCommand.CAROUSEL_NEXT -> goTo(pager.targetPage + 1)
                ShellCommand.CAROUSEL_PREV -> goTo(pager.targetPage - 1)
                else -> Unit
            }
        }
    }
    // Al empezar a usar el mando (o al abrir Inicio con él), el foco arranca en el carrusel.
    val gamepad = LocalGamepadActive.current
    LaunchedEffect(gamepad) {
        if (gamepad && !focusInside) {
            withFrameNanos { }
            runCatching { carouselFocus.requestFocus() }
        }
    }
    LaunchedEffect(pager, focusInside, userTouched, games.size) {
        if (focusInside || userTouched || games.size < 2) return@LaunchedEffect
        while (true) {
            delay(AUTO_ADVANCE_MS)
            if (pager.currentPage + 1 < virtualPages) pager.animateScrollToPage(pager.currentPage + 1, animationSpec = tween(750))
        }
    }
    val carouselKeys = Modifier.onPreviewKeyEvent { event ->
        val down = event.type == KeyEventType.KeyDown
        when (event.key) {
            Key.DirectionLeft -> {
                if (down) {
                    if (selectedButton == 1) selectedButton = 0 else goTo(pager.targetPage - 1)
                }
                true
            }
            Key.DirectionRight -> {
                if (down) {
                    if (selectedButton == 0) selectedButton = 1 else goTo(pager.targetPage + 1)
                }
                true
            }
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA -> {
                if (event.type == KeyEventType.KeyUp) {
                    games.getOrNull(real(pager.targetPage))?.let { if (selectedButton == 0) onPlay(it) else onOpen(it) }
                }
                true
            }
            else -> false
        }
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val pageWidth = (maxWidth * 0.66f).coerceAtMost(860.dp)
            val side = (maxWidth - pageWidth) / 2
            HorizontalPager(
                state = pager,
                pageSize = PageSize.Fixed(pageWidth),
                contentPadding = PaddingValues(horizontal = side),
                pageSpacing = 20.dp,
                beyondViewportPageCount = 1,
                snapPosition = SnapPosition.Center,
                key = { "${games[real(it)].id}#$it" },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .focusRequester(carouselFocus)
                    .onFocusChanged {
                        if (it.isFocused && !focusInside) {
                            selectedButton = 0
                            onFocusEnter()
                        }
                        focusInside = it.isFocused
                    }
                    .then(carouselKeys)
                    .focusable(),
            ) { page ->
                val game = games[real(page)]
                val distance = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                FeaturedPage(
                    game = game,
                    compact = compact,
                    current = page == pager.currentPage,
                    highlightedButton = if (focusInside && page == pager.targetPage) selectedButton else null,
                    onOpen = {
                        if (page == pager.currentPage) onOpen(game) else scope.launch { pager.animateScrollToPage(page) }
                    },
                    onPlay = { onPlay(game) },
                    modifier = Modifier.graphicsLayer {
                        val s = lerp(1f, 0.84f, distance)
                        scaleX = s
                        scaleY = s
                        alpha = lerp(1f, 0.45f, distance)
                    },
                )
            }
        }
        if (games.size > 1) {
            PageIndicator(
                count = games.size,
                current = real(pager.currentPage),
                onSelect = { i ->
                    scope.launch {
                        userTouched = true
                        pager.animateScrollToPage(pager.currentPage + (i - real(pager.currentPage)))
                    }
                },
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun FeaturedPage(
    game: Game,
    compact: Boolean,
    current: Boolean,
    highlightedButton: Int?,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = game.dominantColor?.let(::Color) ?: NexusColors.Accent
    val border by animateColorAsState(
        when {
            highlightedButton != null -> NexusColors.Glow.copy(alpha = 0.9f)
            current -> tint.copy(alpha = 0.55f)
            else -> Color.Transparent
        },
        label = "pageBorder",
    )
    Box(
        modifier
            .fillMaxSize()
            .shadow(if (current) 24.dp else 0.dp, PageShape, ambientColor = tint, spotColor = tint)
            .clip(PageShape)
            .background(NexusColors.Surface)
            // Tocar la tarjeta abre la ficha; con mando el foco va directo a los botones.
            .focusProperties { canFocus = false }
            .clickable(onClick = onOpen),
    ) {
        PageBackdrop(game, tint)
        // Velo para que el texto se lea sobre cualquier fondo.
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to NexusColors.Void.copy(alpha = 0.88f),
                    0.55f to NexusColors.Void.copy(alpha = 0.45f),
                    1f to NexusColors.Void.copy(alpha = 0.05f),
                ),
            ),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to NexusColors.Void.copy(alpha = 0.75f))))
        Box(Modifier.fillMaxSize().border(1.5.dp, border, PageShape))

        // Estilo consola: la carátula de pie a la izquierda, la información a su lado y el arte grande de fondo.
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 18.dp else 26.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = if (compact) 18.dp else 24.dp),
        ) {
            CoverTile(game, tint, Modifier.fillMaxHeight())
            Column(
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlatformBadge(Platform.byId(game.platformId)?.shortName ?: game.platformId.uppercase())
                    game.releaseYear?.let { PlatformBadge(it.toString()) }
                    formatPlayTime(game.totalPlayTimeMs)?.let {
                        Text("$it jugadas", style = MaterialTheme.typography.labelMedium, color = NexusColors.TextSecondary, maxLines = 1)
                    }
                }
                if (game.logoUrl != null) {
                    AsyncImage(
                        model = game.logoUrl,
                        contentDescription = game.title,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier.height(if (compact) 44.dp else 68.dp).widthIn(max = 300.dp),
                    )
                } else {
                    Text(
                        game.title,
                        style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                        color = NexusColors.TextPrimary,
                        maxLines = if (compact) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                game.description?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexusColors.TextSecondary,
                        maxLines = if (compact) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 520.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 2.dp)) {
                    // El foco del mando lo lleva el carrusel entero; aquí solo se marca el botón elegido.
                    NexusButton(
                        "Jugar",
                        onClick = onPlay,
                        style = NexusButtonStyle.Primary,
                        leading = "▶",
                        highlighted = highlightedButton == 0,
                        modifier = Modifier.focusProperties { canFocus = false },
                    )
                    NexusButton(
                        "Detalles",
                        onClick = onOpen,
                        highlighted = highlightedButton == 1,
                        modifier = Modifier.focusProperties { canFocus = false },
                    )
                }
            }
        }
    }
}

/** Fondo: el banner (hero) del juego; si no hay, su carátula difuminada; si tampoco, su color. */
@Composable
private fun PageBackdrop(game: Game, tint: Color) {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(tint.copy(alpha = 0.55f), NexusColors.Surface, tint.copy(alpha = 0.25f)))))
    when {
        game.heroUrl != null -> AsyncImage(
            model = game.heroUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        game.coverUrl != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> AsyncImage(
            model = game.coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.7f,
            modifier = Modifier.fillMaxSize().blur(28.dp),
        )
    }
}

/** Carátula vertical pequeña (2:3), o una tarjeta con el sistema si aún no hay carátula. */
@Composable
private fun CoverTile(game: Game, tint: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .aspectRatio(2f / 3f)
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.9f), NexusColors.Surface)))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
    ) {
        if (game.coverUrl != null) {
            AsyncImage(
                model = game.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                Platform.byId(game.platformId)?.shortName ?: game.platformId.uppercase(),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                modifier = Modifier.align(Alignment.Center).clearAndSetSemantics { },
            )
        }
    }
}

@Composable
private fun PageIndicator(count: Int, current: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    // Con muchos juegos solo se ven 9 puntos alrededor del actual (los de las orillas más chiquitos) y un contador.
    val window = MAX_DOTS.coerceAtMost(count)
    val first = (current - window / 2).coerceIn(0, count - window)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        for (i in first until first + window) {
            key(i) {
                val selected = i == current
                val edge = count > MAX_DOTS && ((i == first && first > 0) || (i == first + window - 1 && i < count - 1))
                val width by animateDpAsState(if (selected) 30.dp else if (edge) 4.dp else 8.dp, tween(300), label = "dot")
                Box(
                    Modifier
                        .width(width)
                        .height(if (edge) 4.dp else 6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (selected) Brush.horizontalGradient(listOf(NexusColors.Glow, NexusColors.GlowCyan))
                            else Brush.horizontalGradient(listOf(NexusColors.Outline, NexusColors.Outline)),
                        )
                        .focusProperties { canFocus = false }
                        .clickable { onSelect(i) },
                )
            }
        }
        if (count > MAX_DOTS) {
            Text(
                "${current + 1} / $count",
                style = MaterialTheme.typography.labelSmall,
                color = NexusColors.TextMuted,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

private const val MAX_DOTS = 9

/** Vueltas virtuales del carrusel circular (en la práctica, no se llega al final). */
private const val LOOP_LAPS = 1_000
