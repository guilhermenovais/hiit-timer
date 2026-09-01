package com.hiittimer.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutConfigTest {
    @Test
    fun `zero sets is rejected`() {
        val error = WorkoutConfig(sets = 0, prepSeconds = 10, workSeconds = 30, restSeconds = 15).validate()
        assertEquals(ConfigField.SETS, error?.field)
    }

    @Test
    fun `zero work seconds is rejected`() {
        val error = WorkoutConfig(sets = 3, prepSeconds = 10, workSeconds = 0, restSeconds = 15).validate()
        assertEquals(ConfigField.WORK_SECONDS, error?.field)
    }

    @Test
    fun `zero prep seconds is accepted`() {
        val error = WorkoutConfig(sets = 3, prepSeconds = 0, workSeconds = 30, restSeconds = 15).validate()
        assertNull(error)
    }

    @Test
    fun `zero rest seconds is accepted`() {
        val error = WorkoutConfig(sets = 3, prepSeconds = 10, workSeconds = 30, restSeconds = 0).validate()
        assertNull(error)
    }
}
