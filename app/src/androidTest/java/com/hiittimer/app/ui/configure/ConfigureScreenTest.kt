package com.hiittimer.app.ui.configure

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hiittimer.app.data.prefs.LastUsedConfigStore
import com.hiittimer.app.domain.model.WorkoutConfig
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private class FakeLastUsedConfigStore : LastUsedConfigStore {
    override val config: kotlinx.coroutines.flow.Flow<WorkoutConfig?> = MutableStateFlow(null)

    override suspend fun save(config: WorkoutConfig) {}
}

@RunWith(AndroidJUnit4::class)
class ConfigureScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun setContent(): ConfigureViewModel {
        val viewModel = ConfigureViewModel(FakeLastUsedConfigStore())
        composeTestRule.setContent {
            ConfigureScreen(viewModel = viewModel, onStart = {}, onOpenPresets = {})
        }
        return viewModel
    }

    @Test
    fun zeroSetsDisablesStartAndSurfacesTheInvalidField() {
        setContent()

        composeTestRule.onNodeWithTag("sets_field").performTextClearance()
        composeTestRule.onNodeWithTag("sets_field").performTextInput("0")

        composeTestRule.onNodeWithText("Start").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Number of sets must be at least 1").assertExists()
    }

    @Test
    fun zeroWorkSecondsDisablesStartAndSurfacesTheInvalidField() {
        setContent()

        composeTestRule.onNodeWithTag("work_field").performTextClearance()
        composeTestRule.onNodeWithTag("work_field").performTextInput("0")

        composeTestRule.onNodeWithText("Start").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Work time must be greater than 0").assertExists()
    }

    @Test
    fun validInputEnablesStart() {
        setContent()
        composeTestRule.onNodeWithText("Start").assertIsEnabled()
    }
}
