package dev.nexus.library.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.nexus.library.core.designsystem.component.NexusBackground
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.ui.home.HomeScreen
import dev.nexus.library.ui.library.LibraryScreen
import dev.nexus.library.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable data object HomeRoute
@Serializable data object LibraryRoute
@Serializable data object SettingsRoute

private data class TopTab(val label: String, val route: Any, val routeClass: KClass<*>)

private val tabs = listOf(
    TopTab("Inicio", HomeRoute, HomeRoute::class),
    TopTab("Biblioteca", LibraryRoute, LibraryRoute::class),
    TopTab("Ajustes", SettingsRoute, SettingsRoute::class),
)

/** Estructura principal: fondo ambiental + barra superior de pestañas + contenido. */
@Composable
fun NexusAppShell() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    var accent by remember { mutableStateOf(NexusColors.Accent) }

    NexusBackground(accent = accent) {
        Column(Modifier.safeDrawingPadding()) {
            Row(
                modifier = Modifier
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
                tabs.forEach { tab ->
                    val selected = backStack?.destination?.hasRoute(tab.routeClass) == true
                    TabChip(tab.label, selected) {
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            }
            NavHost(navController = navController, startDestination = HomeRoute) {
                composable<HomeRoute> {
                    HomeScreen(onAccentChange = { accent = it })
                }
                composable<LibraryRoute> { LibraryScreen() }
                composable<SettingsRoute> { SettingsScreen() }
            }
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = if (selected) NexusColors.Void else NexusColors.TextSecondary,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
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
