package dev.nexus.library.ui.common

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import dev.nexus.library.launcher.LaunchResult
import kotlinx.coroutines.flow.Flow

fun LaunchResult.userMessage(): String? = when (this) {
    LaunchResult.Launched -> null
    LaunchResult.NotInstalled -> "Este juego ya no está instalado"
    is LaunchResult.NoEmulator ->
        "No hay emulador de $platformName instalado" + (suggestion?.let { " (recomendado: ${it.name})" } ?: "")
    is LaunchResult.NeedsRealPath ->
        "$emulatorName necesita la ROM en la memoria interna o en una SD con ruta accesible"
    is LaunchResult.Failed -> "No se pudo abrir: $reason"
}

/** Muestra como Toast los mensajes puntuales que emite un ViewModel. */
@Composable
fun CollectMessages(messages: Flow<String>) {
    val context = LocalContext.current
    LaunchedEffect(messages) {
        messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
}
