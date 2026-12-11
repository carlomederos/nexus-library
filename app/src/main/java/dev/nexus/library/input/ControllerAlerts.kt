package dev.nexus.library.input

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.content.edit
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.nexus.library.MainActivity
import dev.nexus.library.booster.GameMode
import dev.nexus.library.booster.GameSessionManager
import dev.nexus.library.widget.refreshStatusWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

/**
 * “Avisar al conectar un control” (Ajustes → Mando). Apagado por defecto: el receptor de conexiones queda
 * deshabilitado y Android ni siquiera despierta a Nexus cuando conectas audífonos u otras cosas.
 */
@Singleton
class ControllerAlerts @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val receiver = ComponentName(context, ControllerConnectionReceiver::class.java)
    private val _enabled = MutableStateFlow(readEnabled())
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private fun readEnabled(): Boolean =
        context.packageManager.getComponentEnabledSetting(receiver) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    fun setEnabled(enabled: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            receiver,
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        _enabled.value = readEnabled()
        if (!enabled) context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    /** Permisos que hacen falta en esta versión de Android: ver conexiones Bluetooth y mostrar el aviso. */
    fun missingPermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    }.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }

    companion object {
        internal const val CHANNEL = "controller_connected"
        internal const val NOTIFICATION_ID = 4301
    }
}

/** ¿La pantalla principal de Nexus está a la vista? (Entonces no hace falta avisar.) La actualiza MainActivity. */
internal object NexusVisibility {
    @Volatile
    var mainResumed: Boolean = false
}

/** Se conectó o desconectó algo por Bluetooth o USB; [nameHint]/[vendorId] ayudan a reconocer cuál es el control. */
internal data class ConnectionEvent(
    val connected: Boolean,
    /** Puede ser un control (falso para audífonos, relojes, memorias USB…). */
    val candidate: Boolean,
    /** El propio dispositivo se anuncia como gamepad o joystick. */
    val saysGamepad: Boolean = false,
    val nameHint: String? = null,
    val vendorId: Int? = null,
    val productId: Int? = null,
) {
    /** ¿[pad] es el dispositivo que se conectó? Sin datos con qué compararlo, vale cualquiera. */
    fun matches(pad: ControllerInfo): Boolean = when {
        vendorId != null && productId != null -> pad.vendorId == vendorId && pad.productId == productId
        !nameHint.isNullOrBlank() -> {
            val hint = Controllers.cleanName(nameHint).lowercase()
            val name = pad.name.lowercase()
            hint in name || name in hint
        }
        else -> true
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ControllerAlertDeps {
    fun sessions(): GameSessionManager
}

/**
 * Recibe las conexiones Bluetooth/USB (solo si el aviso está activado). Espera a que Android registre el control,
 * actualiza el widget de Estado y muestra “Control conectado” con “Abrir Nexus” y “Modo juego”.
 */
class ControllerConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val event = eventOf(context, intent, action) ?: return
        val pending = goAsync()
        scope.launch {
            try {
                withTimeout(HANDLE_TIMEOUT_MS) { ControllerConnections.handle(context.applicationContext, event) }
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo procesar la conexión del control", e)
            } finally {
                pending.finish()
            }
        }
    }

    @SuppressLint("MissingPermission") // se comprueba BLUETOOTH_CONNECT antes de leer nombre y clase
    private fun eventOf(context: Context, intent: Intent, action: String): ConnectionEvent? = when (action) {
        BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
            val connected = action == BluetoothDevice.ACTION_ACL_CONNECTED
            val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            val canRead = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            val bluetoothClass = if (canRead) runCatching { device?.bluetoothClass }.getOrNull() else null
            val major = bluetoothClass?.majorDeviceClass
            ConnectionEvent(
                connected = connected,
                // Audífonos, relojes, autos y teléfonos se descartan sin esperar nada.
                candidate = major == null || major == BluetoothClass.Device.Major.PERIPHERAL ||
                    major == BluetoothClass.Device.Major.UNCATEGORIZED || major == BluetoothClass.Device.Major.MISC,
                saysGamepad = bluetoothClass != null && major == BluetoothClass.Device.Major.PERIPHERAL &&
                    (bluetoothClass.deviceClass and PERIPHERAL_TYPE_MASK) in GAMEPAD_TYPES,
                nameHint = if (canRead) runCatching { device?.name }.getOrNull() else null,
            )
        }
        UsbManager.ACTION_USB_DEVICE_ATTACHED, UsbManager.ACTION_USB_DEVICE_DETACHED -> {
            val device = IntentCompat.getParcelableExtra(intent, UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
            ConnectionEvent(
                connected = action == UsbManager.ACTION_USB_DEVICE_ATTACHED,
                // Controles: HID o “de fabricante” (los de Xbox por cable); no memorias, cargadores ni audio.
                candidate = device == null || (0 until device.interfaceCount).any {
                    device.getInterface(it).interfaceClass in USB_PAD_CLASSES
                },
                vendorId = device?.vendorId,
                productId = device?.productId,
            )
        }
        else -> null
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        const val HANDLE_TIMEOUT_MS = 8_000L
        /** Bits del subtipo de periférico en la clase Bluetooth: 0x04 joystick, 0x08 gamepad. */
        const val PERIPHERAL_TYPE_MASK = 0x3C
        val GAMEPAD_TYPES = setOf(0x04, 0x08)
        val USB_PAD_CLASSES = setOf(UsbConstants.USB_CLASS_HID, UsbConstants.USB_CLASS_VENDOR_SPEC)
    }
}

/** Lo que pasa al conectar o desconectar (separado del receptor para poder probarlo desde la app de depuración). */
internal object ControllerConnections {

    suspend fun handle(context: Context, event: ConnectionEvent) {
        if (event.connected) {
            if (!event.candidate) return
            val pad = waitForController(event)
            refreshStatusWidgets(context)
            if (pad != null && shouldNotify(context, pad)) notify(context, pad)
        } else {
            // Android tarda un momento en quitar el control de sus dispositivos de entrada.
            delay(DISCONNECT_SETTLE_MS)
            refreshStatusWidgets(context)
            if (Controllers.connected().isEmpty()) {
                context.getSystemService(NotificationManager::class.java)?.cancel(ControllerAlerts.NOTIFICATION_ID)
            }
        }
    }

    /** El control aparece como dispositivo de entrada uno o dos segundos después de conectarse. */
    private suspend fun waitForController(event: ConnectionEvent): ControllerInfo? {
        repeat(POLL_TRIES) {
            Controllers.connected().firstOrNull(event::matches)?.let { return it }
            delay(POLL_MS)
        }
        // El nombre no coincidió (algunos controles se llaman distinto por Bluetooth): vale si dice ser un gamepad.
        return if (event.saysGamepad) Controllers.connected().firstOrNull() else null
    }

    private suspend fun shouldNotify(context: Context, pad: ControllerInfo): Boolean {
        if (NexusVisibility.mainResumed) return false // ya estás en Nexus
        val sessions = EntryPointAccessors.fromApplication(context, ControllerAlertDeps::class.java).sessions()
        if (sessions.activeSession.first() != null) return false // jugando o con el modo juego puesto
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        // Los controles que se duermen y se reconectan solos no avisan cada vez.
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (prefs.getString(KEY_LAST_NAME, null) == pad.name && now - prefs.getLong(KEY_LAST_AT, 0L) < REPEAT_COOLDOWN_MS) {
            return false
        }
        prefs.edit { putString(KEY_LAST_NAME, pad.name).putLong(KEY_LAST_AT, now) }
        return true
    }

    @SuppressLint("MissingPermission") // POST_NOTIFICATIONS se comprueba en shouldNotify
    private fun notify(context: Context, pad: ControllerInfo) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(ControllerAlerts.CHANNEL, "Control conectado", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Aviso al conectar un control, para abrir Nexus o activar el modo juego"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags,
        )
        val gameMode = GameMode.openIntent(context)?.let { PendingIntent.getActivity(context, 1, it, flags) }
        val text = pad.batteryPercent?.let { "${pad.name} · batería $it%" } ?: pad.name
        val notification = NotificationCompat.Builder(context, ControllerAlerts.CHANNEL)
            .setSmallIcon(dev.nexus.library.booster.R.drawable.ic_qs_game_mode)
            .setColor(NEXUS_ACCENT)
            .setContentTitle("Control conectado")
            .setContentText(text)
            .setContentIntent(open)
            .addAction(0, "Abrir Nexus", open)
            .apply { gameMode?.let { addAction(0, "Modo juego", it) } }
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(NOTIFICATION_TIMEOUT_MS)
            .build()
        manager.notify(ControllerAlerts.NOTIFICATION_ID, notification)
    }

    private const val POLL_TRIES = 15
    private const val POLL_MS = 400L
    private const val DISCONNECT_SETTLE_MS = 1_000L
    private const val REPEAT_COOLDOWN_MS = 10 * 60_000L
    private const val NOTIFICATION_TIMEOUT_MS = 10 * 60_000L
    private const val NEXUS_ACCENT = 0xFF7C5CFF.toInt()
    private const val PREFS = "controller_alerts"
    private const val KEY_LAST_NAME = "last_name"
    private const val KEY_LAST_AT = "last_at"
}

private const val TAG = "NexusControl"
