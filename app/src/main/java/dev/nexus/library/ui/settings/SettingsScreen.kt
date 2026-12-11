package dev.nexus.library.ui.settings

import dev.nexus.library.ui.common.RightStickScroll
import dev.nexus.library.core.model.BackgroundMode
import android.Manifest
import android.net.Uri
import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.ActivityNotFoundException
import java.time.LocalDate
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nexus.library.core.designsystem.component.NexusCutShape
import dev.nexus.library.core.designsystem.component.nexusSwitchColors
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.ui.common.CollectMessages

@Composable
fun SettingsScreen(onOpenEmulators: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val hasKey by viewModel.hasApiKey.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    CollectMessages(viewModel.messages)
    val keyState = rememberTextFieldState()
    val launcherMode by viewModel.launcherMode.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var isDefaultHome by remember { mutableStateOf(false) }
    LifecycleResumeEffect(launcherMode) {
        isDefaultHome = viewModel.isDefaultHome()
        onPauseOrDispose { }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::exportBackup)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importBackup)
    }
    val background by viewModel.background.collectAsStateWithLifecycle()
    // Imagen o video del usuario: se guarda permiso de lectura permanente para que siga al reiniciar.
    fun useMedia(mode: BackgroundMode, uri: Uri?) {
        if (uri == null) return
        val resolver = context.contentResolver
        runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        background.uri?.takeIf { it != uri.toString() }?.let { old ->
            runCatching { resolver.releasePersistableUriPermission(Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        viewModel.setBackground(mode, uri.toString())
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { useMedia(BackgroundMode.IMAGE, it) }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { useMedia(BackgroundMode.VIDEO, it) }
    val openHomeSettings = {
        try { context.startActivity(viewModel.homeSettingsIntent()) } catch (_: ActivityNotFoundException) { }
    }

    val scroll = rememberScrollState()
    RightStickScroll(scroll)
    Column(
        Modifier
            .verticalScroll(scroll)
            .padding(horizontal = 32.dp, vertical = 8.dp)
            .widthIn(max = 720.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NexusColors.Glow)

        Section("Emuladores y ROMs") {
            Text(
                "Agrega tus carpetas de ROMs y elige con qué emulador se abre cada sistema.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
            Button(
                shape = NexusCutShape,
                onClick = onOpenEmulators,
                colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
            ) { Text("Configurar emuladores y carpetas") }
        }

        Section("Fondo de la app") {
            Text(
                "Elige qué se ve detrás de tus juegos: el fondo animado de Nexus, uno oscuro y quieto, " +
                    "una imagen tuya o un video en bucle (sin sonido; se pausa al salir de la app).",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
            val current = background.effectiveMode
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BackgroundMode.entries.forEach { mode ->
                    val onClick = {
                        when (mode) {
                            BackgroundMode.IMAGE -> pickImage.launch(arrayOf("image/*"))
                            BackgroundMode.VIDEO -> pickVideo.launch(arrayOf("video/*"))
                            else -> viewModel.setBackground(mode)
                        }
                    }
                    val label = when {
                        mode == current && (mode == BackgroundMode.IMAGE || mode == BackgroundMode.VIDEO) -> "✓ ${mode.label} · cambiar"
                        mode == current -> "✓ ${mode.label}"
                        mode == BackgroundMode.IMAGE -> "Elegir imagen…"
                        mode == BackgroundMode.VIDEO -> "Elegir video…"
                        else -> mode.label
                    }
                    if (mode == current) {
                        Button(
                            shape = NexusCutShape,
                            onClick = onClick,
                            colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
                        ) { Text(label) }
                    } else {
                        OutlinedButton(shape = NexusCutShape, onClick = onClick) { Text(label, color = NexusColors.TextPrimary) }
                    }
                }
            }
            if (current == BackgroundMode.VIDEO) {
                Text(
                    "Consejo: un video corto (10–30 s) y de poca resolución gasta menos batería.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexusColors.TextMuted,
                )
            }
        }

        Section("Modo consola (launcher)") {
            Text(
                "Usa Nexus como pantalla de inicio del teléfono: al pulsar Inicio verás tu biblioteca. " +
                    "Aparece la pestaña Apps con el resto de tus aplicaciones. Puedes volver a tu inicio de siempre cuando quieras.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!launcherMode) {
                    Button(
                        shape = NexusCutShape,
                        onClick = { viewModel.setLauncherMode(true); openHomeSettings() },
                        colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
                    ) { Text("Activar y elegir Nexus") }
                } else {
                    OutlinedButton(shape = NexusCutShape, onClick = openHomeSettings) {
                        Text(if (isDefaultHome) "Cambiar pantalla de inicio" else "Elegir Nexus como inicio", color = NexusColors.TextPrimary)
                    }
                    OutlinedButton(shape = NexusCutShape, onClick = { viewModel.setLauncherMode(false) }) {
                        Text("Desactivar", color = NexusColors.Warning)
                    }
                }
            }
            if (launcherMode) {
                Text(
                    if (isDefaultHome) "✓ Nexus es tu pantalla de inicio." else "Modo activo, pero tu inicio sigue siendo otro launcher.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isDefaultHome) NexusColors.Glow else NexusColors.TextMuted,
                )
            }
        }

        Section("Copia de seguridad") {
            Text(
                "Guarda favoritos, ocultos, tiempo jugado, partidas y emuladores elegidos en un archivo. " +
                    "No incluye tu API key ni las carpetas de ROMs (hay que volver a agregarlas en otro teléfono).",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    shape = NexusCutShape,
                    onClick = { exportLauncher.launch("nexus-backup-${LocalDate.now()}.json") },
                    enabled = !busy,
                ) { Text("Exportar", color = NexusColors.TextPrimary) }
                OutlinedButton(
                    shape = NexusCutShape,
                    onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                    enabled = !busy,
                ) { Text("Restaurar", color = NexusColors.TextPrimary) }
            }
        }

        Section("Mando") {
            Text(
                "D-pad o stick: moverte · A: abrir · B: atrás · L1/R1: cambiar pestaña (da la vuelta) · L2/R2: tamaño de carátulas · " +
                    "palanca derecha: arriba/abajo desplaza la pantalla y a los lados pasa el carrusel · X: favorito · Y: buscar · Start: inicio · Select: pausar o reanudar la música. " +
                    "Los botones en pantalla se dibujan como los de tu mando (PlayStation, Xbox o genérico).",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
            ControllerAlertsSetting(viewModel)
        }

        Section("Biblioteca") {
            Text(
                "La biblioteca se actualiza sola cada vez que abres la app. También puedes forzarlo.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
            OutlinedButton(shape = NexusCutShape, onClick = viewModel::rescan, enabled = !busy) {
                Text("Volver a escanear juegos", color = NexusColors.TextPrimary)
            }
        }

        Section("Carátulas · SteamGridDB") {
            Text(
                if (hasKey) "✓ API key guardada. Las carátulas se descargan automáticamente."
                else "Las ROMs ya reciben carátula sin hacer nada (colección libre de libretro). " +
                    "Para juegos de Android, banners y logos: crea una cuenta gratis en steamgriddb.com, " +
                    "copia tu API key desde Preferencias → API y pégala aquí.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasKey) NexusColors.Glow else NexusColors.TextSecondary,
            )
            OutlinedSecureTextField(
                state = keyState,
                label = { Text(if (hasKey) "Reemplazar API key" else "API key") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    shape = NexusCutShape,
                    onClick = { viewModel.saveApiKey(keyState.text.toString()); keyState.clearText() },
                    enabled = !busy && keyState.text.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
                ) { Text("Guardar") }
                OutlinedButton(shape = NexusCutShape, onClick = viewModel::downloadArtwork, enabled = !busy && hasKey) {
                    Text("Descargar carátulas ahora", color = NexusColors.TextPrimary)
                }
                if (hasKey) {
                    OutlinedButton(shape = NexusCutShape, onClick = { viewModel.saveApiKey("") }, enabled = !busy) {
                        Text("Quitar", color = NexusColors.Danger)
                    }
                }
            }
        }

        Section("Acerca de") {
            Text(
                "Nexus Library ${appVersion(context)}",
                style = MaterialTheme.typography.titleMedium,
                color = NexusColors.TextPrimary,
            )
            Text(
                "Privacidad: Nexus no tiene cuentas, anuncios ni analíticas, y no envía datos tuyos a ningún servidor. " +
                    "Tu biblioteca, tiempos y ajustes se quedan en el teléfono. Solo se conecta a internet para buscar " +
                    "descripciones en Wikipedia (envía el nombre del juego) y carátulas en SteamGridDB (el nombre " +
                    "del juego y tu API key). Las descripciones son de Wikipedia, con licencia CC BY-SA.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
        }
    }
}

/** “Avisar al conectar un control”: al activarlo pide los permisos que falten (Bluetooth y notificaciones). */
@Composable
private fun ControllerAlertsSetting(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val on by viewModel.controllerAlertsOn.collectAsStateWithLifecycle()
    var missing by remember { mutableStateOf(viewModel.missingControllerPermissions()) }
    var asked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        missing = viewModel.missingControllerPermissions()
        onPauseOrDispose { }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asked = true
        missing = viewModel.missingControllerPermissions()
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Avisar al conectar un control", style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
            Text(
                "Al conectar un control por Bluetooth o USB te sale un aviso para abrir Nexus o activar el modo juego. " +
                    "No aparece si ya estás en Nexus o jugando.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
        }
        Switch(
            checked = on,
            onCheckedChange = { enable ->
                viewModel.setControllerAlerts(enable)
                if (enable && missing.isNotEmpty()) request.launch(missing.toTypedArray())
            },
            colors = nexusSwitchColors(),
        )
    }
    if (on && missing.isNotEmpty()) {
        val bluetooth = Manifest.permission.BLUETOOTH_CONNECT in missing
        val notifications = Manifest.permission.POST_NOTIFICATIONS in missing
        Text(
            when {
                bluetooth && notifications -> "Faltan permisos: “Dispositivos cercanos” (para ver los controles Bluetooth) y notificaciones."
                bluetooth -> "Falta el permiso “Dispositivos cercanos”: sin él solo se detectan los controles USB."
                else -> "Faltan las notificaciones: sin ellas no te puede avisar."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = NexusColors.Warning,
        )
        OutlinedButton(
            shape = NexusCutShape,
            onClick = {
                if (!asked) {
                    request.launch(missing.toTypedArray())
                } else {
                    // Ya se negó una vez: Android no vuelve a preguntar, hay que darlo en la ficha de la app.
                    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    try { context.startActivity(details) } catch (_: ActivityNotFoundException) { }
                }
            },
        ) { Text(if (asked) "Abrir permisos de Nexus" else "Conceder", color = NexusColors.Warning) }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(NexusColors.Surface.copy(alpha = 0.7f))
            .padding(PaddingValues(20.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, color = NexusColors.TextSecondary)
        content()
    }
}

private fun appVersion(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
