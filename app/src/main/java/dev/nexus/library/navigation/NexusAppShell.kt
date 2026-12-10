package dev.nexus.library.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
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
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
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
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    val tabs = remember(launcherMode) { tabsFor(launcherMode) }
    val currentTab = backStack?.destination.tabIndex(tabs)
    var searchPending by remember { mutableStateOf(false) }
    val tabBarFocus = remember { FocusRequester() }
    var tabBarHasFocus by remember { mutableStateOf(false) }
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
                ShellCommand.PREV_TAB -> if (index > 0) goTo(tabs[index - 1].route)
                ShellCommand.NEXT_TAB -> if (index >= 0 && index < tabs.lastIndex) goTo(tabs[index + 1].route)
                ShellCommand.SEARCH -> { goTo(LibraryRoute); searchPending = true }
                ShellCommand.GO_HOME -> {
                    navController.popBackStack(HomeRoute, inclusive = false)
                    goTo(HomeRoute)
                }
                ShellCommand.FAVORITE, ShellCommand.SMALLER_COVERS, ShellCommand.BIGGER_COVERS -> Unit
            }
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    val openGame: (String) -> Unit = { id -> navController.navigate(GameDetailRoute(id)) }

    NexusBackground(accent = accent) {
        // El hueco de la cámara se respeta en cada pantalla (no aquí) para que el fondo del detalle llegue al borde.
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = currentTab >= 0,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                TopBar(
                    tabs,
                    currentTab,
                    onSelect = { goTo(tabs[it].route) },
                    selectedFocus = tabBarFocus,
                    modifier = Modifier
                        .cutoutPadding()
                        .onFocusChanged { tabBarHasFocus = it.hasFocus },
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
        // B del mando en una pestaña que no es Inicio: primero sube el foco a las pestañas (como en las consolas)
        // en lugar de saltar a Inicio de golpe. Un segundo B ya vuelve a Inicio. Va después del NavHost para
        // tener prioridad sobre su propio “atrás”.
        BackHandler(enabled = LocalGamepadActive.current && currentTab > 0 && !tabBarHasFocus) {
            runCatching { tabBarFocus.requestFocus() }
        }
        PadHintBar(hintsFor(backStack?.destination, isTab = currentTab >= 0), Modifier.align(Alignment.BottomCenter))
    }
}

private const val NAV_MS = 320
private const val TAB_MS = 420

private fun Modifier.cutoutPadding() = displayCutoutPadding()

/** Deja libre el hueco de la cámara en horizontal. */
@Composable
private fun Inset(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize().cutoutPadding()) { content() }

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
    destination.hasRoute(HomeRoute::class) || destination.hasRoute(LibraryRoute::class) -> listOf(
        PadHint(PadButton.A, "Abrir"),
        PadHint(PadButton.X, "Favorito"),
        PadHint(PadButton.Y, "Buscar"),
        PadHint(PadButton.L2, "Tamaño", also = PadButton.R2),
        PadHint(PadButton.L1, "Pestañas", also = PadButton.R1),
    )
    destination.hasRoute(GameDetailRoute::class) -> listOf(
        PadHint(PadButton.A, "Aceptar"),
        PadHint(PadButton.X, "Favorito"),
        PadHint(PadButton.B, "Atrás"),
    )
    isTab -> listOf(
        PadHint(PadButton.A, "Aceptar"),
        PadHint(PadButton.Y, "Buscar"),
        PadHint(PadButton.L1, "Pestañas", also = PadButton.R1),
    )
    else -> listOf(PadHint(PadButton.A, "Aceptar"), PadHint(PadButton.B, "Atrás"))
}

@Composable
private fun TopBar(
    tabs: List<TopTab>,
    currentTab: Int,
    onSelect: (Int) -> Unit,
    selectedFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val gamepad = LocalGamepadActive.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "NEXUS",
            style = MaterialTheme.typography.titleLarge.copy(
                brush = Brush.horizontalGradient(listOf(NexusColors.Glow, NexusColors.GlowCyan)),
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
            ),
            maxLines = 1,
            modifier = Modifier.padding(end = 20.dp),
        )
        if (gamepad) PadGlyph(PadButton.L1, Modifier.padding(end = 6.dp))
        TabStrip(tabs, currentTab, onSelect, selectedFocus, Modifier.weight(1f))
        if (gamepad) PadGlyph(PadButton.R1, Modifier.padding(start = 6.dp, end = 16.dp))
        StatusHud()
    }
}

/** Pestañas con un subrayado de neón que se desliza hasta la elegida. */
@Composable
private fun TabStrip(tabs: List<TopTab>, currentTab: Int, onSelect: (Int) -> Unit, selectedFocus: FocusRequester, modifier: Modifier) {
    val density = LocalDensity.current
    val bounds = remember { mutableStateMapOf<Int, Pair<Dp, Dp>>() }
    val target = bounds[currentTab]
    val indicatorX by animateDpAsState(target?.first ?: 0.dp, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "tabX")
    val indicatorW by animateDpAsState(target?.second ?: 0.dp, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "tabW")

    Box(modifier.horizontalScroll(rememberScrollState())) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            tabs.forEachIndexed { i, tab ->
                TabItem(
                    label = tab.label,
                    selected = i == currentTab,
                    onClick = { onSelect(i) },
                    modifier = Modifier
                        .onPlaced { c ->
                            with(density) { bounds[i] = c.positionInParent().x.toDp() to c.size.width.toDp() }
                        }
                        .then(if (i == currentTab) Modifier.focusRequester(selectedFocus) else Modifier),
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
private fun TabItem(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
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
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold),
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .bringIntoViewRequester(bringIntoView)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) NexusColors.SurfaceHigh.copy(alpha = 0.8f) else Color.Transparent)
            .then(if (focused) Modifier.border(1.dp, NexusColors.Glow.copy(alpha = 0.6f), RoundedCornerShape(10.dp)) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

/** Hora y batería: la app va a pantalla completa, así que las muestra ella misma. */
@Composable
private fun StatusHud() {
    val battery = rememberBattery()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        battery?.let { (level, charging) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BatteryIcon(level, charging)
                Text("$level%", style = MaterialTheme.typography.labelMedium, color = NexusColors.TextSecondary)
            }
        }
        Text(rememberClock(), style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
    }
}

@Composable
private fun BatteryIcon(level: Int, charging: Boolean) {
    val fill = when {
        charging -> NexusColors.Glow
        level <= 15 -> NexusColors.Danger
        else -> NexusColors.TextPrimary
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 24.dp, height = 12.dp)
                .border(1.5.dp, NexusColors.TextSecondary, RoundedCornerShape(3.dp))
                .padding(2.dp),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(level.coerceIn(0, 100) / 100f)
                    .background(fill, RoundedCornerShape(1.dp)),
            )
        }
        Box(Modifier.size(width = 2.dp, height = 5.dp).background(NexusColors.TextSecondary))
    }
}

@Composable
private fun rememberClock(): String {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000 - now % 60_000)
        }
    }
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    return remember(now, pattern) { SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now)) }
}

/** Nivel de batería (0–100) y si está cargando; null hasta la primera lectura. */
@Composable
private fun rememberBattery(): Pair<Int, Boolean>? {
    val context = LocalContext.current
    var state by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    DisposableEffect(context) {
        fun read(intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            if (level >= 0 && scale > 0) {
                state = (level * 100 / scale) to
                    (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = read(intent)
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )?.let(::read)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return state
}
