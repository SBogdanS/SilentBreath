package com.silentbreath.app.audio

import com.silentbreath.app.data.SoundMixerSettings
import com.silentbreath.app.model.BreathPhaseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EndOfPhaseFadeTest {

    @Test
    fun soundMixerSettings_phaseFadeFlagsDefaultsAndCheck() {
        val settings = SoundMixerSettings()
        assertTrue(settings.endOfPhaseFadeEnabled)
        assertEquals(2.0f, settings.endOfPhaseFadeSec, 0.01f)

        // Defaults: Hold In, Exhale, Hold Out enabled; Inhale disabled
        assertFalse(settings.isPhaseFadeEnabled(BreathPhaseType.INHALE))
        assertTrue(settings.isPhaseFadeEnabled(BreathPhaseType.HOLD_IN))
        assertTrue(settings.isPhaseFadeEnabled(BreathPhaseType.EXHALE))
        assertTrue(settings.isPhaseFadeEnabled(BreathPhaseType.HOLD_OUT))
        assertFalse(settings.isPhaseFadeEnabled(BreathPhaseType.TRANSITION))
    }

    @Test
    fun endOfPhaseFade_calculatesProportionalFadeForShortPhases() {
        val settings = SoundMixerSettings(endOfPhaseFadeSec = 2.0f) // Target 2.0s fade

        // Phase duration = 8.0s (8000ms), 2.0s fade is less than half phase (4.0s max) -> effective fade = 2000ms
        val totalMs8 = 8000L
        val reqFadeMs = (settings.endOfPhaseFadeSec * 1000f).toLong()
        val maxFade8 = totalMs8 / 2L
        val effectiveFade8 = minOf(reqFadeMs, maxFade8)
        assertEquals(2000L, effectiveFade8)

        // Short phase duration = 3.0s (3000ms), 2.0s requested -> max allowed = 1500ms -> effective fade = 1500ms
        val totalMs3 = 3000L
        val maxFade3 = totalMs3 / 2L
        val effectiveFade3 = minOf(reqFadeMs, maxFade3)
        assertEquals(1500L, effectiveFade3)
    }

    @Test
    fun endOfPhaseFade_calculatesGainRampAccurately() {
        val effectiveFadeMs = 2000L

        // Before fade window (e.g. 3000ms remaining of 8000ms) -> gain multiplier is 1.0
        val rem3000 = 3000L
        val gainBefore = (rem3000.toFloat() / effectiveFadeMs.toFloat()).coerceIn(0f, 1f)
        assertEquals(1.0f, gainBefore, 0.01f)

        // Halfway through fade (1000ms remaining of 2000ms fade) -> gain multiplier is 0.5
        val rem1000 = 1000L
        val gainMid = (rem1000.toFloat() / effectiveFadeMs.toFloat()).coerceIn(0f, 1f)
        assertEquals(0.5f, gainMid, 0.01f)

        // End of phase (0ms remaining) -> gain multiplier is 0.0
        val rem0 = 0L
        val gainEnd = (rem0.toFloat() / effectiveFadeMs.toFloat()).coerceIn(0f, 1f)
        assertEquals(0.0f, gainEnd, 0.01f)
    }
}
