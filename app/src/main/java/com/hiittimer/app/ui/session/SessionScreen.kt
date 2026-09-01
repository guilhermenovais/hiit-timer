package com.hiittimer.app.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hiittimer.app.domain.model.SessionStatus
import com.hiittimer.app.domain.model.WorkoutPhaseType

@Composable
fun SessionScreen(
    viewModel: SessionViewModel,
    onWorkoutFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.sessionState.collectAsState()

    LaunchedEffect(viewModel) { viewModel.bindIfNeeded() }
    LaunchedEffect(state.status) {
        if (state.status == SessionStatus.COMPLETE) onWorkoutFinished()
    }

    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val phaseLabel =
            when (state.currentPhaseType) {
                WorkoutPhaseType.PREPARATION -> "Get ready"
                WorkoutPhaseType.WORK -> "Work"
                WorkoutPhaseType.REST -> "Rest"
                null -> "—"
            }
        Text(text = phaseLabel, style = MaterialTheme.typography.headlineMedium)
        Text(text = "${state.remainingSeconds}s", style = MaterialTheme.typography.displayLarge)
        state.currentSetNumber?.let {
            Text(text = "Set $it / ${state.totalSets}", style = MaterialTheme.typography.bodyLarge)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            when (state.status) {
                SessionStatus.RUNNING -> Button(onClick = viewModel::pause) { Text("Pause") }
                SessionStatus.PAUSED -> Button(onClick = viewModel::resume) { Text("Resume") }
                else -> {}
            }
            Button(onClick = viewModel::stop) { Text("Stop") }
        }
    }
}
