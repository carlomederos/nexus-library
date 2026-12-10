package dev.nexus.library.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.nexus.library.core.designsystem.component.NexusBackground
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.input.LocalShellCommands
import dev.nexus.library.input.ShellCommand
import dev.nexus.library.ui.addapp.AddAppScreen
import dev.nexus.library.ui.apps.AllAppsScreen
import dev.nexus.library.ui.stats.StatsScreen
import dev.nexus.library.ui.booster.BoosterScreen
import dev.nexus.library.ui.detail.GameDetailScreen
import dev.nexus.library.ui.emulators.EmulatorsScreen
import dev.nexus.library.ui.home.HomeScreen
import dev.nexus.library.ui.library.LibraryScreen
import dev.nexus.library.ui.settings.SettingsScreen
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

/** Estructura principal: fondo ambiental + barra de pestañas (solo en pantallas principales) + contenido. */
@Composable
fun NexusAppShell(viewModel: ShellViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    var accent by remember { mutableStateOf(NexusColors.Accent) }
    val launcherMode by viewModel.launcherMode.collectAsStateWithLifecycle()
    val tabs = remember(launcherMode) { tabsFor(launcherMode) }
    val currentTab = backStack?.destination.tabIndex(tabs)
    var searchPending by remember { mutableStateOf(false) }

    fun goTo(route: Any) = navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    // Botones del mando (L1/R1, Y, START) y el botón Inicio en modo launcher.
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
            }
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    val openGame: (String) -> Unit = { id -> navController.navigate(GameDetailRoute(id)) }

    NexusBackground(accent = accent) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        ) {
            if (currentTab >= 0) {
                Row(
                    modifier = Modifier
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 32.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "NEXUS",
                        style = MaterialTheme.typography.titleLarge,
                        color = NexusColors.Glow,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                    tabs.forEachIndexed { i, tab ->
                        TabChip(tab.label, selected = i == currentTab) { goTo(tab.route) }
                    }
                }
            }
            NavHost(navController = navController, startDestination = HomeRoute, modifier = Modifier.weight(1f)) {
                composable<HomeRoute> {
                    HomeScreen(onAccentChange = { accent = it }, onOpenGame = openGame)
                }
                composable<LibraryRoute> {
                    LibraryScreen(
                        onOpenGame = openGame,
                        onAddApp = { navController.navigate(AddAppRoute) },
                        focusSearch = searchPending,
                        onSearchFocused = { searchPending = false },
                    )
                }
                composable<StatsRoute> { StatsScreen(onOpenGame = openGame) }
                composable<AppsRoute> { AllAppsScreen() }
                composable<BoosterRoute> { BoosterScreen() }
                composable<SettingsRoute> { SettingsScreen(onOpenEmulators = { navController.navigate(EmulatorsRoute) }) }
                composable<GameDetailRoute> {
                    GameDetailScreen(onBack = { navController.popBackStack() })
                }
                composable<EmulatorsRoute> {
                    EmulatorsScreen(onBack = { navController.popBackStack() })
                }
                composable<AddAppRoute> {
                    AddAppScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // La fila de pestañas se desplaza para que la activa (p. ej. tras L1/R1) siempre se vea.
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(selected) { if (selected) bringIntoView.bringIntoView() }
    Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = if (selected) NexusColors.Void else NexusColors.TextSecondary,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .bringIntoViewRequester(bringIntoView)
            .clip(RoundedCornerShape(50))
            .background(
                when {
                    selected -> NexusColors.TextPrimary
                    focused -> NexusColors.SurfaceHigh
                    else -> Color.Transparent
                },
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    )
}
