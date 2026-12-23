package com.silentbreath.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import com.silentbreath.app.model.MetronomeBeatEvent
import com.silentbreath.app.model.MetronomeMode
import com.silentbreath.app.model.MetronomeSettings
import com.silentbreath.app.model.MetronomeSoundType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Sample-accurate, audio-clock-driven metronome using streaming AudioTrack.
 * Uses AudioTrack.write() hardware buffer pacing rather than coroutine delay() loops,
 * ensuring zero drift across long sessions, 0 s chain transitions, and screen-off playback.
 */
class MetronomeEngine {

    companion object {
        const val SAMPLE_RATE = SoundSynth.SAMPLE_RATE
        private const val CHUNK_FRAMES = 512
    }

    private data class ClickPair(
        val accent: FloatArray,
        val normal: FloatArray
    )

    private data class ActiveVoice(
        val samples: FloatArray,
        var pos: Int,
        var delaySamples: Int,
        val gain: Float
    )

    private val _beatEvents = MutableSharedFlow<MetronomeBeatEvent>(extraBufferCapacity = 16)
    val beatEvents: SharedFlow<MetronomeBeatEvent> = _beatEvents.asSharedFlow()

    private val clickBank: Map<MetronomeSoundType, ClickPair> = buildClickBank()

    @Volatile
    private var currentSettings: MetronomeSettings = MetronomeSettings()

    @Volatile
    private var isMasterMuted: Boolean = false

    @Volatile
    private var isSessionActive: Boolean = false

    @Volatile
    private var isSessionPaused: Boolean = false

    @Volatile
    private var isPreviewActive: Boolean = false

    @Volatile
    private var workerRunning: Boolean = false

    private val pendingPhaseBeat = AtomicBoolean(false)
    private val pendingPhaseAccent = AtomicBoolean(false)
    private val beatSequence = AtomicLong(0L)
    private val lock = Any()
    private var workerThread: Thread? = null

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun updateSettings(settings: MetronomeSettings, masterMuted: Boolean) {
        currentSettings = settings
        isMasterMuted = masterMuted
        syncPlaybackState()
    }

    fun startSession(settings: MetronomeSettings, masterMuted: Boolean) {
        currentSettings = settings
        isMasterMuted = masterMuted
        isPreviewActive = false
        isSessionActive = true
        isSessionPaused = false
        syncPlaybackState()
    }

    fun pauseSession() {
        isSessionPaused = true
        syncPlaybackState()
    }

    fun resumeSession() {
        isSessionPaused = false
        syncPlaybackState()
    }

    fun stopSession() {
        isSessionActive = false
        isSessionPaused = false
        pendingPhaseBeat.set(false)
        syncPlaybackState()
    }

    fun setPreviewActive(active: Boolean, settings: MetronomeSettings, masterMuted: Boolean) {
        currentSettings = settings
        isMasterMuted = masterMuted
        isPreviewActive = active
        syncPlaybackState()
    }

    fun onPhaseChanged(isCycleStartOrInhale: Boolean) {
        if (!isSessionActive || isSessionPaused) return
        val settings = currentSettings
        if (!settings.enabled || settings.mode != MetronomeMode.SYNC_PHASE_CHANGE) return
        pendingPhaseAccent.set(settings.accentFirstBeat && isCycleStartOrInhale)
        pendingPhaseBeat.set(true)
    }

    private fun shouldRunAudio(): Boolean {
        val enabled = currentSettings.enabled
        if (!enabled) return false
        return (isSessionActive && !isSessionPaused) || isPreviewActive
    }

    private fun syncPlaybackState() {
        synchronized(lock) {
            val shouldRun = shouldRunAudio()
            if (shouldRun && !workerRunning) {
                workerRunning = true
                val thread = Thread(::runAudioLoop, "SilentBreath-Metronome").apply {
                    isDaemon = true
                    start()
                }
                workerThread = thread
            } else if (!shouldRun && workerRunning) {
                stopWorkerLocked()
            }
        }
    }

    private fun stopWorkerLocked() {
        workerRunning = false
        val t = workerThread
        workerThread = null
        if (t != null && t !== Thread.currentThread()) {
            try {
                t.join(400L)
            } catch (_: InterruptedException) {
            }
        }
    }

    private fun runAudioLoop() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        } catch (_: Throwable) {
        }

        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(CHUNK_FRAMES * 2)
        val bufferBytes = max(minBufBytes, CHUNK_FRAMES * 4 * 2)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        } catch (_: Exception) {
            workerRunning = false
            return
        }

        val mixBuf = FloatArray(CHUNK_FRAMES)
        val pcmBuf = ShortArray(CHUNK_FRAMES)
        val voices = ArrayList<ActiveVoice>(8)

        var chunkStartFrame = 0L
        var nextBeatFrame = 0.0
        var beatInBar = 0
        var lastMode = currentSettings.mode

        try {
            track.play()
            while (workerRunning && shouldRunAudio()) {
                val settings = currentSettings
                val muted = isMasterMuted
                val gain = if (muted) 0f else settings.volume.coerceIn(0f, 1f)
                val pair = clickBank.getValue(settings.soundType)

                // If switching into rhythmic mode from phase-change mode, align next beat to now
                if (settings.mode != lastMode) {
                    lastMode = settings.mode
                    if (settings.mode != MetronomeMode.SYNC_PHASE_CHANGE) {
                        nextBeatFrame = chunkStartFrame.toDouble()
                        beatInBar = 0
                    }
                }

                when (settings.mode) {
                    MetronomeMode.FREE_BPM, MetronomeMode.SYNC_ONE_PER_SECOND -> {
                        val effectiveBpm = if (settings.mode == MetronomeMode.SYNC_ONE_PER_SECOND) {
                            60
                        } else {
                            settings.bpm.coerceIn(30, 200)
                        }
                        val framesPerBeat = SAMPLE_RATE * 60.0 / effectiveBpm

                        if (nextBeatFrame < chunkStartFrame - framesPerBeat) {
                            nextBeatFrame = chunkStartFrame.toDouble()
                        }

                        val chunkEnd = chunkStartFrame + CHUNK_FRAMES
                        while (nextBeatFrame < chunkEnd) {
                            val offset = (nextBeatFrame - chunkStartFrame).roundToInt()
                                .coerceIn(0, CHUNK_FRAMES - 1)
                            val isAccent = settings.accentFirstBeat && beatInBar == 0
                            val samples = if (isAccent) pair.accent else pair.normal
                            voices.add(ActiveVoice(samples = samples, pos = 0, delaySamples = offset, gain = gain))

                            _beatEvents.tryEmit(
                                MetronomeBeatEvent(
                                    sequenceNumber = beatSequence.incrementAndGet(),
                                    isAccented = isAccent,
                                    beatInBar = beatInBar
                                )
                            )

                            beatInBar = (beatInBar + 1) % settings.timeSignature.beatsPerBar
                            nextBeatFrame += framesPerBeat
                        }
                    }

                    MetronomeMode.SYNC_PHASE_CHANGE -> {
                        if (pendingPhaseBeat.getAndSet(false)) {
                            val isAccent = pendingPhaseAccent.get()
                            val samples = if (isAccent) pair.accent else pair.normal
                            voices.add(ActiveVoice(samples = samples, pos = 0, delaySamples = 0, gain = gain))
                            _beatEvents.tryEmit(
                                MetronomeBeatEvent(
                                    sequenceNumber = beatSequence.incrementAndGet(),
                                    isAccented = isAccent,
                                    beatInBar = 0
                                )
                            )
                        }
                    }
                }

                mixBuf.fill(0f)
                val iter = voices.iterator()
                while (iter.hasNext()) {
                    val v = iter.next()
                    val startIdx = v.delaySamples.coerceAtLeast(0)
                    v.delaySamples = 0
                    for (i in startIdx until CHUNK_FRAMES) {
                        if (v.pos >= v.samples.size) break
                        mixBuf[i] += v.samples[v.pos++] * v.gain
                    }
                    if (v.pos >= v.samples.size) {
                        iter.remove()
                    }
                }

                for (i in 0 until CHUNK_FRAMES) {
                    val s = tanh(mixBuf[i].toDouble()).toFloat().coerceIn(-1f, 1f)
                    pcmBuf[i] = (s * 32767f).toInt().toShort()
                }

                val written = track.write(pcmBuf, 0, CHUNK_FRAMES)
                if (written < 0) {
                    break
                }
                chunkStartFrame += CHUNK_FRAMES
            }
        } catch (_: Throwable) {
        } finally {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING ||
                    track.playState == AudioTrack.PLAYSTATE_PAUSED
                ) {
                    track.pause()
                    track.flush()
                    track.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        isPreviewActive = false
        isSessionActive = false
        isSessionPaused = false
        synchronized(lock) {
            stopWorkerLocked()
        }
    }

    private fun buildClickBank(): Map<MetronomeSoundType, ClickPair> = mapOf(
        MetronomeSoundType.SOFT_CLICK to ClickPair(
            accent = synthesizeSoftClick(freqHz = 1040.0, amp = 0.90),
            normal = synthesizeSoftClick(freqHz = 760.0, amp = 0.62)
        ),
        MetronomeSoundType.WOOD to ClickPair(
            accent = synthesizeWood(freq1 = 1080.0, freq2 = 1860.0, amp = 0.90),
            normal = synthesizeWood(freq1 = 820.0, freq2 = 1420.0, amp = 0.62)
        ),
        MetronomeSoundType.TICK to ClickPair(
            accent = synthesizeTick(freq1 = 2350.0, freq2 = 4100.0, amp = 0.88),
            normal = synthesizeTick(freq1 = 1750.0, freq2 = 3150.0, amp = 0.60)
        ),
        MetronomeSoundType.SOFT_BELL to ClickPair(
            accent = synthesizeSoftBell(freqHz = 880.0, amp = 0.85),
            normal = synthesizeSoftBell(freqHz = 587.33, amp = 0.56)
        )
    )

    private fun synthesizeSoftClick(freqHz: Double, amp: Double): FloatArray {
        val len = (0.045 * SAMPLE_RATE).toInt()
        val out = FloatArray(len)
        val w = 2.0 * PI * freqHz
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = (1.0 - exp(-t / 0.0018)) * exp(-t / 0.009)
            out[i] = (sin(w * t) * env * amp).toFloat()
        }
        return out
    }

    private fun synthesizeWood(freq1: Double, freq2: Double, amp: Double): FloatArray {
        val len = (0.055 * SAMPLE_RATE).toInt()
        val out = FloatArray(len)
        val w1 = 2.0 * PI * freq1
        val w2 = 2.0 * PI * freq2
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = 1.0 - exp(-t / 0.0012)
            val s = 0.72 * sin(w1 * t) * exp(-t / 0.011) +
                0.28 * sin(w2 * t) * exp(-t / 0.0055)
            out[i] = (s * attack * amp).toFloat()
        }
        return out
    }

    private fun synthesizeTick(freq1: Double, freq2: Double, amp: Double): FloatArray {
        val len = (0.025 * SAMPLE_RATE).toInt()
        val out = FloatArray(len)
        val w1 = 2.0 * PI * freq1
        val w2 = 2.0 * PI * freq2
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = 1.0 - exp(-t / 0.0005)
            val s = 0.65 * sin(w1 * t) * exp(-t / 0.0035) +
                0.35 * sin(w2 * t) * exp(-t / 0.0020)
            out[i] = (s * attack * amp).toFloat()
        }
        return out
    }

    private fun synthesizeSoftBell(freqHz: Double, amp: Double): FloatArray {
        val len = (0.140 * SAMPLE_RATE).toInt()
        val out = FloatArray(len)
        val w1 = 2.0 * PI * freqHz
        val w2 = 2.0 * PI * (freqHz * 2.756)
        val fadeSamples = (0.015 * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = 1.0 - exp(-t / 0.0025)
            val tail = if (i >= len - fadeSamples) (len - i).toDouble() / fadeSamples else 1.0
            val s = (0.76 * sin(w1 * t) * exp(-t / 0.040) +
                0.24 * sin(w2 * t) * exp(-t / 0.018)) * attack * tail
            out[i] = (s * amp).toFloat()
        }
        return out
    }
}
