package dev.nexus.library.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nexus.library.core.data.repository.GameRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class StatsViewModel @Inject constructor(repository: GameRepository) : ViewModel() {
    private val zone = ZoneId.systemDefault()
    private val now = System.currentTimeMillis()

    val state: StateFlow<StatsUiState> = combine(
        repository.observeAllInstalled(),
        repository.observeSessionsSince(PlayStats.windowStart(now, zone)),
    ) { games, sessions -> PlayStats.build(games, sessions, System.currentTimeMillis(), zone) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())
}
