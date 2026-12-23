package com.silentbreath.app.audio

import com.silentbreath.app.R
import com.silentbreath.app.data.PhaseSoundConfig
import com.silentbreath.app.data.SoundMixerSettings
import com.silentbreath.app.model.BreathPhase
import com.silentbreath.app.model.BreathPhaseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundConfigAndPhaseTest {

    @Test
    fun soundLibrary_containsUniqueIdsAndExpectedVariants() {
        val ids = SoundLibrary.sounds.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(SoundLibrary.ID_SILENCE in ids)
        assertTrue(SoundLibrary.ID_BOWL_136 in ids)
        assertTrue(SoundLibrary.ID_BOWL_174 in ids)
        assertTrue(SoundLibrary.ID_BOWL_220 in ids)
        assertTrue(SoundLibrary.ID_BOWL_256 in ids)
        assertTrue(SoundLibrary.ID_BOWL_432 in ids)
        assertTrue(SoundLibrary.ID_SOFT_PAD in ids)
        assertTrue(SoundLibrary.ID_OCEAN in ids)
        assertTrue(SoundLibrary.ID_RAIN in ids)
        assertTrue(SoundLibrary.ID_WIND_CHIMES in ids)

        for (def in SoundLibrary.sounds) {
            if (def.isSilence) {
                assertNull(def.generator)
            } else {
                assertNotNull("Expected generator for ${def.id}", def.generator)
            }
        }
        assertEquals(SoundLibrary.ID_SILENCE, SoundLibrary.findById("unknown_id").id)
    }

    @Test
    fun soundMixerSettings_resolvesGlobalAndPerPracticeOverrides() {
        val global = PhaseSoundConfig(
            inhaleSoundId = SoundLibrary.ID_BOWL_136,
            inhaleVolume = 0.8f,
            holdSoundId = SoundLibrary.ID_BOWL_136,
            holdVolume = 0.4f,
            exhaleSoundId = SoundLibrary.ID_OCEAN,
            exhaleVolume = 0.7f
        )
        val override = PhaseSoundConfig(
            inhaleSoundId = SoundLibrary.ID_RAIN,
            inhaleVolume = 0.6f,
            holdSoundId = SoundLibrary.ID_SILENCE,
            holdVolume = 0f,
            exhaleSoundId = SoundLibrary.ID_SOFT_PAD,
            exhaleVolume = 0.5f
        )

        val applyAllSettings = SoundMixerSettings(
            globalConfig = global,
            applyToAllPractices = true,
            practiceOverrides = mapOf("box_breathing" to override)
        )
        assertEquals(global, applyAllSettings.effectiveConfigFor("box_breathing"))

        val perPracticeSettings = applyAllSettings.copy(applyToAllPractices = false)
        assertEquals(override, perPracticeSettings.effectiveConfigFor("box_breathing"))
        assertEquals(global, perPracticeSettings.effectiveConfigFor("coherent"))
        assertEquals(global, perPracticeSettings.effectiveConfigFor(null))
    }

    @Test
    fun phaseSlotAndSoundForPhase_mapHoldInAndHoldOutToHoldSlot() {
        assertEquals(PhaseSlot.INHALE, PhaseSlot.fromBreathPhase(BreathPhaseType.INHALE))
        assertEquals(PhaseSlot.HOLD, PhaseSlot.fromBreathPhase(BreathPhaseType.HOLD_IN))
        assertEquals(PhaseSlot.HOLD, PhaseSlot.fromBreathPhase(BreathPhaseType.HOLD_OUT))
        assertEquals(PhaseSlot.EXHALE, PhaseSlot.fromBreathPhase(BreathPhaseType.EXHALE))
        assertNull(PhaseSlot.fromBreathPhase(BreathPhaseType.TRANSITION))

        val config = PhaseSoundConfig(
            inhaleSoundId = SoundLibrary.ID_BOWL_174,
            inhaleVolume = 0.9f,
            holdSoundId = SoundLibrary.ID_SOFT_PAD,
            holdVolume = 0.35f,
            exhaleSoundId = SoundLibrary.ID_OCEAN,
            exhaleVolume = 0.65f
        )
        assertEquals(SoundLibrary.ID_BOWL_174 to 0.9f, config.soundForPhase(BreathPhaseType.INHALE))
        assertEquals(SoundLibrary.ID_SOFT_PAD to 0.35f, config.soundForPhase(BreathPhaseType.HOLD_IN))
        assertEquals(SoundLibrary.ID_SOFT_PAD to 0.35f, config.soundForPhase(BreathPhaseType.HOLD_OUT))
        assertEquals(SoundLibrary.ID_OCEAN to 0.65f, config.soundForPhase(BreathPhaseType.EXHALE))
        assertEquals(SoundLibrary.ID_SILENCE to 0f, config.soundForPhase(BreathPhaseType.TRANSITION))
    }

    @Test
    fun sessionPhaseFinder_skipsZeroDurationPhases() {
        val phases = listOf(
            BreathPhase(BreathPhaseType.INHALE, 0, R.string.cue_nasal_diaphragm),
            BreathPhase(BreathPhaseType.HOLD_IN, 4, R.string.cue_stillness_peak),
            BreathPhase(BreathPhaseType.EXHALE, 0, R.string.cue_smooth_release),
            BreathPhase(BreathPhaseType.HOLD_OUT, 6, R.string.cue_empty_rest)
        )

        assertEquals(1, SessionPhaseFinder.findNextNonZeroPhaseIndex(phases, 0))
        assertEquals(3, SessionPhaseFinder.findNextNonZeroPhaseIndex(phases, 2))
        assertNull(SessionPhaseFinder.findNextNonZeroPhaseIndex(phases, 4))

        val allZero = listOf(
            BreathPhase(BreathPhaseType.INHALE, 0, R.string.cue_nasal_diaphragm),
            BreathPhase(BreathPhaseType.EXHALE, 0, R.string.cue_smooth_release)
        )
        assertNull(SessionPhaseFinder.findNextNonZeroPhaseIndex(allZero, 0))
    }
}
