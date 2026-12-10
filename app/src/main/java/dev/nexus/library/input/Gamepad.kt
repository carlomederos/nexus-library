package dev.nexus.library.input

import android.view.KeyEvent
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Acciones globales que no son “mover el foco” ni “aceptar”: las reparte el shell. */
enum class ShellCommand { PREV_TAB, NEXT_TAB, SEARCH, GO_HOME }

val LocalShellCommands = staticCompositionLocalOf<Flow<ShellCommand>> { emptyFlow() }

/**
 * Traducción de botones de mando:
 * A → aceptar (DPAD_CENTER), B → atrás, L1/R1 → pestañas, Y → buscar, START/MENU → inicio.
 * El D-pad y el stick ya mueven el foco de Compose sin ayuda.
 */
object Gamepad {
    sealed interface Mapping {
        data class Remap(val keyCode: Int) : Mapping
        data object Back : Mapping
        data class Command(val command: ShellCommand) : Mapping
    }

    fun map(keyCode: Int): Mapping? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> Mapping.Remap(KeyEvent.KEYCODE_DPAD_CENTER)
        KeyEvent.KEYCODE_BUTTON_B -> Mapping.Back
        KeyEvent.KEYCODE_BUTTON_L1 -> Mapping.Command(ShellCommand.PREV_TAB)
        KeyEvent.KEYCODE_BUTTON_R1 -> Mapping.Command(ShellCommand.NEXT_TAB)
        KeyEvent.KEYCODE_BUTTON_Y -> Mapping.Command(ShellCommand.SEARCH)
        KeyEvent.KEYCODE_BUTTON_START -> Mapping.Command(ShellCommand.GO_HOME)
        else -> null
    }
}
