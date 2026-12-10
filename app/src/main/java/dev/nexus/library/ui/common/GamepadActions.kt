package dev.nexus.library.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import dev.nexus.library.input.LocalShellCommands
import dev.nexus.library.input.ShellCommand

/** Ejecuta [action] cuando se pulsa X en el mando mientras esta pantalla está visible. */
@Composable
fun OnFavoriteButton(action: () -> Unit) {
    val commands = LocalShellCommands.current
    val current = rememberUpdatedState(action)
    LaunchedEffect(commands) {
        commands.collect { if (it == ShellCommand.FAVORITE) current.value() }
    }
}

/** L2/R2 del mando: achicar o agrandar las carátulas de esta pantalla. */
@Composable
fun OnCoverSizeButtons(onChange: (bigger: Boolean) -> Unit) {
    val commands = LocalShellCommands.current
    val current = rememberUpdatedState(onChange)
    LaunchedEffect(commands) {
        commands.collect {
            when (it) {
                ShellCommand.SMALLER_COVERS -> current.value(false)
                ShellCommand.BIGGER_COVERS -> current.value(true)
                else -> Unit
            }
        }
    }
}
