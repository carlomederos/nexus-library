package dev.nexus.library.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.ui.common.CollectMessages

@Composable
fun SettingsScreen(onOpenEmulators: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val hasKey by viewModel.hasApiKey.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    CollectMessages(viewModel.messages)
    val keyState = rememberTextFieldState()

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
                onClick = onOpenEmulators,
                colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
            ) { Text("Configurar emuladores y carpetas") }
        }

        Section("Biblioteca") {
            Text(
                "La biblioteca se actualiza sola cada vez que abres la app. También puedes forzarlo.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
            OutlinedButton(onClick = viewModel::rescan, enabled = !busy) {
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
                    onClick = { viewModel.saveApiKey(keyState.text.toString()); keyState.clearText() },
                    enabled = !busy && keyState.text.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
                ) { Text("Guardar") }
                OutlinedButton(onClick = viewModel::downloadArtwork, enabled = !busy && hasKey) {
                    Text("Descargar carátulas ahora", color = NexusColors.TextPrimary)
                }
                if (hasKey) {
                    OutlinedButton(onClick = { viewModel.saveApiKey("") }, enabled = !busy) {
                        Text("Quitar", color = NexusColors.Danger)
                    }
                }
            }
        }

        Section("Próximamente") {
            Text(
                "Game Booster: no molestar, brillo fijo y modo rendimiento al jugar (Fase 3).",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextMuted,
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
