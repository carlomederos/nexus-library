package dev.nexus.library.input

import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.runtime.staticCompositionLocalOf
import dev.nexus.library.core.designsystem.component.PadStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Acciones globales que no son “mover el foco” ni “aceptar”: las reparte el shell. */
enum class ShellCommand { PREV_TAB, NEXT_TAB, SEARCH, GO_HOME, FAVORITE, SMALLER_COVERS, BIGGER_COVERS, CAROUSEL_PREV, CAROUSEL_NEXT, MUSIC_TOGGLE }

val LocalShellCommands = staticCompositionLocalOf<Flow<ShellCommand>> { emptyFlow() }

/**
 * Traducción de botones de mando:
 * A → aceptar (DPAD_CENTER), B → atrás, L1/R1 → pestañas, L2/R2 → tamaño de carátulas,
 * X → favorito, Y → buscar, START → inicio, SELECT → pausar/reanudar la música.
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
        KeyEvent.KEYCODE_BUTTON_L2 -> Mapping.Command(ShellCommand.SMALLER_COVERS)
        KeyEvent.KEYCODE_BUTTON_R2 -> Mapping.Command(ShellCommand.BIGGER_COVERS)
        KeyEvent.KEYCODE_BUTTON_X -> Mapping.Command(ShellCommand.FAVORITE)
        KeyEvent.KEYCODE_BUTTON_Y -> Mapping.Command(ShellCommand.SEARCH)
        KeyEvent.KEYCODE_BUTTON_START -> Mapping.Command(ShellCommand.GO_HOME)
        KeyEvent.KEYCODE_BUTTON_SELECT -> Mapping.Command(ShellCommand.MUSIC_TOGGLE)
        else -> null
    }

    private const val VENDOR_SONY = 0x054C
    private const val VENDOR_MICROSOFT = 0x045E
    private val PLAYSTATION_NAMES = listOf("dualsense", "dualshock", "playstation", "ps5", "ps4", "ps3")

    /**
     * Qué botones dibujar según el mando: por fabricante USB/Bluetooth y, si no, por el nombre
     * (muchos mandos compatibles se anuncian como “Xbox Wireless Controller” o “DualSense”).
     */
    fun styleOf(vendorId: Int, name: String?): PadStyle {
        val n = name.orEmpty().lowercase()
        return when {
            vendorId == VENDOR_SONY || PLAYSTATION_NAMES.any { it in n } -> PadStyle.PlayStation
            // El DualShock 4 por Bluetooth se llama simplemente “Wireless Controller”.
            n == "wireless controller" -> PadStyle.PlayStation
            vendorId == VENDOR_MICROSOFT || "xbox" in n || "xinput" in n -> PadStyle.Xbox
            else -> PadStyle.Generic
        }
    }

    /** El evento viene de un mando (no de un teclado ni de la pantalla táctil). */
    fun isFromGamepad(source: Int): Boolean =
        source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
}
