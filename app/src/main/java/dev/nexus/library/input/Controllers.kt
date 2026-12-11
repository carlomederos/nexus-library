package dev.nexus.library.input

import android.hardware.BatteryState
import android.os.Build
import android.view.InputDevice
import kotlin.math.roundToInt

/** Un control físico conectado. */
data class ControllerInfo(
    val name: String,
    /** 0–100, o null si no la informa (Android 11 o anterior, o un control que no la reporta). */
    val batteryPercent: Int?,
    val charging: Boolean,
    val vendorId: Int,
    val productId: Int,
)

/** Controles conectados al teléfono (Bluetooth o USB), leídos de los dispositivos de entrada de Android. */
object Controllers {

    /** Los que hay ahora, primero los que informan su batería. */
    fun connected(): List<ControllerInfo> =
        InputDevice.getDeviceIds().asSequence()
            .mapNotNull(InputDevice::getDevice)
            .filter(::isController)
            // Un mismo control puede registrar varias entradas (botones, sensores…): comparten descriptor.
            .distinctBy { it.descriptor }
            .map(::info)
            .sortedByDescending { it.batteryPercent != null }
            .toList()

    /** Externo (no los botones integrados de una consola Android), no virtual y con botones de mando o palancas. */
    fun isController(device: InputDevice): Boolean =
        !device.isVirtual && Gamepad.isFromGamepad(device.sources) &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || device.isExternal)

    private fun info(device: InputDevice): ControllerInfo {
        var percent: Int? = null
        var charging = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val state = device.batteryState
            if (state.isPresent) {
                val capacity = state.capacity
                if (!capacity.isNaN()) percent = (capacity * 100).roundToInt().coerceIn(0, 100)
                charging = state.status == BatteryState.STATUS_CHARGING
            }
        }
        return ControllerInfo(cleanName(device.name), percent, charging, device.vendorId, device.productId)
    }

    private val VENDOR_PREFIXES = listOf(
        "sony interactive entertainment ",
        "sony computer entertainment ",
        "microsoft ",
        "nintendo co., ltd. ",
        "generic ",
    )

    /** “Sony Interactive Entertainment DualSense Wireless Controller” → “DualSense Wireless Controller”. */
    fun cleanName(raw: String?): String {
        var name = raw.orEmpty().replace(Regex("\\s+"), " ").trim()
        VENDOR_PREFIXES.firstOrNull { name.lowercase().startsWith(it) }?.let { name = name.substring(it.length) }
        return name.ifBlank { "Control" }
    }
}
