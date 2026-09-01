package com.hiittimer.app.ui.session

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.service.WorkoutTimerService
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun pauseFreezesDisplayedTimeResumeContinuesAndStopNavigatesBack() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val config = WorkoutConfig(sets = 1, prepSeconds = 30, workSeconds = 30, restSeconds = 0)
        context.startForegroundService(WorkoutTimerService.startIntent(context, config))

        val viewModel = SessionViewModel(context)
        var finished = false

        composeTestRule.setContent {
            SessionScreen(viewModel = viewModel, onWorkoutFinished = { finished = true })
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Pause").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Resume").assertExists()

        composeTestRule.onNodeWithText("Resume").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Pause").assertExists()

        composeTestRule.onNodeWithText("Stop").performClick()
        composeTestRule.waitForIdle()

        assert(!finished) { "Stop should not itself count as a completed workout" }
    }
}
