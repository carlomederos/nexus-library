package dev.nexus.library.ui.booster

import dev.nexus.library.ui.common.RightStickScroll
import android.Manifest
import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nexus.library.booster.BoosterPermission
import dev.nexus.library.booster.GameMode
import dev.nexus.library.booster.SessionRules
import dev.nexus.library.booster.ThermalLevel
import dev.nexus.library.core.designsystem.component.NexusCutShape
import dev.nexus.library.core.designsystem.component.nexusSwitchColors
import dev.nexus.library.core.designsystem.theme.NexusColors

@Composable
fun BoosterScreen(viewModel: BoosterViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val granted by viewModel.granted.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val session by viewModel.activeSession.collectAsStateWithLifecycle()
    val batteryUnrestricted by viewModel.batteryUnrestricted.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermissions()
        onPauseOrDispose { }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }
    val requestPermission: (BoosterPermission) -> Unit = { p ->
        if (p == BoosterPermission.NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            try { context.startActivity(viewModel.permissionIntent(p)) } catch (_: ActivityNotFoundException) { }
        }
    }
    fun has(p: BoosterPermission) = granted[p] == true

    val scroll = rememberScrollState()
    RightStickScroll(scroll)
    Column(
        Modifier
            .verticalScroll(scroll)
            .padding(horizontal = 32.dp, vertical = 8.dp)
            .widthIn(max = 760.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Estado del dispositivo y sesión en curso
        Card {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Stat("Batería", stats?.batteryPercent?.let { "$it%" + if (stats?.charging == true) " ⚡" else "" } ?: "—")
                Stat("Temperatura", stats?.batteryTempC?.let { "%.1f°C".format(it) } ?: "—")
                Stat("Estado", stats?.thermal?.label ?: "—", color = thermalColor(stats?.thermal))
            }
            session?.let { s ->
                val elapsed = SessionRules.formatElapsed(System.currentTimeMillis() - s.startedAt)
                Text(
                    if (s.isManualOnly) "● Modo juego activado · $elapsed" else "● Jugando ${s.gameTitle} · $elapsed",
                    style = MaterialTheme.typography.titleMedium,
                    color = NexusColors.Glow,
                )
                if (s.manualSince != null) {
                    Text(
                        "Lo activaste a mano: sigue puesto entre partidas hasta que lo apagues.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexusColors.TextSecondary,
                    )
                }
                OutlinedButton(shape = NexusCutShape, onClick = viewModel::endSession) {
                    Text(if (s.isManualOnly) "Desactivar y restaurar" else "Terminar sesión y restaurar", color = NexusColors.TextPrimary)
                }
            }
        }

        Card {
            ToggleRow(
                title = "Game Booster",
                subtitle = "Activa el modo juego al pulsar JUGAR y lo revierte al salir.",
                checked = settings.enabled,
                onChange = { v -> viewModel.update { it.copy(enabled = v) } },
                emphasized = true,
            )
        }

        Card(dimmed = !settings.enabled) {
            ToggleRow("No molestar", "Silencia notificaciones y banners.", settings.doNotDisturb,
                { v -> viewModel.update { it.copy(doNotDisturb = v) } },
                missing = BoosterPermission.DND.takeUnless(::has), onGrant = requestPermission)
            ToggleRow("Pantalla siempre encendida", "No se apaga en cutscenes ni pausas.", settings.keepScreenOn,
                { v -> viewModel.update { it.copy(keepScreenOn = v) } },
                missing = BoosterPermission.WRITE_SETTINGS.takeUnless(::has), onGrant = requestPermission)
            ToggleRow("Brillo fijo", "Desactiva el brillo automático durante la partida.", settings.lockBrightness,
                { v -> viewModel.update { it.copy(lockBrightness = v) } },
                missing = BoosterPermission.WRITE_SETTINGS.takeUnless(::has), onGrant = requestPermission)
            if (settings.lockBrightness) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Slider(
                        value = settings.brightnessPercent.toFloat(),
                        onValueChange = { v -> viewModel.update { it.copy(brightnessPercent = v.toInt()) } },
                        valueRange = 5f..100f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = NexusColors.Glow, activeTrackColor = NexusColors.Glow),
                    )
                    Text("${settings.brightnessPercent}%", color = NexusColors.TextSecondary, modifier = Modifier.padding(start = 12.dp))
                }
            }
            ToggleRow("Juegos siempre en horizontal", "Fija la pantalla acostada mientras juegas (melonDS, RetroArch…) y la deja como estaba al salir.", settings.lockRotation,
                { v -> viewModel.update { it.copy(lockRotation = v) } },
                missing = BoosterPermission.WRITE_SETTINGS.takeUnless(::has), onGrant = requestPermission)
            ToggleRow("Overlay de rendimiento", "Burbuja con batería, temperatura y tiempo de sesión.", settings.overlay,
                { v -> viewModel.update { it.copy(overlay = v) } },
                missing = BoosterPermission.OVERLAY.takeUnless(::has), onGrant = requestPermission)
            ToggleRow("Aviso de temperatura", "Te avisa si el teléfono se calienta demasiado.", settings.thermalWarning,
                { v -> viewModel.update { it.copy(thermalWarning = v) } },
                missing = BoosterPermission.NOTIFICATIONS.takeUnless(::has), onGrant = requestPermission)
        }

        Card {
            Text("Modo juego en ajustes rápidos", style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
            Text(
                "Con el botón “Modo juego” de la barra de notificaciones lo activas sin buscar la app: aplica estos ajustes, " +
                    "abre Nexus y se queda puesto entre partidas hasta que lo vuelvas a tocar.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OutlinedButton(shape = NexusCutShape, onClick = { requestAddTile(context) }) {
                    Text("Agregar a ajustes rápidos", color = NexusColors.TextPrimary)
                }
            } else {
                Text(
                    "Para agregarlo: desliza la barra de notificaciones, toca el lápiz (editar) y arrastra “Modo juego”.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexusColors.TextMuted,
                )
            }
        }

        Card {
            Text("Detección de fin de partida", style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
            Text(
                if (has(BoosterPermission.USAGE)) {
                    "✓ Activa. Al salir del juego (más de 30 s fuera) se restaura todo y se suma tu tiempo jugado."
                } else {
                    "Sin este permiso, el modo juego se desactiva cuando vuelves a Nexus. Con él, también al ir a cualquier otra app, y el tiempo jugado es exacto."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (has(BoosterPermission.USAGE)) NexusColors.Glow else NexusColors.TextSecondary,
            )
            if (!has(BoosterPermission.USAGE)) {
                OutlinedButton(shape = NexusCutShape, onClick = { requestPermission(BoosterPermission.USAGE) }) {
                    Text("Conceder “Acceso a uso”", color = NexusColors.Warning)
                }
            }
        }

        if (settings.enabled && !batteryUnrestricted) {
            Card {
                Text("Si tu teléfono cierra Nexus", style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
                Text(
                    "Algunas marcas (Xiaomi, Samsung, Huawei…) cierran apps en segundo plano para ahorrar batería. " +
                        "Si el overlay desaparece o la partida no se cuenta, busca Nexus en esta lista y quítale la optimización.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexusColors.TextSecondary,
                )
                OutlinedButton(shape = NexusCutShape, onClick = { try { context.startActivity(viewModel.batteryIntent()) } catch (_: ActivityNotFoundException) { } }) {
                    Text("Abrir optimización de batería", color = NexusColors.TextPrimary)
                }
            }
        }

        Card {
            Text("Lo que no hacemos (y por qué)", style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
            Text(
                "No “limpiamos RAM” ni cerramos apps: Android las vuelve a abrir y eso gasta más batería. " +
                    "Tampoco prometemos FPS extra: el modo juego quita distracciones y evita cambios del sistema mientras juegas.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
        }
    }
}

/** Pide al sistema agregar el mosaico “Modo juego” a los ajustes rápidos (Android 13+, con su propio diálogo). */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun requestAddTile(context: Context) {
    val statusBar = context.getSystemService(StatusBarManager::class.java) ?: return
    statusBar.requestAddTileService(
        GameMode.tileComponent(context),
        context.getString(dev.nexus.library.booster.R.string.game_mode_tile_label),
        Icon.createWithResource(context, dev.nexus.library.booster.R.drawable.ic_qs_game_mode),
        context.mainExecutor,
    ) { result ->
        val message = when (result) {
            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Listo: lo tienes en la barra de notificaciones"
            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Ya está en tus ajustes rápidos"
            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> null
            else -> "No se pudo agregar: hazlo desde el lápiz de los ajustes rápidos"
        }
        message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
}

@Composable
private fun Card(dimmed: Boolean = false, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(NexusColors.Surface.copy(alpha = if (dimmed) 0.35f else 0.75f))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun Stat(label: String, value: String, color: Color = NexusColors.TextPrimary) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = NexusColors.TextMuted)
        Text(value, style = MaterialTheme.typography.titleLarge, color = color)
    }
}

private fun thermalColor(level: ThermalLevel?) = when (level) {
    ThermalLevel.WARM -> NexusColors.Warning
    ThermalLevel.HOT, ThermalLevel.CRITICAL -> NexusColors.Danger
    else -> NexusColors.Glow
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    emphasized: Boolean = false,
    missing: BoosterPermission? = null,
    onGrant: (BoosterPermission) -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                title,
                style = if (emphasized) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                color = NexusColors.TextPrimary,
            )
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = NexusColors.TextSecondary)
            if (checked && missing != null) {
                Text(
                    "Falta permiso: ${missing.title}. ${missing.reason}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexusColors.Warning,
                )
                OutlinedButton(shape = NexusCutShape, onClick = { onGrant(missing) }, modifier = Modifier.padding(top = 6.dp)) {
                    Text("Conceder", color = NexusColors.Warning)
                }
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = nexusSwitchColors(),
        )
    }
}

