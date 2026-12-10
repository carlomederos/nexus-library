package dev.nexus.library.ui.settings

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
    val openHomeSettings = {
        try { context.startActivity(viewModel.homeSettingsIntent()) } catch (_: ActivityNotFoundException) { }
    }

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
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
                "D-pad o stick: moverte · A: abrir · B: atrás · L1/R1: cambiar pestaña · Y: buscar · Start: inicio",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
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
                else "Crea una cuenta gratis en steamgriddb.com y copia tu API key desde " +
                    "Preferencias → API. Pégala aquí para descargar carátulas, banners y logos.",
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
