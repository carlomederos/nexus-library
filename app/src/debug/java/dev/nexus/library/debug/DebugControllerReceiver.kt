package dev.nexus.library.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.nexus.library.input.ConnectionEvent
import dev.nexus.library.input.ControllerConnections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Solo depuración: simula que se conectó o desconectó un control, porque el emulador no tiene Bluetooth.
 * Con un control virtual creado con `uinput`:
 * `adb shell am broadcast -n dev.nexus.library.debug/dev.nexus.library.debug.DebugControllerReceiver --ez connected true --es name "Nexus Test Pad"`
 */
class DebugControllerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val event = ConnectionEvent(
            connected = intent.getBooleanExtra("connected", true),
            candidate = true,
            saysGamepad = true,
            nameHint = intent.getStringExtra("name"),
        )
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ControllerConnections.handle(context.applicationContext, event)
            } finally {
                pending.finish()
            }
        }
    }
}
