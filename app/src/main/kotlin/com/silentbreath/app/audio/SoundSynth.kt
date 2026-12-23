package com.silentbreath.app.audio

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Pure-Kotlin procedural audio synthesizer producing seamless 16-bit 44100 Hz stereo PCM loops.
 */
object SoundSynth {

    const val SAMPLE_RATE = 44100
    const val CHANNELS = 2
    const val DEFAULT_LOOP_SECONDS = 16

    data class PcmAudio(
        val samples: ShortArray,
        val numFrames: Int,
        val sampleRate: Int = SAMPLE_RATE
    )

    private data class BowlPartial(
        val ratio: Double,
        val beat: Double,
        val droneAmp: Double,
        val strikeAmp: Double,
        val decay: Double,
        val pan: Double
    )

    private val bowlPartials = listOf(
        BowlPartial(ratio = 1.000, beat = 0.75, droneAmp = 0.50, strikeAmp = 0.55, decay = 0.35, pan = 0.25),
        BowlPartial(ratio = 2.756, beat = 1.375, droneAmp = 0.24, strikeAmp = 0.35, decay = 0.50, pan = -0.35),
        BowlPartial(ratio = 5.404, beat = 2.125, droneAmp = 0.09, strikeAmp = 0.20, decay = 0.85, pan = 0.45),
        BowlPartial(ratio = 8.933, beat = 3.00, droneAmp = 0.02, strikeAmp = 0.10, decay = 1.40, pan = -0.50)
    )

    private fun snapToLoop(freq: Double, durationSeconds: Int): Double =
        round(freq * durationSeconds) / durationSeconds

    /**
     * Additive synthesis Tibetan singing bowl seamless stereo loop.
     * Direct port of the reference algorithm in reference/bowl_reference.html.
     */
    fun generateTibetanBowl(
        baseFreq: Double,
        durationSeconds: Int = DEFAULT_LOOP_SECONDS,
        strikeAmt: Double = 0.45
    ): PcmAudio {
        val numSamples = SAMPLE_RATE * durationSeconds
        val left = DoubleArray(numSamples)
        val right = DoubleArray(numSamples)

        val swellFreq = 2.0 / durationSeconds

        for (p in bowlPartials) {
            val f1 = snapToLoop(baseFreq * p.ratio, durationSeconds)
            val f2 = snapToLoop(baseFreq * p.ratio + p.beat, durationSeconds)
            val w1 = 2.0 * PI * f1
            val w2 = 2.0 * PI * f2

            val lGain1 = 0.5 - p.pan * 0.35
            val rGain1 = 0.5 + p.pan * 0.35
            val lGain2 = 0.5 + p.pan * 0.35
            val rGain2 = 0.5 - p.pan * 0.35

            for (i in 0 until numSamples) {
                val t = i.toDouble() / SAMPLE_RATE

                // 1. Continuous rim-singing drone with slow swell
                val swell = 0.65 + 0.35 * sin(2.0 * PI * swellFreq * t - PI / 2.0)
                val s1 = sin(w1 * t)
                val s2 = sin(w2 * t)
                val droneL = (s1 * lGain1 + s2 * lGain2) * p.droneAmp * swell
                val droneR = (s1 * rGain1 + s2 * rGain2) * p.droneAmp * swell

                // 2. Soft felt mallet strike with 18 ms attack and decay tail wrapped around loop end
                var strikeEnv = 0.0
                if (strikeAmt > 0.0) {
                    for (k in 0 until 4) {
                        val dt = t + k * durationSeconds
                        val attack = 1.0 - exp(-dt / 0.018)
                        strikeEnv += attack * exp(-p.decay * dt)
                    }
                }
                val hitL = (s1 * lGain1 + s2 * lGain2) * p.strikeAmp * strikeAmt * strikeEnv
                val hitR = (s1 * rGain1 + s2 * rGain2) * p.strikeAmp * strikeAmt * strikeEnv

                left[i] += droneL + hitL
                right[i] += droneR + hitR
            }
        }

        normalizeAndSaturate(left, right, peak = 0.85)
        return toInterleavedPcm(left, right)
    }

    /**
     * Warm slowly detuned sine/triangle chord pad with slow phase-snapped LFO.
     */
    fun generateSoftPad(durationSeconds: Int = DEFAULT_LOOP_SECONDS): PcmAudio {
        val numSamples = SAMPLE_RATE * durationSeconds
        val left = DoubleArray(numSamples)
        val right = DoubleArray(numSamples)

        data class Voice(val freq: Double, val amp: Double, val pan: Double, val lfoCycles: Int)
        val voices = listOf(
            Voice(130.81, 0.38, -0.15, 1), // C3
            Voice(164.81, 0.28, 0.25, 2),  // E3
            Voice(196.00, 0.30, -0.30, 1), // G3
            Voice(246.94, 0.20, 0.35, 3),  // B3
            Voice(293.66, 0.16, -0.20, 2)  // D4
        )

        for (v in voices) {
            val f1 = snapToLoop(v.freq - 0.18, durationSeconds)
            val f2 = snapToLoop(v.freq + 0.18, durationSeconds)
            val w1 = 2.0 * PI * f1
            val w2 = 2.0 * PI * f2
            val lfoW = 2.0 * PI * (v.lfoCycles.toDouble() / durationSeconds)

            val lGain1 = 0.5 - v.pan * 0.4
            val rGain1 = 0.5 + v.pan * 0.4
            val lGain2 = 0.5 + v.pan * 0.4
            val rGain2 = 0.5 - v.pan * 0.4

            for (i in 0 until numSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val lfo = 0.65 + 0.35 * sin(lfoW * t - PI / 2.0)

                val sin1 = sin(w1 * t)
                val sin2 = sin(w2 * t)
                // Soft triangle blend for warmth without sharp harmonics
                val tri1 = (2.0 / PI) * asin(sin1)
                val tri2 = (2.0 / PI) * asin(sin2)

                val wave1 = 0.78 * sin1 + 0.22 * tri1
                val wave2 = 0.78 * sin2 + 0.22 * tri2

                left[i] += (wave1 * lGain1 + wave2 * lGain2) * v.amp * lfo
                right[i] += (wave1 * rGain1 + wave2 * rGain2) * v.amp * lfo
            }
        }

        normalizeAndSaturate(left, right, peak = 0.78)
        return toInterleavedPcm(left, right)
    }

    /**
     * Filtered pink/brownish noise with slow breathing wave swell and seamless equal-power wrap.
     */
    fun generateOcean(durationSeconds: Int = DEFAULT_LOOP_SECONDS): PcmAudio {
        val numSamples = SAMPLE_RATE * durationSeconds
        val overlap = SAMPLE_RATE * 2 // 2-second equal-power crossfade overlap
        val rawLen = numSamples + overlap

        val rawL = generatePinkNoise(rawLen, Random(101L))
        val rawR = generatePinkNoise(rawLen, Random(202L))

        // Smooth low-pass filter to shape deep ocean surf
        lowPassInPlace(rawL, cutoffHz = 520.0)
        lowPassInPlace(rawR, cutoffHz = 520.0)

        val left = DoubleArray(numSamples)
        val right = DoubleArray(numSamples)
        wrapEqualPower(rawL, left, overlap)
        wrapEqualPower(rawR, right, overlap)

        // Two slow wave swells per loop duration (phase closed at loop boundary)
        val swellFreq = 2.0 / durationSeconds
        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val wave = 0.32 + 0.68 * (0.5 + 0.5 * sin(2.0 * PI * swellFreq * t - PI / 2.0))
            left[i] *= wave
            right[i] *= wave
        }

        normalizeAndSaturate(left, right, peak = 0.80)
        return toInterleavedPcm(left, right)
    }

    /**
     * High-passed gentle rain bed with random soft water droplets wrapped seamlessly across loop end.
     */
    fun generateRain(durationSeconds: Int = DEFAULT_LOOP_SECONDS): PcmAudio {
        val numSamples = SAMPLE_RATE * durationSeconds
        val overlap = SAMPLE_RATE * 2
        val rawLen = numSamples + overlap

        val rng = Random(303L)
        val rawL = DoubleArray(rawLen) { rng.nextDouble(-1.0, 1.0) }
        val rawR = DoubleArray(rawLen) { rng.nextDouble(-1.0, 1.0) }

        // Band-shape steady rain: gentle high-pass at 650 Hz + soft rolloff at 4800 Hz
        highPassInPlace(rawL, cutoffHz = 650.0)
        highPassInPlace(rawR, cutoffHz = 650.0)
        lowPassInPlace(rawL, cutoffHz = 4800.0)
        lowPassInPlace(rawR, cutoffHz = 4800.0)

        val left = DoubleArray(numSamples)
        val right = DoubleArray(numSamples)
        wrapEqualPower(rawL, left, overlap)
        wrapEqualPower(rawR, right, overlap)

        // Scale down rain bed to leave headroom for soft droplets
        for (i in 0 until numSamples) {
            left[i] *= 0.45
            right[i] *= 0.45
        }

        // Add random soft water droplets wrapped modulo numSamples
        val dropletCount = durationSeconds * 6
        for (d in 0 until dropletCount) {
            val startIdx = rng.nextInt(numSamples)
            val freq = 850.0 + rng.nextDouble() * 1750.0
            val tau = 0.014 + rng.nextDouble() * 0.022
            val dropLen = (tau * 6.0 * SAMPLE_RATE).toInt()
            val amp = 0.12 + rng.nextDouble() * 0.22
            val pan = rng.nextDouble(-0.75, 0.75)
            val lGain = sqrt(0.5 * (1.0 - pan))
            val rGain = sqrt(0.5 * (1.0 + pan))
            val w = 2.0 * PI * freq

            for (j in 0 until dropLen) {
                val dt = j.toDouble() / SAMPLE_RATE
                val env = (1.0 - exp(-dt / 0.0025)) * exp(-dt / tau)
                val sample = sin(w * dt) * env * amp
                val idx = (startIdx + j) % numSamples
                left[idx] += sample * lGain
                right[idx] += sample * rGain
            }
        }

        normalizeAndSaturate(left, right, peak = 0.75)
        return toInterleavedPcm(left, right)
    }

    /**
     * Sparse soft wind chime bell tones wrapped seamlessly around loop boundaries.
     */
    fun generateWindChimes(durationSeconds: Int = DEFAULT_LOOP_SECONDS): PcmAudio {
        val numSamples = SAMPLE_RATE * durationSeconds
        val left = DoubleArray(numSamples)
        val right = DoubleArray(numSamples)

        val scale = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.00, 1046.50)
        val rng = Random(707L)
        val chimeCount = max(6, durationSeconds / 2 + 2)

        for (c in 0 until chimeCount) {
            val startIdx = ((c.toDouble() + rng.nextDouble(0.1, 0.85)) / chimeCount * numSamples).toInt() % numSamples
            val freq = scale[rng.nextInt(scale.size)]
            val pan = rng.nextDouble(-0.65, 0.65)
            val lGain = sqrt(0.5 * (1.0 - pan))
            val rGain = sqrt(0.5 * (1.0 + pan))
            val decay = 1.6 + rng.nextDouble() * 0.9
            val amp = 0.25 + rng.nextDouble() * 0.20

            val toneLen = minOf(numSamples, SAMPLE_RATE * 6)
            val w1 = 2.0 * PI * freq
            val w2 = 2.0 * PI * freq * 2.756
            val w3 = 2.0 * PI * freq * 5.404

            for (j in 0 until toneLen) {
                val dt = j.toDouble() / SAMPLE_RATE
                val attack = 1.0 - exp(-dt / 0.012)
                val env1 = attack * exp(-decay * dt)
                val env2 = attack * exp(-(decay * 1.8) * dt)
                val env3 = attack * exp(-(decay * 2.6) * dt)
                val s = (0.72 * sin(w1 * dt) * env1 +
                    0.22 * sin(w2 * dt) * env2 +
                    0.06 * sin(w3 * dt) * env3) * amp
                val idx = (startIdx + j) % numSamples
                left[idx] += s * lGain
                right[idx] += s * rGain
            }
        }

        normalizeAndSaturate(left, right, peak = 0.78)
        return toInterleavedPcm(left, right)
    }

    /**
     * Explicit Silence generator returning an empty (zero-sample) or silent PCM marker.
     */
    fun generateSilence(): PcmAudio = PcmAudio(ShortArray(0), 0, SAMPLE_RATE)

    /**
     * One-shot soft meditation bell used exclusively on practice transitions.
     */
    fun generateTransitionBell(durationSeconds: Int = 4): PcmAudio {
        val numSamples = SAMPLE_RATE * durationSeconds
        val left = DoubleArray(numSamples)
        val right = DoubleArray(numSamples)

        val baseFreq = 528.0
        val w1L = 2.0 * PI * baseFreq
        val w1R = 2.0 * PI * (baseFreq + 0.8)
        val w2 = 2.0 * PI * (baseFreq * 2.756)
        val w3 = 2.0 * PI * (baseFreq * 5.404)

        val fadeOutSamples = (0.08 * SAMPLE_RATE).toInt()
        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = 1.0 - exp(-t / 0.015)
            val env1 = attack * exp(-1.15 * t)
            val env2 = attack * exp(-2.10 * t)
            val env3 = attack * exp(-3.40 * t)

            val tailFade = if (i >= numSamples - fadeOutSamples) {
                (numSamples - i).toDouble() / fadeOutSamples
            } else {
                1.0
            }

            val sL = (0.70 * sin(w1L * t) * env1 + 0.22 * sin(w2 * t) * env2 + 0.08 * sin(w3 * t) * env3) * tailFade
            val sR = (0.70 * sin(w1R * t) * env1 + 0.22 * sin(w2 * t) * env2 + 0.08 * sin(w3 * t) * env3) * tailFade
            left[i] = sL
            right[i] = sR
        }

        normalizeAndSaturate(left, right, peak = 0.82)
        return toInterleavedPcm(left, right)
    }

    private fun generatePinkNoise(length: Int, rng: Random): DoubleArray {
        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        var b3 = 0.0
        var b4 = 0.0
        var b5 = 0.0
        var b6 = 0.0

        // Warm up filter state before recording
        for (i in 0 until SAMPLE_RATE / 4) {
            val white = rng.nextDouble(-1.0, 1.0)
            b0 = 0.99886 * b0 + white * 0.0555179
            b1 = 0.99332 * b1 + white * 0.0750759
            b2 = 0.96900 * b2 + white * 0.1538520
            b3 = 0.86650 * b3 + white * 0.3104856
            b4 = 0.55000 * b4 + white * 0.5329522
            b5 = -0.7616 * b5 - white * 0.0168980
            b6 = white * 0.115926
        }

        return DoubleArray(length) {
            val white = rng.nextDouble(-1.0, 1.0)
            b0 = 0.99886 * b0 + white * 0.0555179
            b1 = 0.99332 * b1 + white * 0.0750759
            b2 = 0.96900 * b2 + white * 0.1538520
            b3 = 0.86650 * b3 + white * 0.3104856
            b4 = 0.55000 * b4 + white * 0.5329522
            b5 = -0.7616 * b5 - white * 0.0168980
            val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362
            b6 = white * 0.115926
            pink * 0.11
        }
    }

    private fun lowPassInPlace(samples: DoubleArray, cutoffHz: Double) {
        val rc = 1.0 / (2.0 * PI * cutoffHz)
        val dt = 1.0 / SAMPLE_RATE
        val alpha = dt / (rc + dt)
        var prev = samples[0]
        for (i in samples.indices) {
            prev += alpha * (samples[i] - prev)
            samples[i] = prev
        }
    }

    private fun highPassInPlace(samples: DoubleArray, cutoffHz: Double) {
        val rc = 1.0 / (2.0 * PI * cutoffHz)
        val dt = 1.0 / SAMPLE_RATE
        val alpha = rc / (rc + dt)
        var prevY = 0.0
        var prevX = samples[0]
        for (i in samples.indices) {
            val x = samples[i]
            val y = alpha * (prevY + x - prevX)
            prevY = y
            prevX = x
            samples[i] = y
        }
    }

    /**
     * Equal-power overlap-add wrap so uncorrelated filtered noise loops with zero seam or dip.
     */
    private fun wrapEqualPower(raw: DoubleArray, out: DoubleArray, overlap: Int) {
        val n = out.size
        for (i in 0 until n) {
            out[i] = raw[i]
        }
        for (i in 0 until overlap) {
            val x = i.toDouble() / overlap
            val fadeIn = sin(0.5 * PI * x)
            val fadeOut = cos(0.5 * PI * x)
            out[i] = raw[i] * fadeIn + raw[n + i] * fadeOut
        }
    }

    private fun normalizeAndSaturate(left: DoubleArray, right: DoubleArray, peak: Double) {
        var maxAmp = 0.0
        for (i in left.indices) {
            maxAmp = max(maxAmp, max(abs(left[i]), abs(right[i])))
        }
        val norm = if (maxAmp > 0.0) peak / maxAmp else 1.0
        for (i in left.indices) {
            left[i] = tanh(left[i] * norm)
            right[i] = tanh(right[i] * norm)
        }
    }

    private fun toInterleavedPcm(left: DoubleArray, right: DoubleArray): PcmAudio {
        val n = left.size
        val pcm = ShortArray(n * 2)
        for (i in 0 until n) {
            val l = (left[i].coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
            val r = (right[i].coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
            pcm[i * 2] = l
            pcm[i * 2 + 1] = r
        }
        return PcmAudio(pcm, n, SAMPLE_RATE)
    }

    fun writeWavFile(audio: PcmAudio, file: File) {
        val dataBytes = audio.numFrames * CHANNELS * 2
        val totalChunkSize = 36 + dataBytes
        val byteRate = audio.sampleRate * CHANNELS * 2

        DataOutputStream(BufferedOutputStream(FileOutputStream(file))).use { out ->
            out.writeBytes("RIFF")
            writeIntLE(out, totalChunkSize)
            out.writeBytes("WAVE")
            out.writeBytes("fmt ")
            writeIntLE(out, 16) // PCM chunk size
            writeShortLE(out, 1) // PCM format
            writeShortLE(out, CHANNELS)
            writeIntLE(out, audio.sampleRate)
            writeIntLE(out, byteRate)
            writeShortLE(out, CHANNELS * 2) // block align
            writeShortLE(out, 16) // bits per sample
            out.writeBytes("data")
            writeIntLE(out, dataBytes)

            val buf = ByteArray(8192)
            var bufIdx = 0
            for (sample in audio.samples) {
                val s = sample.toInt()
                buf[bufIdx++] = (s and 0xFF).toByte()
                buf[bufIdx++] = ((s ushr 8) and 0xFF).toByte()
                if (bufIdx == buf.size) {
                    out.write(buf, 0, bufIdx)
                    bufIdx = 0
                }
            }
            if (bufIdx > 0) {
                out.write(buf, 0, bufIdx)
            }
        }
    }

    fun readWavPcm(file: File): PcmAudio? {
        if (!file.exists() || file.length() <= 44L) return null
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
                val header = ByteArray(44)
                input.readFully(header)
                val riff = String(header, 0, 4, Charsets.US_ASCII)
                val wave = String(header, 8, 4, Charsets.US_ASCII)
                if (riff != "RIFF" || wave != "WAVE") return null

                val dataBytes = (file.length() - 44L).toInt()
                if (dataBytes <= 0 || dataBytes % 4 != 0) return null
                val raw = ByteArray(dataBytes)
                input.readFully(raw)

                val numShorts = dataBytes / 2
                val samples = ShortArray(numShorts)
                for (i in 0 until numShorts) {
                    val lo = raw[i * 2].toInt() and 0xFF
                    val hi = raw[i * 2 + 1].toInt()
                    samples[i] = ((hi shl 8) or lo).toShort()
                }
                PcmAudio(samples, numShorts / CHANNELS, SAMPLE_RATE)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeIntLE(out: DataOutputStream, v: Int) {
        out.writeByte(v and 0xFF)
        out.writeByte((v ushr 8) and 0xFF)
        out.writeByte((v ushr 16) and 0xFF)
        out.writeByte((v ushr 24) and 0xFF)
    }

    private fun writeShortLE(out: DataOutputStream, v: Int) {
        out.writeByte(v and 0xFF)
        out.writeByte((v ushr 8) and 0xFF)
    }
}
