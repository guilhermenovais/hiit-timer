package com.hiittimer.app.domain.timer

import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.model.WorkoutPhaseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseSequencerTest {
    @Test
    fun `five sets produces prep then alternating work-rest ending on final work`() {
        val config = WorkoutConfig(sets = 5, prepSeconds = 10, workSeconds = 30, restSeconds = 15)
        val phases = PhaseSequencer.buildPhases(config)

        val expectedTypes =
            listOf(
                WorkoutPhaseType.PREPARATION,
                WorkoutPhaseType.WORK,
                WorkoutPhaseType.REST,
                WorkoutPhaseType.WORK,
                WorkoutPhaseType.REST,
                WorkoutPhaseType.WORK,
                WorkoutPhaseType.REST,
                WorkoutPhaseType.WORK,
                WorkoutPhaseType.REST,
                WorkoutPhaseType.WORK,
            )
        assertEquals(expectedTypes, phases.map { it.type })
        assertEquals(10, phases.size)

        val finalWorkFlags = phases.filter { it.type == WorkoutPhaseType.WORK }.map { it.isFinalWork }
        assertEquals(listOf(false, false, false, false, true), finalWorkFlags)
    }

    @Test
    fun `one set produces prep then a single work phase with no rest`() {
        val config = WorkoutConfig(sets = 1, prepSeconds = 10, workSeconds = 30, restSeconds = 15)
        val phases = PhaseSequencer.buildPhases(config)

        assertEquals(listOf(WorkoutPhaseType.PREPARATION, WorkoutPhaseType.WORK), phases.map { it.type })
        assertTrue(phases.last().isFinalWork)
        assertTrue(phases.none { it.type == WorkoutPhaseType.REST })
    }

    @Test
    fun `zero prep seconds still yields a preparation phase with zero duration`() {
        val config = WorkoutConfig(sets = 2, prepSeconds = 0, workSeconds = 20, restSeconds = 10)
        val phases = PhaseSequencer.buildPhases(config)

        val prep = phases.first()
        assertEquals(WorkoutPhaseType.PREPARATION, prep.type)
        assertEquals(0, prep.durationSeconds)
    }
}
