package com.hiittimer.app.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hiittimer.app.domain.model.WorkoutConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PresetRepositoryTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: PresetRepository

    private val config = WorkoutConfig(sets = 5, prepSeconds = 10, workSeconds = 30, restSeconds = 15)

    @Before
    fun setUp() {
        database =
            Room
                .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository = PresetRepository(database.presetDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `saving a duplicate name yields NameConflict`() =
        runTest {
            val first = repository.create("Sprint", config)
            assertTrue(first is PresetSaveResult.Success)

            val second = repository.create("Sprint", config)
            assertEquals(PresetSaveResult.NameConflict, second)
        }

    @Test
    fun `rename re-validates uniqueness excluding self`() =
        runTest {
            repository.create("Sprint", config)
            val enduranceResult = repository.create("Endurance", config) as PresetSaveResult.Success
            val enduranceEntity =
                database
                    .presetDao()
                    .observeAll()
                    .first()
                    .first { it.id == enduranceResult.id }

            val selfRename = repository.rename(enduranceEntity, "Endurance")
            assertTrue(selfRename is PresetSaveResult.Success)

            val conflictingRename = repository.rename(enduranceEntity, "Sprint")
            assertEquals(PresetSaveResult.NameConflict, conflictingRename)
        }
}
