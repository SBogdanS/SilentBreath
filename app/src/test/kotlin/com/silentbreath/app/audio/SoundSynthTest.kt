package com.silentbreath.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.math.abs

class SoundSynthTest {

    @Test
    fun tibetanBowl_generates44100HzStereoSeamlessLoop() {
        val duration = 16
        val audio = SoundSynth.generateTibetanBowl(baseFreq = 136.1, durationSeconds = duration)

        assertEquals(SoundSynth.SAMPLE_RATE, audio.sampleRate)
        assertEquals(SoundSynth.SAMPLE_RATE * duration, audio.numFrames)
        assertEquals(audio.numFrames * 2, audio.samples.size)

        // Check signal is non-silent
        val maxSample = audio.samples.maxOf { abs(it.toInt()) }
        assertTrue("Expected audible bowl waveform", maxSample > 5000)

        // Check seamless boundary: difference between last frame and first frame is tiny (no click)
        val firstL = audio.samples[0].toInt()
        val firstR = audio.samples[1].toInt()
        val lastL = audio.samples[audio.samples.size - 2].toInt()
        val lastR = audio.samples[audio.samples.size - 1].toInt()
        val secondL = audio.samples[2].toInt()
        val maxStepNearStart = abs(secondL - firstL) + 1200

        assertTrue("Left loop boundary jump too large: ${abs(firstL - lastL)}", abs(firstL - lastL) < maxStepNearStart)
        assertTrue("Right loop boundary jump too large: ${abs(firstR - lastR)}", abs(firstR - lastR) < maxStepNearStart)
    }

    @Test
    fun allSoundLibraryGenerators_produceValidOutputAndWavRoundTrip() {
        val tempDir = createTempDirectory("sound_synth_test").toFile()
        try {
            for (def in SoundLibrary.sounds) {
                if (def.isSilence) {
                    assertEquals(0, SoundSynth.generateSilence().numFrames)
                    continue
                }
                val audio = def.generator?.invoke()!!
                assertEquals(SoundSynth.SAMPLE_RATE * SoundSynth.DEFAULT_LOOP_SECONDS, audio.numFrames)
                assertTrue("${def.id} should be non-silent", audio.samples.any { it.toInt() != 0 })

                val wav = File(tempDir, "${def.id}.wav")
                SoundSynth.writeWavFile(audio, wav)
                val reloaded = SoundSynth.readWavPcm(wav)!!
                assertEquals(audio.numFrames, reloaded.numFrames)
                assertEquals(audio.samples.size, reloaded.samples.size)
                assertEquals(audio.samples[0], reloaded.samples[0])
                assertEquals(audio.samples.last(), reloaded.samples.last())
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun transitionBell_generatesNonSilentWaveformWithCleanFadeOut() {
        val bell = SoundSynth.generateTransitionBell(durationSeconds = 4)
        assertEquals(SoundSynth.SAMPLE_RATE * 4, bell.numFrames)
        val maxSample = bell.samples.maxOf { abs(it.toInt()) }
        assertTrue("Expected audible transition bell", maxSample > 5000)
        assertTrue("Expected clean tail fadeout", abs(bell.samples.last().toInt()) < 50)
    }

    @Test
    fun softPad_hasSeamlessLoopBoundary() {
        val pad = SoundSynth.generateSoftPad(durationSeconds = 16)
        val firstL = pad.samples[0].toInt()
        val lastL = pad.samples[pad.samples.size - 2].toInt()
        val step = abs(pad.samples[2].toInt() - firstL) + 800
        assertTrue("SoftPad loop jump too large: ${abs(firstL - lastL)}", abs(firstL - lastL) < step)
    }
}
