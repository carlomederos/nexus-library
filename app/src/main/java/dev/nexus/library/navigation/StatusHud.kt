package dev.nexus.library.navigation

import androidx.compose.ui.text.style.TextAlign
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.ContextCompat
import dev.nexus.library.core.designsystem.theme.NexusColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Indicador del sistema en la barra superior (la app va a pantalla completa): anillos de RAM y temperatura,
 * red, batería y hora. Al tocarlo se despliega un panel con el detalle.
 */
@Composable
internal fun StatusHud(compact: Boolean) {
    val battery = rememberBattery()
    val memory = rememberMemory()
    val network = rememberNetwork()
    val now = rememberNow()
    var expanded by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]

    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
            modifier = Modifier
                .clip(PillShape)
                .background(Brush.horizontalGradient(listOf(NexusColors.Surface.copy(alpha = 0.85f), NexusColors.SurfaceHigh.copy(alpha = 0.85f))))
                .border(1.dp, if (expanded) NexusColors.Glow.copy(alpha = 0.6f) else NexusColors.Outline, PillShape)
                // Solo táctil: con mando el foco no se pierde aquí.
                .focusProperties { canFocus = false }
                .clickable(remember { MutableInteractionSource() }, indication = null) { expanded = !expanded }
                .padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        ) {
            memory?.let { RingGauge(it.usedFraction, "RAM", ramColor(it.usedFraction), size = if (compact) 30.dp else 34.dp) }
            battery?.tempC?.let { RingGauge(((it - 20) / 30f).coerceIn(0f, 1f), "${it}°", tempColor(it), size = if (compact) 30.dp else 34.dp) }
            NetworkIcon(network, Modifier.size(width = 18.dp, height = 14.dp))
            battery?.let { BatteryIcon(it.level, it.charging, showPercent = !compact) }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatTime(now),
                    style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    color = NexusColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                if (!compact) Text(
                    SimpleDateFormat("EEE d MMM", locale).format(Date(now)),
                    style = MaterialTheme.typography.labelSmall,
                    color = NexusColors.TextMuted,
                    maxLines = 1,
                )
            }
        }
        if (expanded) {
            val gap = with(LocalDensity.current) { 52.dp.roundToPx() }
            val appear = remember { MutableTransitionState(false).apply { targetState = true } }
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, gap),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                AnimatedVisibility(
                    visibleState = appear,
                    enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.92f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)),
                    exit = fadeOut() + scaleOut(),
                ) {
                    StatusPanel(battery, memory, network, now)
                }
            }
        }
    }
}

/** Panel desplegado con el detalle de cada dato. */
@Composable
private fun StatusPanel(battery: BatteryState?, memory: MemoryState?, network: NetworkState, now: Long) {
    val storage = remember { readStorage() }
    val uptime = remember(now) { SystemClock.elapsedRealtime() }
    val locale = LocalConfiguration.current.locales[0]
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .width(360.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(NexusColors.Surface.copy(alpha = 0.97f))
            .border(1.dp, NexusColors.Outline, RoundedCornerShape(18.dp))
            .padding(18.dp),
    ) {
        Text(
            SimpleDateFormat("EEEE d 'de' MMMM", locale).format(Date(now)).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleMedium,
            color = NexusColors.TextPrimary,
        )
        memory?.let {
            PanelBar(
                "Memoria RAM",
                "${gb(it.usedBytes)} de ${gb(it.totalBytes)} GB" + if (it.lowMemory) " · baja" else "",
                it.usedFraction, ramColor(it.usedFraction),
            )
        }
        storage?.let { (free, total) ->
            val used = 1f - free.toFloat() / total
            PanelBar("Almacenamiento", "${gb(free)} GB libres de ${gb(total)} GB", used, if (used > 0.9f) NexusColors.Danger else NexusColors.GlowCyan)
        }
        battery?.let { b ->
            PanelBar(
                "Batería",
                "${b.level} %" + (if (b.charging) " ⚡" else "") + (b.tempC?.let { " · $it °C" } ?: ""),
                b.level / 100f,
                when {
                    b.charging -> NexusColors.Glow
                    b.level <= 15 -> NexusColors.Danger
                    else -> NexusColors.TextPrimary
                },
            )
            b.tempC?.let { t ->
                Text(
                    when {
                        t >= 42 -> "🔥 Muy caliente: baja la calidad del emulador o deja descansar el teléfono."
                        t >= 38 -> "Caliente: puede bajar el rendimiento en juegos pesados."
                        else -> "Temperatura normal."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tempColor(t),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            PanelFact("Red", network.label)
            PanelFact("Encendido", formatUptime(uptime))
        }
    }
}

@Composable
private fun PanelBar(title: String, value: String, fraction: Float, color: Color) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(600), label = "panelBar")
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = NexusColors.TextSecondary, maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = NexusColors.TextPrimary,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(PillShape)
                .background(NexusColors.Outline),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated)
                    .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.7f), color)), PillShape),
            )
        }
    }
}

@Composable
private fun PanelFact(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = NexusColors.TextMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = NexusColors.TextPrimary)
    }
}

/** Anillo de progreso con el valor al centro. */
@Composable
private fun RingGauge(fraction: Float, label: String, color: Color, size: Dp) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(700), label = "ring")
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val stroke = 3.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(NexusColors.Outline, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(color, 135f, 270f * animated, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = NexusColors.TextPrimary, maxLines = 1)
    }
}

/** Wi-Fi con barras según la señal, datos móviles o sin conexión. */
@Composable
private fun NetworkIcon(network: NetworkState, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        when (network.kind) {
            NetKind.Wifi -> {
                val center = Offset(w / 2, h)
                for (i in 1..3) {
                    val r = h * i / 3f
                    drawArc(
                        if (i <= network.bars.coerceAtLeast(1)) NexusColors.TextPrimary else NexusColors.Outline,
                        225f, 90f, false,
                        Offset(center.x - r, center.y - r), Size(r * 2, r * 2),
                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            NetKind.Cellular, NetKind.Other -> {
                val bw = w / 5
                for (i in 0 until 4) {
                    val bh = h * (i + 1) / 4f
                    drawRect(
                        if (i < network.bars.coerceAtLeast(2)) NexusColors.TextPrimary else NexusColors.Outline,
                        Offset(i * (bw + bw / 3), h - bh), Size(bw, bh),
                    )
                }
            }
            NetKind.None -> {
                val p = 2.dp.toPx()
                drawLine(NexusColors.Danger, Offset(p, p), Offset(w - p, h - p), p, StrokeCap.Round)
                drawLine(NexusColors.Danger, Offset(w - p, p), Offset(p, h - p), p, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun BatteryIcon(level: Int, charging: Boolean, showPercent: Boolean) {
    val fill = when {
        charging -> NexusColors.Glow
        level <= 15 -> NexusColors.Danger
        level <= 30 -> NexusColors.Warning
        else -> NexusColors.TextPrimary
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(width = 26.dp, height = 13.dp)
                        .border(1.5.dp, NexusColors.TextSecondary, RoundedCornerShape(3.dp))
                        .padding(2.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(level.coerceIn(0, 100) / 100f)
                            .background(fill, RoundedCornerShape(1.dp)),
                    )
                }
                Box(Modifier.size(width = 2.dp, height = 5.dp).background(NexusColors.TextSecondary))
            }
            if (charging) Canvas(Modifier.size(8.dp, 11.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.6f, 0f)
                    lineTo(0f, size.height * 0.58f)
                    lineTo(size.width * 0.45f, size.height * 0.58f)
                    lineTo(size.width * 0.35f, size.height)
                    lineTo(size.width, size.height * 0.4f)
                    lineTo(size.width * 0.55f, size.height * 0.4f)
                    close()
                }
                drawPath(path, NexusColors.Void)
            }
        }
        if (showPercent) Text("$level%", style = MaterialTheme.typography.labelMedium, color = NexusColors.TextSecondary)
    }
}

private val PillShape = RoundedCornerShape(50)

private fun ramColor(f: Float) = when {
    f >= 0.85f -> NexusColors.Danger
    f >= 0.7f -> NexusColors.Warning
    else -> NexusColors.Glow
}

private fun tempColor(t: Int) = when {
    t >= 42 -> NexusColors.Danger
    t >= 38 -> NexusColors.Warning
    else -> NexusColors.GlowCyan
}

private fun gb(bytes: Long) = String.format(Locale.getDefault(), "%.1f", bytes / 1_073_741_824.0)

private fun formatUptime(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
}

private fun readStorage(): Pair<Long, Long>? = runCatching {
    val stat = StatFs(Environment.getDataDirectory().path)
    stat.availableBytes to stat.totalBytes
}.getOrNull()

@Composable
private fun formatTime(now: Long): String {
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm a"
    val locale = LocalConfiguration.current.locales[0]
    return remember(now, pattern, locale) { SimpleDateFormat(pattern, locale).format(Date(now)) }
}

/** Hora actual, actualizada al cambiar de minuto. */
@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000 - now % 60_000)
        }
    }
    return now
}

private data class MemoryState(val usedBytes: Long, val totalBytes: Long, val lowMemory: Boolean) {
    val usedFraction get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes else 0f
}

/** RAM del teléfono, cada 4 segundos. */
@Composable
private fun rememberMemory(): MemoryState? {
    val context = LocalContext.current
    var state by remember { mutableStateOf<MemoryState?>(null) }
    LaunchedEffect(context) {
        val am = context.getSystemService(ActivityManager::class.java) ?: return@LaunchedEffect
        val info = ActivityManager.MemoryInfo()
        while (true) {
            am.getMemoryInfo(info)
            if (info.totalMem > 0) state = MemoryState(info.totalMem - info.availMem, info.totalMem, info.lowMemory)
            delay(4_000)
        }
    }
    return state
}

private enum class NetKind { Wifi, Cellular, Other, None }

private data class NetworkState(val kind: NetKind, val bars: Int) {
    val label get() = when (kind) {
        NetKind.Wifi -> "Wi-Fi"
        NetKind.Cellular -> "Datos móviles"
        NetKind.Other -> "Conectado"
        NetKind.None -> "Sin conexión"
    }
}

/** Tipo de conexión y señal (0–3) de la red activa. */
@Composable
private fun rememberNetwork(): NetworkState {
    val context = LocalContext.current
    var state by remember { mutableStateOf(NetworkState(NetKind.None, 0)) }
    DisposableEffect(context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val kind = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetKind.Wifi
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetKind.Cellular
                    else -> NetKind.Other
                }
                val rssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) caps.signalStrength else Int.MIN_VALUE
                val bars = when {
                    kind != NetKind.Wifi || rssi == Int.MIN_VALUE -> 3
                    rssi > -60 -> 3
                    rssi > -72 -> 2
                    else -> 1
                }
                state = NetworkState(kind, bars)
            }

            override fun onLost(network: Network) {
                state = NetworkState(NetKind.None, 0)
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    return state
}

private data class BatteryState(val level: Int, val charging: Boolean, val tempC: Int?)

/** Nivel de batería (0–100), si está cargando y su temperatura; null hasta la primera lectura. */
@Composable
private fun rememberBattery(): BatteryState? {
    val context = LocalContext.current
    var state by remember { mutableStateOf<BatteryState?>(null) }
    DisposableEffect(context) {
        fun read(intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            if (level >= 0 && scale > 0) {
                // La temperatura llega en décimas de grado; es la mejor referencia de calor disponible sin root.
                val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                state = BatteryState(
                    level = level * 100 / scale,
                    charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
                    tempC = if (temp == Int.MIN_VALUE) null else temp / 10,
                )
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = read(intent)
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )?.let(::read)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return state
}
