package dev.nexus.library.ui.emulators

import dev.nexus.library.ui.common.RightStickScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nexus.library.core.data.sync.RomFolder
import dev.nexus.library.core.designsystem.component.NexusCutShape
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.model.Platform
import dev.nexus.library.ui.common.CollectMessages
import dev.nexus.library.ui.common.relativeTimeEs

@Composable
fun EmulatorsScreen(onBack: () -> Unit, viewModel: EmulatorsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    CollectMessages(viewModel.messages)
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    var pendingFolder by remember { mutableStateOf<Uri?>(null) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        pendingFolder = uri
    }

    pendingFolder?.let { uri ->
        FolderPlatformDialog(
            onPick = { platformId ->
                pendingFolder = null
                viewModel.addFolder(uri, platformId)
            },
            onDismiss = { pendingFolder = null },
        )
    }

    val list = rememberLazyListState()
    RightStickScroll(list)
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) {
                    Text("‹  Volver", color = NexusColors.TextSecondary, style = MaterialTheme.typography.titleMedium)
                }
                Text("Emuladores y ROMs", style = MaterialTheme.typography.titleLarge, color = NexusColors.TextPrimary)
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NexusColors.Glow)
        }

        item { SectionTitle("Carpetas de ROMs") }
        item {
            Text(
                "Elige la carpeta donde guardas tus juegos. Lo ideal es una subcarpeta por sistema " +
                    "(ROMs/snes, ROMs/ps2, ROMs/psp…): así se reconocen hasta los formatos compartidos como .iso o .chd.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
        }
        items(state.folders, key = { it.uri }) { folder -> FolderRow(folder, onRemove = { viewModel.removeFolder(folder) }) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    shape = NexusCutShape,
                    onClick = { pickFolder.launch(null) },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
                ) { Text("+ Agregar carpeta") }
                if (state.folders.isNotEmpty()) {
                    OutlinedButton(shape = NexusCutShape, onClick = viewModel::rescan, enabled = !busy) {
                        Text("Escanear ahora", color = NexusColors.TextPrimary)
                    }
                }
            }
        }

        item { SectionTitle("Sistemas") }
        items(state.systems, key = { it.platform.id }) { row ->
            SystemCard(
                row = row,
                onSelect = { viewModel.setDefault(row.platform.id, it) },
                playStoreRetroArch = viewModel.isPlayStoreRetroArch(row.selected),
                onInstall = { option ->
                    val intent = viewModel.installIntent(option)
                    if (intent != null) {
                        try { context.startActivity(intent) } catch (_: ActivityNotFoundException) { }
                    }
                },
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = NexusColors.TextSecondary,
        modifier = Modifier.padding(top = 16.dp),
    )
}

@Composable
private fun FolderRow(folder: RomFolder, onRemove: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NexusColors.Surface.copy(alpha = 0.7f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("📁 ${folder.displayName}", style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
            val system = folder.platformId?.let { Platform.byId(it)?.name } ?: "Varios sistemas"
            val scanned = folder.lastScanAt?.let { "escaneada " + relativeTimeEs(it, System.currentTimeMillis()) } ?: "sin escanear"
            Text("$system · $scanned", style = MaterialTheme.typography.bodyMedium, color = NexusColors.TextMuted)
        }
        TextButton(onClick = onRemove) { Text("Quitar", color = NexusColors.Danger) }
    }
}

@Composable
private fun SystemCard(
    row: SystemRow,
    onSelect: (String) -> Unit,
    playStoreRetroArch: Boolean,
    onInstall: (dev.nexus.library.launcher.emulator.EmulatorOption) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var guideOpen by remember { mutableStateOf(false) }
    if (guideOpen) {
        GuideDialog(
            guides = EmulatorGuides.forEmulator(row.selected?.template?.id ?: row.options.firstOrNull()?.template?.id.orEmpty(), row.platform.id),
            warning = if (playStoreRetroArch) PLAY_STORE_RETROARCH_WARNING else null,
            onDismiss = { guideOpen = false },
        )
    }
    val installed = row.options.filter { it.isInstalled }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NexusColors.Surface.copy(alpha = if (row.romCount > 0) 0.85f else 0.4f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.platform.name, style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
            Text(
                if (row.romCount == 1) "1 juego" else "${row.romCount} juegos",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextMuted,
            )
            if (playStoreRetroArch) {
                Text("⚠ RetroArch de Play Store: no abrirá juegos. Toca “Guía”.", style = MaterialTheme.typography.bodySmall, color = NexusColors.Warning)
            }
        }
        TextButton(onClick = { guideOpen = true }) { Text("Guía", color = NexusColors.GlowCyan) }
        if (installed.isEmpty()) {
            val suggestion = row.options.firstOrNull()
            if (suggestion != null) {
                val canInstall = suggestion.template.storePackage != null || suggestion.template.website != null
                OutlinedButton(shape = NexusCutShape, onClick = { onInstall(suggestion) }, enabled = canInstall) {
                    Text(
                        if (suggestion.template.storePackage != null) "Instalar ${suggestion.template.name}"
                        else "${suggestion.template.name} (desde su web)",
                        color = NexusColors.Warning,
                    )
                }
            }
        } else {
            Box {
                OutlinedButton(shape = NexusCutShape, onClick = { menuOpen = true }, enabled = installed.size > 1) {
                    Text(
                        (row.selected?.displayName ?: "—") + if (installed.size > 1) "  ▾" else "",
                        color = NexusColors.Glow,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    installed.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.displayName) },
                            onClick = {
                                menuOpen = false
                                onSelect(option.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Tras elegir una carpeta: ¿contiene un solo sistema o varios (con subcarpetas)? */
@Composable
private fun FolderPlatformDialog(onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Qué hay en esta carpeta?") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                item { DialogOption("Varios sistemas (detectar por subcarpetas)", highlighted = true) { onPick(null) } }
                items(Platform.EMULATED, key = { it.id }) { p -> DialogOption("Solo ${p.name}") { onPick(p.id) } }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun DialogOption(label: String, highlighted: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.titleMedium,
        color = if (highlighted) NexusColors.Glow else NexusColors.TextPrimary,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
    )
}
