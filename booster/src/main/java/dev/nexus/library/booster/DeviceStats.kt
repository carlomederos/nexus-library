package dev.nexus.library.booster

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class ThermalLevel(val label: String) {
    NORMAL("Normal"), WARM("Tibio"), HOT("Caliente"), CRITICAL("Crítico");

    val isConcerning get() = this >= HOT
}

data class DeviceStats(
    val batteryPercent: Int?,
    val batteryTempC: Float?,
    val charging: Boolean,
    val thermal: ThermalLevel,
    /** RAM del teléfono en uso (0–100). */
    val ramPercent: Int? = null,
)

/** Batería, temperatura y estado térmico (sin permisos especiales). */
@Singleton
class DeviceStatsReader @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private fun ramPercent(): Int? {
        val am = context.getSystemService(android.app.ActivityManager::class.java) ?: return null
        val info = android.app.ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        return if (info.totalMem > 0) ((info.totalMem - info.availMem) * 100 / info.totalMem).toInt() else null
    }

    fun read(): DeviceStats {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val temp = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val tempC = if (temp == Int.MIN_VALUE) null else temp / 10f
        return DeviceStats(
            batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else null,
            batteryTempC = tempC,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            thermal = thermalLevel(tempC),
            ramPercent = ramPercent(),
        )
    }

    private fun thermalLevel(batteryTempC: Float?): ThermalLevel {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val status = context.getSystemService(PowerManager::class.java).currentThermalStatus
            return fromThermalStatus(status)
        }
        return fromBatteryTemp(batteryTempC)
    }

    companion object {
        fun fromThermalStatus(status: Int): ThermalLevel = when {
            status >= PowerManager.THERMAL_STATUS_CRITICAL -> ThermalLevel.CRITICAL
            status >= PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.HOT
            status >= PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.WARM
            else -> ThermalLevel.NORMAL
        }

        /** Respaldo para Android 8–9, que no reporta estado térmico. */
        fun fromBatteryTemp(tempC: Float?): ThermalLevel = when {
            tempC == null -> ThermalLevel.NORMAL
            tempC >= 47f -> ThermalLevel.CRITICAL
            tempC >= 43f -> ThermalLevel.HOT
            tempC >= 39f -> ThermalLevel.WARM
            else -> ThermalLevel.NORMAL
        }
    }
}
