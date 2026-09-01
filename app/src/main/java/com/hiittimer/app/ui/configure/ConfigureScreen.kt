package com.hiittimer.app.ui.configure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hiittimer.app.domain.model.ConfigField
import com.hiittimer.app.domain.model.WorkoutConfig

@Composable
fun ConfigureScreen(
    viewModel: ConfigureViewModel,
    onStart: (WorkoutConfig) -> Unit,
    onOpenPresets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = "Configure workout", style = MaterialTheme.typography.headlineSmall)

        LabeledNumberField(
            label = "Sets",
            value = uiState.sets,
            onValueChange = viewModel::onSetsChanged,
            isError = uiState.invalidField == ConfigField.SETS,
            errorMessage = uiState.invalidFieldMessage.takeIf { uiState.invalidField == ConfigField.SETS },
            testTag = "sets_field",
        )
        LabeledNumberField(
            label = "Preparation (seconds)",
            value = uiState.prepSeconds,
            onValueChange = viewModel::onPrepSecondsChanged,
            isError = uiState.invalidField == ConfigField.PREP_SECONDS,
            errorMessage = uiState.invalidFieldMessage.takeIf { uiState.invalidField == ConfigField.PREP_SECONDS },
            testTag = "prep_field",
        )
        LabeledNumberField(
            label = "Work (seconds)",
            value = uiState.workSeconds,
            onValueChange = viewModel::onWorkSecondsChanged,
            isError = uiState.invalidField == ConfigField.WORK_SECONDS,
            errorMessage = uiState.invalidFieldMessage.takeIf { uiState.invalidField == ConfigField.WORK_SECONDS },
            testTag = "work_field",
        )
        LabeledNumberField(
            label = "Rest (seconds)",
            value = uiState.restSeconds,
            onValueChange = viewModel::onRestSecondsChanged,
            isError = uiState.invalidField == ConfigField.REST_SECONDS,
            errorMessage = uiState.invalidFieldMessage.takeIf { uiState.invalidField == ConfigField.REST_SECONDS },
            testTag = "rest_field",
        )

        Button(
            onClick = {
                val config = viewModel.buildConfigOrNull() ?: return@Button
                viewModel.persistAsLastUsed(config)
                onStart(config)
            },
            enabled = uiState.startEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Start")
        }

        Button(
            onClick = onOpenPresets,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Presets")
        }
    }
}

@Composable
private fun LabeledNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    errorMessage: String?,
    testTag: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = isError,
        supportingText = { if (isError && errorMessage != null) Text(errorMessage) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(testTag),
    )
}
