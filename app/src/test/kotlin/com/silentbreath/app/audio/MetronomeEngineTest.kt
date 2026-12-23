package com.silentbreath.app.audio

import com.silentbreath.app.model.MetronomeMode
import com.silentbreath.app.model.MetronomeSettings
import com.silentbreath.app.model.MetronomeSoundType
import com.silentbreath.app.model.TimeSignature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetronomeEngineTest {

    @Test
    fun metronomeSettings_defaultValuesAndToggle() {
        val defaultSettings = MetronomeSettings()
        assertFalse(defaultSettings.enabled)
        assertEquals(MetronomeMode.FREE_BPM, defaultSettings.mode)
        assertEquals(60, defaultSettings.bpm)
        assertEquals(TimeSignature.FOUR_FOUR, defaultSettings.timeSignature)
        assertTrue(defaultSettings.accentFirstBeat)
        assertEquals(MetronomeSoundType.SOFT_CLICK, defaultSettings.soundType)
        assertEquals(0.75f, defaultSettings.volume, 0.01f)

        val enabledSettings = defaultSettings.copy(enabled = true, bpm = 120)
        assertTrue(enabledSettings.enabled)
        assertEquals(120, enabledSettings.bpm)
    }

    @Test
    fun metronomeFormatString_evaluatesIntegerBpmWithoutException() {
        val formatPattern = "Темп (BPM): %1\$d"
        val formatted = String.format(formatPattern, 60)
        assertEquals("Темп (BPM): 60", formatted)

        val formatPatternEn = "Tempo (BPM): %1\$d"
        val formattedEn = String.format(formatPatternEn, 120)
        assertEquals("Tempo (BPM): 120", formattedEn)
    }
}
