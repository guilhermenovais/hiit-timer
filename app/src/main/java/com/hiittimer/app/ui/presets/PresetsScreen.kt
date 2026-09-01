package com.hiittimer.app.ui.presets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hiittimer.app.data.db.WorkoutPresetEntity
import com.hiittimer.app.domain.model.WorkoutConfig

@Composable
fun PresetsScreen(
    viewModel: PresetsViewModel,
    currentConfig: WorkoutConfig?,
    onLoadPreset: (WorkoutPresetEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val presets by viewModel.presets.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    var newPresetName by remember { mutableStateOf("") }
    var renamingPreset by remember { mutableStateOf<WorkoutPresetEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Presets", style = MaterialTheme.typography.headlineSmall)

        if (currentConfig != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newPresetName,
                    onValueChange = { newPresetName = it },
                    label = { Text("New preset name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Button(
                onClick = {
                    if (newPresetName.isNotBlank()) {
                        viewModel.createFromConfig(newPresetName, currentConfig)
                        newPresetName = ""
                    }
                },
            ) { Text("Save current config as preset") }
        }

        errorMessage?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error)
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets, key = { it.id }) { preset ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = preset.name, modifier = Modifier.padding(top = 12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onLoadPreset(preset) }) { Text("Load") }
                        TextButton(onClick = {
                            renamingPreset = preset
                            renameText = preset.name
                        }) { Text("Rename") }
                        TextButton(onClick = { viewModel.delete(preset) }) { Text("Delete") }
                    }
                }
            }
        }
    }

    renamingPreset?.let { preset ->
        AlertDialog(
            onDismissRequest = { renamingPreset = null },
            title = { Text("Rename preset") },
            text = {
                OutlinedTextField(value = renameText, onValueChange = { renameText = it })
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rename(preset, renameText)
                    renamingPreset = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renamingPreset = null }) { Text("Cancel") }
            },
        )
    }
}
