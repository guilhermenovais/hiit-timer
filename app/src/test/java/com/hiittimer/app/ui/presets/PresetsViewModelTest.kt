package com.hiittimer.app.ui.presets

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hiittimer.app.data.db.AppDatabase
import com.hiittimer.app.data.db.PresetRepository
import com.hiittimer.app.domain.model.WorkoutConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PresetsViewModelTest {
    private lateinit var database: AppDatabase
    private lateinit var viewModel: PresetsViewModel
    private val config = WorkoutConfig(sets = 5, prepSeconds = 10, workSeconds = 30, restSeconds = 15)
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        database =
            Room
                .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
                .allowMainThreadQueries()
                .setQueryExecutor(dispatcher.asExecutor())
                .setTransactionExecutor(dispatcher.asExecutor())
                .build()
        viewModel = PresetsViewModel(PresetRepository(database.presetDao()))
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `saving a duplicate preset name surfaces an error and does not create a second entry`() =
        runTest(dispatcher) {
            viewModel.createFromConfig("Sprint", config)
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(viewModel.errorMessage.value)

            viewModel.createFromConfig("Sprint", config)
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals("Name already in use", viewModel.errorMessage.value)
            assertEquals(
                1,
                database
                    .presetDao()
                    .observeAll()
                    .first()
                    .size,
            )
        }

    @Test
    fun `rename re-validates uniqueness excluding the preset being renamed`() =
        runTest(dispatcher) {
            viewModel.createFromConfig("Sprint", config)
            viewModel.createFromConfig("Endurance", config)
            dispatcher.scheduler.advanceUntilIdle()

            val endurance =
                database
                    .presetDao()
                    .observeAll()
                    .first()
                    .first { it.name == "Endurance" }

            viewModel.rename(endurance, "Endurance")
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(viewModel.errorMessage.value)

            viewModel.rename(endurance, "Sprint")
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals("Name already in use", viewModel.errorMessage.value)
        }
}
