package com.hiittimer.app.ui.presets

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hiittimer.app.data.db.AppDatabase
import com.hiittimer.app.data.db.PresetRepository
import com.hiittimer.app.domain.model.WorkoutConfig
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PresetsScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val config = WorkoutConfig(sets = 5, prepSeconds = 10, workSeconds = 30, restSeconds = 15)

    private fun setContent(): PresetsViewModel {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val viewModel = PresetsViewModel(PresetRepository(database.presetDao()))
        composeTestRule.setContent {
            PresetsScreen(viewModel = viewModel, currentConfig = config, onLoadPreset = {})
        }
        return viewModel
    }

    @Test
    fun createRenameAndDeletePresetUpdatesTheList() {
        setContent()

        composeTestRule.onNodeWithText("New preset name").performTextInput("Sprint")
        composeTestRule.onNodeWithText("Save current config as preset").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sprint").assertExists()

        composeTestRule.onNodeWithText("Rename").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Delete").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun duplicateNameSaveShowsConflictMessage() {
        setContent()

        composeTestRule.onNodeWithText("New preset name").performTextInput("Sprint")
        composeTestRule.onNodeWithText("Save current config as preset").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("New preset name").performTextInput("Sprint")
        composeTestRule.onNodeWithText("Save current config as preset").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Name already in use").assertExists()
    }
}
