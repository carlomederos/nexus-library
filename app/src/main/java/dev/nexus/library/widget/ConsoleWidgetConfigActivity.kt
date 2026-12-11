package dev.nexus.library.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.nexus.library.MainActivity
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.designsystem.component.NexusCutShape
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.core.designsystem.theme.NexusTheme
import dev.nexus.library.core.model.Platform
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Elegir la consola del widget: se abre al colocarlo (y al reconfigurarlo, en Android 12+) y al tocar el nombre
 * de la consola en el widget. Lista las consolas que tienes con cuántos juegos hay de cada una.
 */
@AndroidEntryPoint
class ConsoleWidgetConfigActivity : ComponentActivity() {

    @Inject lateinit var repository: GameRepository

    private class Option(val platform: Platform, val count: Int)

    private class Choices(val options: List<Option>, val current: String?)

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    /** Solo widgets “Juegos de una consola” de Nexus (la pantalla es pública porque el escritorio la abre). */
    private fun isConsoleWidget(id: Int): Boolean =
        id != AppWidgetManager.INVALID_APPWIDGET_ID &&
            AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider ==
            ComponentName(this, ConsoleWidgetReceiver::class.java)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Si se cierra sin elegir, el escritorio no coloca el widget (al cambiarla desde el widget no pasa nada).
        setResult(RESULT_CANCELED, result())
        if (!isConsoleWidget(appWidgetId)) {
            finish()
            return
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            NexusTheme {
                var choices by remember { mutableStateOf<Choices?>(null) }
                LaunchedEffect(Unit) { choices = loadChoices() }
                Picker(choices)
            }
        }
    }

    private fun result() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)

    private suspend fun loadChoices(): Choices {
        val counts = repository.observeLibrary().first().groupingBy { it.platformId }.eachCount()
        // Primero las consolas con más juegos; Android al final.
        val options = Platform.KNOWN.mapNotNull { p -> counts[p.id]?.let { Option(p, it) } }
            .sortedWith(compareBy<Option> { it.platform.id == Platform.ANDROID.id }.thenByDescending { it.count })
        val saved = runCatching {
            val glanceId = GlanceAppWidgetManager(this).getGlanceIdBy(appWidgetId)
            getAppWidgetState(this, PreferencesGlanceStateDefinition, glanceId)[CONSOLE_KEY]
        }.getOrNull()
        return Choices(options, saved ?: defaultConsole(counts))
    }

    private fun choose(platformId: String) {
        lifecycleScope.launch {
            try {
                val glanceId = GlanceAppWidgetManager(applicationContext).getGlanceIdBy(appWidgetId)
                setWidgetConsole(applicationContext, glanceId, platformId)
                setResult(RESULT_OK, result())
            } catch (e: IllegalArgumentException) {
                // El widget ya no existe (se quitó mientras esta pantalla estaba abierta).
                Log.w(WIDGET_TAG, "Widget de consola no encontrado", e)
            }
            finish()
        }
    }

    @Composable
    private fun Picker(choices: Choices?) {
        Column(
            Modifier
                .fillMaxSize()
                .background(NexusColors.Background)
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Text("WIDGET POR CONSOLA", style = MaterialTheme.typography.labelLarge, color = NexusColors.AccentSoft)
            Spacer(Modifier.height(6.dp))
            Text("Elige una consola", style = MaterialTheme.typography.headlineMedium, color = NexusColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                "El widget mostrará sus juegos; toca una portada para jugar. Para cambiarla, toca el nombre de la consola en el widget.",
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextSecondary,
            )
            Spacer(Modifier.height(20.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    choices == null -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = NexusColors.Glow)
                    choices.options.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            "Todavía no hay juegos en tu biblioteca. Agrega tus ROMs en Nexus (Ajustes → Emuladores y ROMs) y vuelve a colocar el widget.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = NexusColors.TextPrimary,
                        )
                        Button(
                            shape = NexusCutShape,
                            onClick = {
                                startActivity(Intent(this@ConsoleWidgetConfigActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                finish()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NexusColors.Glow, contentColor = NexusColors.Void),
                        ) { Text("Abrir Nexus") }
                    }
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(choices.options, key = { it.platform.id }) { option ->
                            OptionRow(option, selected = option.platform.id == choices.current) { choose(option.platform.id) }
                        }
                    }
                }
            }
            TextButton(onClick = ::finish, modifier = Modifier.align(Alignment.End)) {
                Text("Cancelar", color = NexusColors.TextSecondary)
            }
        }
    }

    @Composable
    private fun OptionRow(option: Option, selected: Boolean, onClick: () -> Unit) {
        val accent = Color(ConsoleStyle.accent(option.platform.id))
        val shape = RoundedCornerShape(16.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (selected) NexusColors.SurfaceHigh else NexusColors.Surface)
                .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else NexusColors.Outline, shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .widthIn(min = 64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(option.platform.shortName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(option.platform.name, style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary, maxLines = 1)
                Text(
                    if (option.count == 1) "1 juego" else "${option.count} juegos",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexusColors.TextSecondary,
                )
            }
            if (selected) {
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).background(accent), contentAlignment = Alignment.Center) {
                    Text("✓", color = NexusColors.Void, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
