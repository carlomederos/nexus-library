package dev.nexus.library

import android.app.NotificationManager
import android.view.WindowManager
import android.os.Build
import dev.nexus.library.input.ControllerAlerts
import dev.nexus.library.ui.common.LocalRightStickY
import androidx.compose.runtime.mutableFloatStateOf
import dev.nexus.library.core.designsystem.component.PadStyle
import dev.nexus.library.core.designsystem.component.LocalPadStyle
import android.view.InputDevice
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.nexus.library.core.designsystem.component.LocalGamepadActive
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import dev.nexus.library.booster.GameMode
import dev.nexus.library.booster.GameSessionManager
import kotlinx.coroutines.launch
import javax.inject.Inject
import dev.nexus.library.core.designsystem.theme.NexusTheme
import dev.nexus.library.input.Gamepad
import dev.nexus.library.input.NexusVisibility
import dev.nexus.library.input.LocalShellCommands
import dev.nexus.library.input.ShellCommand
import dev.nexus.library.navigation.NexusAppShell
import kotlinx.coroutines.flow.MutableSharedFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var sessions: GameSessionManager

    private val commands = MutableSharedFlow<ShellCommand>(extraBufferCapacity = 8)

    /** Se activa con cualquier botón o stick del mando y se apaga al tocar la pantalla. */
    private val gamepadActive = mutableStateOf(false)

    /** Marca del último mando usado, para dibujar sus botones (✕ ○ □ △, LB/RB…). */
    private val padStyle = mutableStateOf(PadStyle.Generic)

    private fun rememberPad(device: InputDevice?) {
        if (device != null) padStyle.value = Gamepad.styleOf(device.vendorId, device.name)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // La app siempre es oscura: iconos claros en las barras de sistema.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // Dibujar también en la zona de la cámara frontal (sin franja negra), en vertical y en horizontal.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        // Pantalla completa como en una consola: las barras del sistema aparecen deslizando desde el borde.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        // Si ya hay un mando conectado al abrir, usar su estilo desde el principio.
        InputDevice.getDeviceIds().asSequence()
            .mapNotNull(InputDevice::getDevice)
            .firstOrNull { Gamepad.isFromGamepad(it.sources) && !it.isVirtual }
            ?.let(::rememberPad)
        if (savedInstanceState == null) startGameModeIfAsked(intent)
        setContent {
            NexusTheme {
                CompositionLocalProvider(
                    LocalShellCommands provides commands,
                    LocalGamepadActive provides gamepadActive.value,
                    LocalPadStyle provides padStyle.value,
                    LocalRightStickY provides rightStickY,
                ) {
                    NexusAppShell()
                }
            }
        }
    }

    /** En modo launcher, el botón Inicio del sistema vuelve a la portada de Nexus. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) commands.tryEmit(ShellCommand.GO_HOME)
        startGameModeIfAsked(intent)
    }

    /** Mosaico “Modo juego” o notificación de control conectado: activa el modo juego ya con Nexus visible. */
    private fun startGameModeIfAsked(intent: Intent?) {
        if (intent?.getBooleanExtra(GameMode.EXTRA_START, false) != true) return
        intent.removeExtra(GameMode.EXTRA_START)
        lifecycleScope.launch {
            runCatching { sessions.startManual() }
                .onSuccess { Toast.makeText(this@MainActivity, "Modo juego activado: elige un juego", Toast.LENGTH_SHORT).show() }
                .onFailure { android.util.Log.w("Nexus", "No se pudo activar el modo juego", it) }
        }
    }

    // Activity.dispatchKeyEvent es API pública; androidx.core la marca @RestrictTo en su ComponentActivity (falso positivo).
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (Gamepad.isFromGamepad(event.source)) {
            gamepadActive.value = true
            rememberPad(event.device)
        }
        when (val mapping = Gamepad.map(event.keyCode)) {
            null -> Unit
            is Gamepad.Mapping.Remap -> return super.dispatchKeyEvent(
                KeyEvent(
                    event.downTime, event.eventTime, event.action, mapping.keyCode, event.repeatCount,
                    event.metaState, event.deviceId, event.scanCode, event.flags, event.source,
                ),
            )
            Gamepad.Mapping.Back -> {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBackPressedDispatcher.onBackPressed()
                return true
            }
            is Gamepad.Mapping.Command -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) commands.tryEmit(mapping.command)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    // Muchos mandos mandan L2/R2 solo como gatillos analógicos: se convierten en un “clic” al pasar la mitad.
    private var leftTriggerDown = false
    private var rightTriggerDown = false
    private var rightStick = 0
    /** Palanca derecha vertical, para desplazar pantallas sin mover el foco. */
    private val rightStickY = mutableFloatStateOf(0f)

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (Gamepad.isFromGamepad(event.source)) {
            gamepadActive.value = true
            rememberPad(event.device)
            val left = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE))
            val right = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS))
            if (left > 0.5f && !leftTriggerDown) commands.tryEmit(ShellCommand.SMALLER_COVERS)
            if (right > 0.5f && !rightTriggerDown) commands.tryEmit(ShellCommand.BIGGER_COVERS)
            // Palanca derecha a los lados: pasar el carrusel de Inicio (un paso por empujón).
            // Según el mando, la palanca derecha llega como Z/RZ (Xbox, DualSense) o como RX/RY (muchos genéricos).
            val device = event.device
            val usesZ = device?.getMotionRange(MotionEvent.AXIS_RZ, event.source) != null &&
                device.getMotionRange(MotionEvent.AXIS_Z, event.source) != null
            val useRx = !usesZ && device?.getMotionRange(MotionEvent.AXIS_RX, event.source) != null
            val stickX = event.getAxisValue(if (useRx) MotionEvent.AXIS_RX else MotionEvent.AXIS_Z)
            val stickY = event.getAxisValue(if (useRx) MotionEvent.AXIS_RY else MotionEvent.AXIS_RZ)
            // Zona muerta amplia y reescalada: el desplazamiento arranca suave desde 0.
            rightStickY.floatValue = if (kotlin.math.abs(stickY) < STICK_DEADZONE) 0f
            else (stickY - kotlin.math.sign(stickY) * STICK_DEADZONE) / (1f - STICK_DEADZONE)
            // Solo cuenta como “a los lados” si domina sobre el eje vertical (desplazar en diagonal no pasa el carrusel).
            val sideways = kotlin.math.abs(stickX) > kotlin.math.abs(stickY)
            if (sideways && stickX > 0.6f && rightStick <= 0) commands.tryEmit(ShellCommand.CAROUSEL_NEXT)
            if (sideways && stickX < -0.6f && rightStick >= 0) commands.tryEmit(ShellCommand.CAROUSEL_PREV)
            rightStick = when {
                stickX > 0.6f -> 1
                stickX < -0.6f -> -1
                kotlin.math.abs(stickX) < 0.3f -> 0
                else -> rightStick
            }
            if (left > 0.5f) leftTriggerDown = true else if (left < 0.2f) leftTriggerDown = false
            if (right > 0.5f) rightTriggerDown = true else if (right < 0.2f) rightTriggerDown = false
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onResume() {
        super.onResume()
        NexusVisibility.mainResumed = true
        // El aviso “Control conectado” ya cumplió: sus botones no lo quitan solos (solo tocar el aviso lo hace).
        getSystemService(NotificationManager::class.java)?.cancel(ControllerAlerts.NOTIFICATION_ID)
    }

    override fun onPause() {
        NexusVisibility.mainResumed = false
        super.onPause()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) gamepadActive.value = false
        return super.dispatchTouchEvent(event)
    }
}

private const val STICK_DEADZONE = 0.3f
