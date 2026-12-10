package dev.nexus.library.ui.emulators

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import dev.nexus.library.core.designsystem.theme.NexusColors

/** Muestra las guías paso a paso; [warning] va arriba destacado (p. ej. RetroArch de Play Store). */
@Composable
fun GuideDialog(guides: List<EmulatorGuide>, warning: String?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.8f).widthIn(max = 760.dp),
        containerColor = NexusColors.Surface,
        title = { Text(guides.firstOrNull()?.title ?: "Guía", color = NexusColors.TextPrimary) },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                warning?.let {
                    Text(
                        "⚠ $it",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexusColors.Warning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NexusColors.Warning.copy(alpha = 0.12f))
                            .padding(12.dp),
                    )
                }
                guides.forEachIndexed { i, guide ->
                    if (i > 0) Text(guide.title, style = MaterialTheme.typography.titleLarge, color = NexusColors.TextPrimary, modifier = Modifier.padding(top = 8.dp))
                    Text(guide.intro, style = MaterialTheme.typography.bodyMedium, color = NexusColors.TextSecondary)
                    guide.steps.forEach { step ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(NexusColors.SurfaceHigh)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(step.title, style = MaterialTheme.typography.titleSmall, color = NexusColors.Glow)
                            Text(step.detail, style = MaterialTheme.typography.bodyMedium, color = NexusColors.TextPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Entendido", color = NexusColors.Glow) } },
    )
}

const val PLAY_STORE_RETROARCH_WARNING =
    "Tu RetroArch es el de Play Store: esa versión no puede abrir juegos desde Nexus (se queda en negro). " +
        "Sigue el paso 1 para cambiarlo por el de su web."
