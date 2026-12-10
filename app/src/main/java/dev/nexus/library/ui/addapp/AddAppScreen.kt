package dev.nexus.library.ui.addapp

import dev.nexus.library.ui.common.RightStickScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.core.data.sync.LibrarySync
import dev.nexus.library.core.designsystem.image.AppIcon
import dev.nexus.library.core.designsystem.theme.NexusColors
import dev.nexus.library.scanner.android.AppKind
import dev.nexus.library.scanner.android.InstalledApp
import dev.nexus.library.ui.common.CollectMessages
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AddAppViewModel @Inject constructor(
    private val librarySync: LibrarySync,
    private val repository: GameRepository,
) : ViewModel() {
    private val apps = MutableStateFlow<List<InstalledApp>?>(null)
    val query = MutableStateFlow("")

    val visibleApps = combine(apps, query) { list, q ->
        list?.filter { q.isBlank() || it.label.contains(q.trim(), ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            val inLibrary = repository.observeLibrary().first().map { it.id }.toSet()
            apps.value = librarySync.appsNotInLibrary(inLibrary)
        }
    }

    fun add(app: InstalledApp) {
        viewModelScope.launch {
            librarySync.addManually(app)
            apps.update { list -> list?.filterNot { it.packageName == app.packageName } }
            _messages.send("${app.label} agregado a la biblioteca")
        }
    }
}

/** Lista todas las apps que no están en la biblioteca para marcarlas como juego a mano. */
@Composable
fun AddAppScreen(onBack: () -> Unit, viewModel: AddAppViewModel = hiltViewModel()) {
    val apps by viewModel.visibleApps.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    CollectMessages(viewModel.messages)

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 32.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) {
                Text("‹  Volver", color = NexusColors.TextSecondary, style = MaterialTheme.typography.titleMedium)
            }
            Text("Agregar app como juego", style = MaterialTheme.typography.titleLarge, color = NexusColors.TextPrimary)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.query.value = it },
            placeholder = { Text("Buscar app") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NexusColors.Glow)
            }
        } else {
            val listState = rememberLazyListState()
            RightStickScroll(listState)
            LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 32.dp)) {
                items(list, key = { it.packageName }) { app -> AppRow(app) { viewModel.add(app) } }
            }
        }
    }
}

@Composable
private fun AppRow(app: InstalledApp, onAdd: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onAdd)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AsyncImage(
            model = AppIcon(app.packageName),
            contentDescription = null,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
        )
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.titleMedium, color = NexusColors.TextPrimary)
            Text(
                if (app.kind == AppKind.GAME) "Juego oculto · toca para mostrarlo" else app.packageName,
                style = MaterialTheme.typography.bodyMedium,
                color = NexusColors.TextMuted,
            )
        }
        Text("+", style = MaterialTheme.typography.headlineMedium, color = NexusColors.Glow)
    }
}
