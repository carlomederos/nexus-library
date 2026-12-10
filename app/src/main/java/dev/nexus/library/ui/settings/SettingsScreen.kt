package dev.nexus.library.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.nexus.library.core.designsystem.theme.NexusColors

@Composable
fun SettingsScreen() {
    Column(Modifier.padding(32.dp)) {
        Text("Ajustes", style = MaterialTheme.typography.headlineMedium, color = NexusColors.TextPrimary)
        Text(
            "Aquí irán las carpetas de ROMs, los emuladores, las cuentas de carátulas y el Game Booster.",
            style = MaterialTheme.typography.bodyLarge,
            color = NexusColors.TextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
