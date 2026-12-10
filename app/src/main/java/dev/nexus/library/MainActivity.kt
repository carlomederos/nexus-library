package dev.nexus.library

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import dev.nexus.library.core.designsystem.theme.NexusTheme
import dev.nexus.library.input.Gamepad
import dev.nexus.library.input.LocalShellCommands
import dev.nexus.library.input.ShellCommand
import dev.nexus.library.navigation.NexusAppShell
import kotlinx.coroutines.flow.MutableSharedFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val commands = MutableSharedFlow<ShellCommand>(extraBufferCapacity = 8)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // La app siempre es oscura: iconos claros en las barras de sistema.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            NexusTheme {
                CompositionLocalProvider(LocalShellCommands provides commands) {
                    NexusAppShell()
                }
            }
        }
    }

    /** En modo launcher, el botón Inicio del sistema vuelve a la portada de Nexus. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) commands.tryEmit(ShellCommand.GO_HOME)
    }

    // Activity.dispatchKeyEvent es API pública; androidx.core la marca @RestrictTo en su ComponentActivity (falso positivo).
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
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
}
