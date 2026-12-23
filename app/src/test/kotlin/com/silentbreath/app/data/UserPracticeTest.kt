package com.silentbreath.app.data

import com.silentbreath.app.R
import com.silentbreath.app.audio.SessionPhaseFinder
import com.silentbreath.app.model.BreathPhase
import com.silentbreath.app.model.BreathPhaseType
import com.silentbreath.app.model.PracticeCategory
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.model.PracticeLengthMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserPracticeTest {

    @Test
    fun userPractice_withAllFourPhases_computesCyclesAndDurationCorrectly() {
        val phases = CustomPracticeRepository.buildPhases(
            inhaleTenths = 40,
            holdInTenths = 40,
            exhaleTenths = 40,
            holdOutTenths = 40
        )
        assertEquals(4, phases.size)

        val (cycles, mins, totalSecs) = CustomPracticeRepository.computeCyclesAndDuration(
            phases = phases,
            lengthMode = PracticeLengthMode.CYCLES,
            requestedCycles = 10,
            requestedMinutes = 5
        )
        assertEquals(10, cycles)
        assertEquals(160, totalSecs) // (16s * 10 = 160s)
        assertEquals(3, mins)

        val practice = PracticeItem(
            id = "custom_test_4phases",
            number = 1,
            customTitle = "Box 4x4",
            durationMinutes = mins,
            totalDurationSeconds = totalSecs,
            cycles = cycles,
            category = PracticeCategory.MY_PRACTICES,
            phases = phases,
            isCustom = true
        )
        assertEquals("Box 4x4", practice.customTitle)
        assertEquals(4, practice.phases.size)
        assertEquals(0, SessionPhaseFinder.findNextNonZeroPhaseIndex(practice.phases, 0))
    }

    @Test
    fun userPractice_withZeroSecondPhase_skipsZeroPhaseCleanly() {
        val phases = CustomPracticeRepository.buildPhases(
            inhaleTenths = 40,
            holdInTenths = 0,  // 0s phase
            exhaleTenths = 40,
            holdOutTenths = 0   // 0s phase
        )
        assertEquals(4, phases.size)
        val nonZeroPhases = phases.filter { it.durationTenths > 0 }
        assertEquals(2, nonZeroPhases.size)

        assertEquals(0, SessionPhaseFinder.findNextNonZeroPhaseIndex(phases, 0))
        assertEquals(2, SessionPhaseFinder.findNextNonZeroPhaseIndex(phases, 1))
        assertNull(SessionPhaseFinder.findNextNonZeroPhaseIndex(phases, 3))
    }

    @Test
    fun userPractice_withOnlyOnePhase_handlesSinglePhaseWithoutErrors() {
        val phases = CustomPracticeRepository.buildPhases(
            inhaleTenths = 50,
            holdInTenths = 0,
            exhaleTenths = 0,
            holdOutTenths = 0
        )
        val nonZeroPhases = phases.filter { it.durationTenths > 0 }
        assertEquals(1, nonZeroPhases.size)
        assertEquals(BreathPhaseType.INHALE, nonZeroPhases[0].type)

        val (cycles, mins, totalSecs) = CustomPracticeRepository.computeCyclesAndDuration(
            phases = phases,
            lengthMode = PracticeLengthMode.CYCLES,
            requestedCycles = 5,
            requestedMinutes = 1
        )
        assertEquals(5, cycles)
        assertEquals(25, totalSecs) // (5s * 5 = 25s)

        val practice = PracticeItem(
            id = "custom_test_1phase",
            number = 2,
            customTitle = "Single Inhale",
            durationMinutes = mins,
            totalDurationSeconds = totalSecs,
            cycles = cycles,
            category = PracticeCategory.MY_PRACTICES,
            phases = phases,
            isCustom = true
        )
        assertNotNull(practice)
        assertEquals(0, SessionPhaseFinder.findNextNonZeroPhaseIndex(practice.phases, 0))
        assertNull(SessionPhaseFinder.findNextNonZeroPhaseIndex(practice.phases, 1))
    }

    @Test
    fun userPractice_withDecimalDuration_handles4Point5Seconds() {
        val phases = CustomPracticeRepository.buildPhases(
            inhaleTenths = 45, // 4.5 seconds
            holdInTenths = 0,
            exhaleTenths = 45, // 4.5 seconds
            holdOutTenths = 0
        )
        val inhale = phases.first { it.type == BreathPhaseType.INHALE }
        assertEquals(4.5, inhale.durationSeconds, 0.01)

        val (cycles, mins, totalSecs) = CustomPracticeRepository.computeCyclesAndDuration(
            phases = phases,
            lengthMode = PracticeLengthMode.CYCLES,
            requestedCycles = 10,
            requestedMinutes = 2
        )
        assertEquals(10, cycles)
        assertEquals(90, totalSecs) // 9.0s * 10 = 90s
        assertEquals(2, mins)
    }

    @Test
    fun userPractice_withMinutesBasedLength_computesCyclesFromTargetMinutes() {
        val phases = CustomPracticeRepository.buildPhases(
            inhaleTenths = 40,
            holdInTenths = 70,
            exhaleTenths = 80,
            holdOutTenths = 0
        ) // 19s per cycle = 190 tenths

        val (cycles, mins, totalSecs) = CustomPracticeRepository.computeCyclesAndDuration(
            phases = phases,
            lengthMode = PracticeLengthMode.MINUTES,
            requestedCycles = 1,
            requestedMinutes = 5 // 300 seconds target
        )
        assertEquals(5, mins)
        assertTrue("Expected ~16 cycles for 5 minutes with 19s cycle", cycles in 15..17)
        assertTrue("Expected total duration around 300 seconds", totalSecs in 280..320)
    }
}
