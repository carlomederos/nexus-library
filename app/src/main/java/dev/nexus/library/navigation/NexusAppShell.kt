package dev.nexus.library.navigation

import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import dev.nexus.library.R
import dev.nexus.library.booster.TrackInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import dev.nexus.library.ui.common.CustomBackdrop
import dev.nexus.library.core.model.BackgroundMode
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.focus.focusProperties
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.nexus.library.core.designsystem.component.LocalGamepadActive
import dev.nexus.library.core.designsystem.component.NexusBackground
import dev.nexus.library.core.designsystem.component.PadButton
import dev.nexus.library.core.designsystem.component.PadGlyph
import dev.nexus.library.core.designsystem.component.PadHint
import dev.nexus.library.core.designsystem.component.PadHintBar
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.input.LocalShellCommands
import dev.nexus.library.input.ShellCommand
import dev.nexus.library.ui.addapp.AddAppScreen
import dev.nexus.library.ui.apps.AllAppsScreen
import dev.nexus.library.ui.booster.BoosterScreen
import dev.nexus.library.ui.detail.GameDetailScreen
import dev.nexus.library.ui.emulators.EmulatorsScreen
import dev.nexus.library.ui.home.HomeScreen
import dev.nexus.library.ui.library.LibraryScreen
import dev.nexus.library.ui.settings.SettingsScreen
import dev.nexus.library.ui.stats.StatsScreen
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable data object HomeRoute
@Serializable data object LibraryRoute
@Serializable data object SettingsRoute
@Serializable data object BoosterRoute
@Serializable data class GameDetailRoute(val gameId: String)
@Serializable data object AddAppRoute
@Serializable data object EmulatorsRoute
@Serializable data object StatsRoute
@Serializable data object AppsRoute

private data class TopTab(val label: String, val route: Any, val routeClass: KClass<*>)

private fun tabsFor(launcherMode: Boolean) = buildList {
    add(TopTab("Inicio", HomeRoute, HomeRoute::class))
    add(TopTab("Biblioteca", LibraryRoute, LibraryRoute::class))
    add(TopTab("Actividad", StatsRoute, StatsRoute::class))
    add(TopTab("Booster", BoosterRoute, BoosterRoute::class))
    if (launcherMode) add(TopTab("Apps", AppsRoute, AppsRoute::class))
    add(TopTab("Ajustes", SettingsRoute, SettingsRoute::class))
}

private fun NavDestination?.tabIndex(tabs: List<TopTab>) =
    if (this == null) -1 else tabs.indexOfFirst { hasRoute(it.routeClass) }

/** Estructura principal: fondo animado + barra superior (solo en pestañas) + contenido + ayuda del mando. */
@Composable
fun NexusAppShell(viewModel: ShellViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    var accent by remember { mutableStateOf(NexusColors.Accent) }
    val launcherMode by viewModel.launcherMode.collectAsStateWithLifecycle()
    val background by viewModel.background.collectAsStateWithLifecycle()
    val tabs = remember(launcherMode) { tabsFor(launcherMode) }
    val currentTab = backStack?.destination.tabIndex(tabs)
    var searchPending by remember { mutableStateOf(false) }
    // Sistema elegido en Inicio: Biblioteca abre con ese filtro.
    var platformPending by remember { mutableStateOf<String?>(null) }

    fun goTo(route: Any) = navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    // Botones del mando (L1/R1, Y, START) y el botón Inicio en modo launcher. X (favorito) lo atiende cada pantalla.
    val commands = LocalShellCommands.current
    LaunchedEffect(commands, tabs) {
        commands.collect { command ->
            val index = navController.currentBackStackEntry?.destination.tabIndex(tabs)
            when (command) {
                // Dan la vuelta: RB en la última pestaña lleva a Inicio y LB en Inicio lleva a la última.
                ShellCommand.PREV_TAB -> if (index >= 0) goTo(tabs[if (index == 0) tabs.lastIndex else index - 1].route)
                ShellCommand.NEXT_TAB -> if (index >= 0) goTo(tabs[if (index == tabs.lastIndex) 0 else index + 1].route)
                ShellCommand.SEARCH -> { goTo(LibraryRoute); searchPending = true }
                ShellCommand.GO_HOME -> {
                    navController.popBackStack(HomeRoute, inclusive = false)
                    goTo(HomeRoute)
                }
                ShellCommand.FAVORITE, ShellCommand.SMALLER_COVERS, ShellCommand.BIGGER_COVERS,
                ShellCommand.CAROUSEL_PREV, ShellCommand.CAROUSEL_NEXT -> Unit
                ShellCommand.MUSIC_TOGGLE -> viewModel.musicPlayPause()
            }
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    val openGame: (String) -> Unit = { id -> navController.navigate(GameDetailRoute(id)) }

    NexusBackground(accent = accent, animated = background.effectiveMode == BackgroundMode.ANIMATED) {
        CustomBackdrop(background)
        // El hueco de la cámara se respeta en cada pantalla (no aquí) para que el fondo del detalle llegue al borde.
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = currentTab >= 0,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                val musicPlaying by viewModel.musicPlaying.collectAsStateWithLifecycle()
                val musicTrack by viewModel.musicTrack.collectAsStateWithLifecycle()
                val musicActions = remember(viewModel) {
                    MusicActions(
                        playPause = viewModel::musicPlayPause,
                        next = viewModel::musicNext,
                        previous = viewModel::musicPrevious,
                    )
                }
                TopBar(
                    tabs,
                    currentTab,
                    onSelect = { goTo(tabs[it].route) },
                    musicPlaying = musicPlaying,
                    musicTrack = musicTrack,
                    musicActions = musicActions,
                )
            }
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = Modifier.weight(1f),
                enterTransition = { enter(tabs) },
                exitTransition = { exit(tabs) },
                popEnterTransition = {
                    if (initialState.destination.tabIndex(tabs) >= 0) enter(tabs)
                    else fadeIn(tween(NAV_MS)) + scaleIn(tween(NAV_MS, easing = TabEasing), initialScale = 1.04f)
                },
                popExitTransition = {
                    if (initialState.destination.tabIndex(tabs) >= 0) exit(tabs)
                    else fadeOut(tween(NAV_MS / 2)) + scaleOut(tween(NAV_MS, easing = TabEasing), targetScale = 0.94f)
                },
            ) {
                composable<HomeRoute> {
                    Inset {
                        HomeScreen(
                            onAccentChange = { accent = it },
                            onOpenGame = openGame,
                            onOpenSystem = { platformPending = it; goTo(LibraryRoute) },
                        )
                    }
                }
                composable<LibraryRoute> {
                    Inset {
                    LibraryScreen(
                        onOpenGame = openGame,
                        onAddApp = { navController.navigate(AddAppRoute) },
                        onAccentChange = { accent = it },
                        focusSearch = searchPending,
                        onSearchFocused = { searchPending = false },
                        selectPlatform = platformPending,
                        onPlatformSelected = { platformPending = null },
                    )
                    }
                }
                composable<StatsRoute> { Inset { StatsScreen(onOpenGame = openGame) } }
                composable<AppsRoute> { Inset { AllAppsScreen() } }
                composable<BoosterRoute> { Inset { BoosterScreen() } }
                composable<SettingsRoute> { Inset { SettingsScreen(onOpenEmulators = { navController.navigate(EmulatorsRoute) }) } }
                composable<GameDetailRoute> {
                    GameDetailScreen(onBack = { navController.popBackStack() })
                }
                composable<EmulatorsRoute> {
                    Inset { EmulatorsScreen(onBack = { navController.popBackStack() }) }
                }
                composable<AddAppRoute> {
                    Inset { AddAppScreen(onBack = { navController.popBackStack() }) }
                }
            }
        }
        PadHintBar(hintsFor(backStack?.destination, isTab = currentTab >= 0), Modifier.align(Alignment.BottomCenter))
    }
}

private const val NAV_MS = 320
private const val TAB_MS = 420

/**
 * Contenedor de cada pantalla. La app ocupa toda la pantalla, también junto a la cámara frontal: las pantallas
 * ya tienen sus márgenes laterales, así que el agujero de la cámara no tapa nada importante.
 */
@Composable
private fun Inset(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize()) { content() }

/** Entre pestañas la pantalla se desliza hacia el lado de la nueva; al abrir un juego, se acerca. */
private val TabEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Entre pestañas: la nueva entra deslizándose desde el lado hacia el que vas, con un leve zoom y un fundido
 * que empieza cuando la anterior ya se fue (sin que se encimen). Al abrir una ficha: zoom hacia dentro.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(tabs: List<TopTab>): EnterTransition {
    val from = initialState.destination.tabIndex(tabs)
    val to = targetState.destination.tabIndex(tabs)
    return if (from >= 0 && to >= 0) {
        val forward = to > from
        fadeIn(tween(TAB_MS - 90, delayMillis = 90, easing = LinearOutSlowInEasing)) +
            slideInHorizontally(tween(TAB_MS, easing = TabEasing)) { w -> if (forward) w / 6 else -w / 6 } +
            scaleIn(tween(TAB_MS, easing = TabEasing), initialScale = 0.97f)
    } else {
        fadeIn(tween(NAV_MS)) + scaleIn(tween(NAV_MS, easing = TabEasing), initialScale = 0.94f)
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(tabs: List<TopTab>): ExitTransition {
    val from = initialState.destination.tabIndex(tabs)
    val to = targetState.destination.tabIndex(tabs)
    return if (from >= 0 && to >= 0) {
        val forward = to > from
        fadeOut(tween(120, easing = FastOutLinearInEasing)) +
            slideOutHorizontally(tween(TAB_MS, easing = TabEasing)) { w -> if (forward) -w / 10 else w / 10 } +
            scaleOut(tween(TAB_MS, easing = TabEasing), targetScale = 0.97f)
    } else {
        fadeOut(tween(NAV_MS / 2)) + scaleOut(tween(NAV_MS, easing = TabEasing), targetScale = 1.04f)
    }
}

private fun hintsFor(destination: NavDestination?, isTab: Boolean): List<PadHint> = when {
    destination == null -> emptyList()
    destination.hasRoute(HomeRoute::class) -> listOf(
        PadHint(PadButton.A, "Abrir"),
        PadHint(PadButton.X, "Favorito"),
        PadHint(PadButton.RS, "Carrusel / desplazar"),
        PadHint(PadButton.L2, "Tamaño", also = PadButton.R2),
    )
    destination.hasRoute(LibraryRoute::class) -> listOf(
        PadHint(PadButton.A, "Abrir"),
        PadHint(PadButton.X, "Favorito"),
        PadHint(PadButton.Y, "Buscar"),
        PadHint(PadButton.L2, "Tamaño", also = PadButton.R2),
    )
    destination.hasRoute(GameDetailRoute::class) -> listOf(
        PadHint(PadButton.A, "Aceptar"),
        PadHint(PadButton.X, "Favorito"),
        PadHint(PadButton.B, "Atrás"),
    )
    isTab -> listOf(
        PadHint(PadButton.A, "Aceptar"),
        PadHint(PadButton.Y, "Buscar"),
    )
    else -> listOf(PadHint(PadButton.A, "Aceptar"), PadHint(PadButton.B, "Atrás"))
}

@Composable
private fun TopBar(
    tabs: List<TopTab>,
    currentTab: Int,
    onSelect: (Int) -> Unit,
    musicPlaying: Boolean,
    musicTrack: TrackInfo?,
    musicActions: MusicActions,
    modifier: Modifier = Modifier,
) {
    val gamepad = LocalGamepadActive.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
    // Teléfono en horizontal: logo corto y datos más juntos para que quepan todas las pestañas.
    val compact = maxWidth < 1000.dp
    val side = if (compact) 20.dp else 32.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = side, end = side, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexusLogo(compact, Modifier.padding(end = if (compact) 14.dp else 20.dp))
        // LB/RB van pegados a las pestañas y en tamaño pequeño para no quitarles espacio.
        val glyph = if (compact) 18.dp else 22.dp
        if (gamepad) PadGlyph(PadButton.L1, Modifier.padding(end = 4.dp), size = glyph)
        TabStrip(tabs, currentTab, onSelect, compact, Modifier.weight(1f))
        if (gamepad) PadGlyph(PadButton.R1, Modifier.padding(start = 4.dp, end = if (compact) 10.dp else 14.dp), size = glyph)
        MusicChip(musicPlaying, musicTrack, compact, musicActions)
        StatusHud(compact)
    }
    }
}

/** Logo de Nexus (el estante que forma la N); en pantallas anchas, con el nombre al lado. */
@Composable
private fun NexusLogo(compact: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.ic_nexus_mark),
            contentDescription = "Nexus Library",
            modifier = Modifier.size(if (compact) 30.dp else 34.dp),
        )
        if (!compact) {
            Text(
                "NEXUS",
                style = MaterialTheme.typography.titleLarge.copy(
                    brush = Brush.horizontalGradient(listOf(NexusColors.Glow, NexusColors.GlowCyan)),
                    fontWeight = FontWeight.Black,
                    letterSpacing = 4.sp,
                ),
                maxLines = 1,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}

/** Pestañas con un subrayado de neón que se desliza hasta la elegida. */
@Composable
private fun TabStrip(tabs: List<TopTab>, currentTab: Int, onSelect: (Int) -> Unit, compact: Boolean, modifier: Modifier) {
    val density = LocalDensity.current
    val bounds = remember { mutableStateMapOf<Int, Pair<Dp, Dp>>() }
    val target = bounds[currentTab]
    val indicatorX by animateDpAsState(target?.first ?: 0.dp, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "tabX")
    val indicatorW by animateDpAsState(target?.second ?: 0.dp, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "tabW")

    Box(modifier.horizontalScroll(rememberScrollState())) {
        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 4.dp)) {
            tabs.forEachIndexed { i, tab ->
                TabItem(
                    label = tab.label,
                    selected = i == currentTab,
                    onClick = { onSelect(i) },
                    compact = compact,
                    modifier = Modifier
                        .onPlaced { c ->
                            with(density) { bounds[i] = c.positionInParent().x.toDp() to c.size.width.toDp() }
                        },
                )
            }
        }
        if (target != null) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = indicatorX + 14.dp)
                    .width((indicatorW - 28.dp).coerceAtLeast(0.dp))
                    .height(3.dp)
                    .shadow(8.dp, RoundedCornerShape(2.dp), ambientColor = NexusColors.Glow, spotColor = NexusColors.Glow)
                    .background(Brush.horizontalGradient(listOf(NexusColors.Glow, NexusColors.GlowCyan)), RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun TabItem(label: String, selected: Boolean, onClick: () -> Unit, compact: Boolean, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // La fila de pestañas se desplaza para que la activa (p. ej. tras L1/R1) siempre se vea.
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(selected) { if (selected) bringIntoView.bringIntoView() }
    val color by animateColorAsState(
        when {
            selected -> NexusColors.TextPrimary
            focused -> NexusColors.Glow
            else -> NexusColors.TextSecondary
        },
        label = "tabColor",
    )
    Text(
        text = label,
        style = (if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
            .copy(fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold),
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .bringIntoViewRequester(bringIntoView)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) NexusColors.SurfaceHigh.copy(alpha = 0.8f) else Color.Transparent)
            .then(if (focused) Modifier.border(1.dp, NexusColors.Glow.copy(alpha = 0.6f), RoundedCornerShape(10.dp)) else Modifier)
            // Con mando las pestañas se cambian con LB/RB (L1/R1): el foco nunca se queda en ellas.
            .focusProperties { canFocus = false }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = if (compact) 9.dp else 14.dp, vertical = 10.dp),
    )
}
