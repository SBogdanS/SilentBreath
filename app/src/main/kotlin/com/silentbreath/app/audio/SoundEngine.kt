package com.silentbreath.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import com.silentbreath.app.data.PhaseSoundConfig
import com.silentbreath.app.data.SoundMixerSettings
import com.silentbreath.app.model.BreathPhaseType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.PI
import kotlin.math.cos

enum class PhaseSlot {
    INHALE,
    HOLD,
    EXHALE;

    companion object {
        fun fromBreathPhase(type: BreathPhaseType): PhaseSlot? = when (type) {
            BreathPhaseType.INHALE -> INHALE
            BreathPhaseType.HOLD_IN, BreathPhaseType.HOLD_OUT -> HOLD
            BreathPhaseType.EXHALE -> EXHALE
            BreathPhaseType.TRANSITION -> null
        }
    }
}

/**
 * Gapless AudioTrack-based playback engine with one player per phase slot,
 * smooth crossfading, seamless continuation when neighbouring phases share a sound,
 * one-shot transition bell, preview playback, and audio focus handling.
 */
class SoundEngine(
    context: Context,
    private val cacheManager: SoundCacheManager
) {
    private data class SlotPlayer(
        var soundId: String? = null,
        var track: AudioTrack? = null,
        var currentGain: Float = 0f,
        var targetGain: Float = 0f
    )

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    @OptIn(ExperimentalCoroutinesApi::class)
    private val engineDispatcher = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + engineDispatcher)
    private val mutex = Mutex()

    private val slots: Map<PhaseSlot, SlotPlayer> = mapOf(
        PhaseSlot.INHALE to SlotPlayer(),
        PhaseSlot.HOLD to SlotPlayer(),
        PhaseSlot.EXHALE to SlotPlayer()
    )

    // Tracks which slot currently owns the active sound so identical neighbouring sounds
    // keep playing on the exact same AudioTrack without restarting.
    private var activeSlot: PhaseSlot? = null
    private var activeSoundId: String = SoundLibrary.ID_SILENCE
    private var activePhaseVolume: Float = 0f

    private var bellTrack: AudioTrack? = null
    private var bellWasPausedBySession: Boolean = false
    private var previewTrack: AudioTrack? = null
    private var previewJob: Job? = null
    private var previewPhaseVolume: Float = 1f

    private var fadeJob: Job? = null
    private var latestSettings: SoundMixerSettings = SoundMixerSettings()
    private var isSessionPaused: Boolean = false
    private var isSessionActive: Boolean = false
    private var isDucked: Boolean = false
    private var pausedByAudioFocus: Boolean = false

    private var currentPhaseType: BreathPhaseType? = null
    private var phaseRemainingMs: Long = 0L
    private var phaseTotalMs: Long = 0L

    var onAudioFocusPauseRequested: (() -> Unit)? = null
    var onAudioFocusResumeRequested: (() -> Unit)? = null
    var onPreviewStateChanged: ((PhaseSlot?) -> Unit)? = null

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var focusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        scope.launch {
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    pausedByAudioFocus = false
                    if (isSessionActive && !isSessionPaused) {
                        onAudioFocusPauseRequested?.invoke()
                    } else {
                        stopPreview()
                    }
                }

                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    if (isSessionActive && !isSessionPaused) {
                        pausedByAudioFocus = true
                        onAudioFocusPauseRequested?.invoke()
                    } else {
                        stopPreview()
                    }
                }

                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    isDucked = true
                    applyLiveGainsLocked()
                }

                AudioManager.AUDIOFOCUS_GAIN -> {
                    isDucked = false
                    if (pausedByAudioFocus) {
                        pausedByAudioFocus = false
                        onAudioFocusResumeRequested?.invoke()
                    } else {
                        applyLiveGainsLocked()
                    }
                }
            }
        }
    }

    fun updateSettings(settings: SoundMixerSettings, currentPracticeId: String?, currentPhase: BreathPhaseType?) {
        scope.launch {
            mutex.withLock {
                val previousMixMode = latestSettings.mixWithOtherApps
                latestSettings = settings
                if (isSessionActive && !isSessionPaused && previousMixMode != settings.mixWithOtherApps) {
                    if (settings.mixWithOtherApps) {
                        abandonAudioFocus()
                    } else {
                        requestAudioFocus()
                    }
                }

                if (isSessionActive && currentPhase != null && currentPhase != BreathPhaseType.TRANSITION) {
                    val config = settings.effectiveConfigFor(currentPracticeId)
                    prepareSlotsForConfigLocked(config)
                    transitionToPhaseLocked(currentPhase, config, settings.crossfadeMs)
                } else {
                    applyLiveGainsLocked()
                }
            }
        }
    }

    fun updatePhaseProgress(remainingMs: Long, totalMs: Long) {
        scope.launch {
            mutex.withLock {
                phaseRemainingMs = remainingMs
                phaseTotalMs = totalMs
                if (isSessionActive && !isSessionPaused && fadeJob?.isActive != true) {
                    val fadeMult = calculateEndOfPhaseFadeMultiplierLocked()
                    val master = effectiveMasterGainLocked()
                    val activeSlotType = activeSlot
                    if (activeSlotType != null && activeSoundId != SoundLibrary.ID_SILENCE) {
                        val slot = slots.getValue(activeSlotType)
                        val baseGain = activePhaseVolume * master
                        val finalGain = (baseGain * fadeMult).coerceIn(0f, 1f)
                        slot.currentGain = finalGain
                        try {
                            slot.track?.setVolume(finalGain)
                        } catch (_: IllegalStateException) {
                        }
                    }
                }
            }
        }
    }

    private fun calculateEndOfPhaseFadeMultiplierLocked(): Float {
        val phaseType = currentPhaseType ?: return 1.0f
        if (!latestSettings.isPhaseFadeEnabled(phaseType)) return 1.0f
        if (phaseTotalMs <= 0L || phaseRemainingMs <= 0L) return 1.0f

        val requestedFadeMs = (latestSettings.endOfPhaseFadeSec * 1000f).toLong()
        val maxAllowedFadeMs = phaseTotalMs / 2L
        val effectiveFadeMs = minOf(requestedFadeMs, maxAllowedFadeMs).coerceAtLeast(100L)

        if (phaseRemainingMs > effectiveFadeMs) return 1.0f

        return (phaseRemainingMs.toFloat() / effectiveFadeMs.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Prepares players for the given practice and transitions smoothly to [phaseType].
     * When chaining with a 0s pause, only phase assignments are re-evaluated without stopping active audio.
     */
    fun onPhaseChanged(
        phaseType: BreathPhaseType,
        practiceId: String?,
        settings: SoundMixerSettings
    ) {
        scope.launch {
            mutex.withLock {
                latestSettings = settings
                currentPhaseType = phaseType
                if (!isSessionActive) {
                    isSessionActive = true
                    isSessionPaused = false
                    if (!settings.mixWithOtherApps) {
                        requestAudioFocus()
                    }
                }
                stopPreviewInternal()

                if (phaseType == BreathPhaseType.TRANSITION) {
                    // Fade out phase loops smoothly during practice pause transition
                    activeSoundId = SoundLibrary.ID_SILENCE
                    activePhaseVolume = 0f
                    for (slot in slots.values) {
                        slot.targetGain = 0f
                    }
                    startFadeLoopLocked(settings.crossfadeMs)
                    return@withLock
                }

                val config = settings.effectiveConfigFor(practiceId)
                prepareSlotsForConfigLocked(config)
                transitionToPhaseLocked(phaseType, config, settings.crossfadeMs)
            }
        }
    }

    fun playTransitionBell(settings: SoundMixerSettings) {
        scope.launch {
            mutex.withLock {
                latestSettings = settings
                if (settings.isMuted || settings.bellVolume <= 0.001f) return@withLock
                val effectiveVol = (settings.bellVolume * settings.masterVolume * duckMultiplier()).coerceIn(0f, 1f)
                if (effectiveVol <= 0.001f) return@withLock

                val pcm = cacheManager.getOrLoadSound(SoundLibrary.ID_TRANSITION_BELL) ?: return@withLock
                val track = bellTrack ?: createStaticTrack(pcm, loop = false)?.also { bellTrack = it } ?: return@withLock
                bellWasPausedBySession = false
                try {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.stop()
                    }
                    track.reloadStaticData()
                    track.setVolume(effectiveVol)
                    if (!isSessionPaused) {
                        track.play()
                    } else {
                        bellWasPausedBySession = true
                    }
                } catch (_: IllegalStateException) {
                    bellTrack?.release()
                    bellTrack = createStaticTrack(pcm, loop = false)?.also {
                        it.setVolume(effectiveVol)
                        if (!isSessionPaused) {
                            it.play()
                        } else {
                            bellWasPausedBySession = true
                        }
                    }
                }
            }
        }
    }

    fun pauseSession() {
        scope.launch {
            mutex.withLock {
                isSessionPaused = true
                fadeJob?.cancel()
                for (slot in slots.values) {
                    try {
                        if (slot.track?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            slot.track?.pause()
                        }
                    } catch (_: IllegalStateException) {
                    }
                }
                bellTrack?.let { bell ->
                    try {
                        if (bell.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            bell.pause()
                            bellWasPausedBySession = true
                        }
                    } catch (_: IllegalStateException) {
                    }
                }
            }
        }
    }

    fun resumeSession() {
        scope.launch {
            mutex.withLock {
                isSessionPaused = false
                pausedByAudioFocus = false
                if (isSessionActive && !latestSettings.mixWithOtherApps) {
                    requestAudioFocus()
                }
                val master = effectiveMasterGainLocked()
                for ((slotType, slot) in slots) {
                    val isCurrent = slotType == activeSlot && activeSoundId != SoundLibrary.ID_SILENCE
                    val desiredGain = if (isCurrent) activePhaseVolume * master else 0f
                    slot.targetGain = desiredGain
                    slot.currentGain = desiredGain
                    slot.track?.let { t ->
                        try {
                            t.setVolume(desiredGain)
                            if (desiredGain > 0.0005f || isCurrent) {
                                if (t.playState != AudioTrack.PLAYSTATE_PLAYING) {
                                    t.play()
                                }
                            }
                        } catch (_: IllegalStateException) {
                        }
                    }
                }
                if (bellWasPausedBySession) {
                    bellWasPausedBySession = false
                    bellTrack?.let { bell ->
                        try {
                            val bellVol = if (latestSettings.isMuted) 0f else {
                                (latestSettings.bellVolume * latestSettings.masterVolume * duckMultiplier()).coerceIn(0f, 1f)
                            }
                            bell.setVolume(bellVol)
                            bell.play()
                        } catch (_: IllegalStateException) {
                        }
                    }
                }
            }
        }
    }

    fun stopSession() {
        scope.launch {
            mutex.withLock {
                isSessionActive = false
                isSessionPaused = false
                pausedByAudioFocus = false
                isDucked = false
                bellWasPausedBySession = false
                fadeJob?.cancel()
                activeSlot = null
                activeSoundId = SoundLibrary.ID_SILENCE
                activePhaseVolume = 0f

                for (slot in slots.values) {
                    slot.currentGain = 0f
                    slot.targetGain = 0f
                    slot.soundId = null
                    releaseTrack(slot.track)
                    slot.track = null
                }
                bellTrack?.let { bell ->
                    try {
                        if (bell.playState == AudioTrack.PLAYSTATE_PLAYING ||
                            bell.playState == AudioTrack.PLAYSTATE_PAUSED
                        ) {
                            bell.stop()
                        }
                    } catch (_: IllegalStateException) {
                    }
                }
                abandonAudioFocus()
            }
        }
    }

    fun togglePreview(slot: PhaseSlot, soundId: String, phaseVolume: Float, settings: SoundMixerSettings) {
        scope.launch {
            mutex.withLock {
                latestSettings = settings
                val currentlyPreviewing = previewJob?.isActive == true
                val prevTrack = previewTrack
                if (currentlyPreviewing && prevTrack != null) {
                    stopPreviewInternal()
                    if (previewSlot == slot) {
                        return@withLock
                    }
                }

                if (soundId == SoundLibrary.ID_SILENCE) {
                    onPreviewStateChanged?.invoke(null)
                    return@withLock
                }

                val pcm = cacheManager.getOrLoadSound(soundId) ?: return@withLock
                val track = createStaticTrack(pcm, loop = true) ?: return@withLock
                val vol = if (settings.isMuted) 0f else (phaseVolume * settings.masterVolume).coerceIn(0f, 1f)
                track.setVolume(vol)
                track.play()
                previewTrack = track
                previewSlot = slot
                previewPhaseVolume = phaseVolume
                onPreviewStateChanged?.invoke(slot)

                previewJob = scope.launch {
                    delay(4500L)
                    mutex.withLock {
                        if (previewSlot == slot) {
                            stopPreviewInternal()
                        }
                    }
                }
            }
        }
    }

    fun stopPreview() {
        scope.launch {
            mutex.withLock {
                stopPreviewInternal()
            }
        }
    }

    private var previewSlot: PhaseSlot? = null

    private fun stopPreviewInternal() {
        previewJob?.cancel()
        previewJob = null
        previewSlot = null
        previewPhaseVolume = 1f
        releaseTrack(previewTrack)
        previewTrack = null
        onPreviewStateChanged?.invoke(null)
    }

    private suspend fun prepareSlotsForConfigLocked(config: PhaseSoundConfig) {
        ensureSlotLoaded(PhaseSlot.INHALE, config.inhaleSoundId)
        ensureSlotLoaded(PhaseSlot.HOLD, config.holdSoundId)
        ensureSlotLoaded(PhaseSlot.EXHALE, config.exhaleSoundId)
    }

    private suspend fun ensureSlotLoaded(slotType: PhaseSlot, desiredSoundId: String) {
        val slot = slots.getValue(slotType)
        if (slot.soundId == desiredSoundId && (desiredSoundId == SoundLibrary.ID_SILENCE || slot.track != null)) {
            return
        }

        // Do not tear down a slot that is currently playing the active sound during a 0s transition
        if (slotType == activeSlot && slot.soundId == activeSoundId && slot.track != null &&
            slot.soundId == desiredSoundId
        ) {
            return
        }

        if (slotType != activeSlot) {
            releaseTrack(slot.track)
            slot.track = null
            slot.currentGain = 0f
            slot.targetGain = 0f
            slot.soundId = desiredSoundId
            if (desiredSoundId != SoundLibrary.ID_SILENCE) {
                val pcm = cacheManager.getOrLoadSound(desiredSoundId)
                if (pcm != null) {
                    slot.track = createStaticTrack(pcm, loop = true)?.apply { setVolume(0f) }
                }
            }
        }
    }

    private suspend fun transitionToPhaseLocked(
        phaseType: BreathPhaseType,
        config: PhaseSoundConfig,
        crossfadeMs: Int
    ) {
        val targetSlotType = PhaseSlot.fromBreathPhase(phaseType) ?: return
        val (desiredSoundId, desiredPhaseVol) = config.soundForPhase(phaseType)
        val master = effectiveMasterGainLocked()

        // If the currently playing sound matches the incoming phase's sound, keep it playing without restarting!
        val currentActiveSlot = activeSlot
        val currentSlotPlayer = currentActiveSlot?.let { slots[it] }
        if (desiredSoundId != SoundLibrary.ID_SILENCE &&
            currentActiveSlot != null &&
            currentSlotPlayer?.soundId == desiredSoundId &&
            currentSlotPlayer.track != null
        ) {
            activeSoundId = desiredSoundId
            activePhaseVolume = desiredPhaseVol
            val newTargetGain = desiredPhaseVol * master
            for ((slotType, slot) in slots) {
                slot.targetGain = if (slotType == currentActiveSlot) newTargetGain else 0f
            }
            if (!isSessionPaused) {
                try {
                    if (currentSlotPlayer.track?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        currentSlotPlayer.track?.setVolume(currentSlotPlayer.currentGain)
                        currentSlotPlayer.track?.play()
                    }
                } catch (_: IllegalStateException) {
                }
                startFadeLoopLocked(crossfadeMs)
            }
            return
        }

        // Ensure target slot has the desired sound loaded (it might need reloading if it previously held active sound)
        val targetSlot = slots.getValue(targetSlotType)
        if (targetSlot.soundId != desiredSoundId || (desiredSoundId != SoundLibrary.ID_SILENCE && targetSlot.track == null)) {
            releaseTrack(targetSlot.track)
            targetSlot.track = null
            targetSlot.currentGain = 0f
            targetSlot.soundId = desiredSoundId
            if (desiredSoundId != SoundLibrary.ID_SILENCE) {
                val pcm = cacheManager.getOrLoadSound(desiredSoundId)
                if (pcm != null) {
                    targetSlot.track = createStaticTrack(pcm, loop = true)?.apply { setVolume(0f) }
                }
            }
        }

        activeSlot = targetSlotType
        activeSoundId = desiredSoundId
        activePhaseVolume = desiredPhaseVol

        for ((slotType, slot) in slots) {
            slot.targetGain = if (slotType == targetSlotType && desiredSoundId != SoundLibrary.ID_SILENCE) {
                desiredPhaseVol * master
            } else {
                0f
            }
        }

        if (!isSessionPaused) {
            if (desiredSoundId != SoundLibrary.ID_SILENCE) {
                targetSlot.track?.let { t ->
                    try {
                        t.setVolume(targetSlot.currentGain)
                        if (t.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            t.play()
                        }
                    } catch (_: IllegalStateException) {
                    }
                }
            }
            startFadeLoopLocked(crossfadeMs)
        }
    }

    private fun startFadeLoopLocked(crossfadeMs: Int) {
        fadeJob?.cancel()
        val durationMs = crossfadeMs.coerceIn(300, 800)
        val startGains = slots.mapValues { it.value.currentGain }
        val targetGains = slots.mapValues { it.value.targetGain }

        fadeJob = scope.launch {
            val steps = maxOf(1, durationMs / 16)
            for (step in 1..steps) {
                if (!isActive) return@launch
                val progress = step.toFloat() / steps
                // Smooth cosine S-curve interpolation to eliminate clicks
                val eased = (0.5 - 0.5 * cos(PI * progress)).toFloat()

                mutex.withLock {
                    if (isSessionPaused || !isSessionActive) return@launch
                    for ((slotType, slot) in slots) {
                        val s = startGains[slotType] ?: 0f
                        val e = targetGains[slotType] ?: 0f
                        val gain = (s + (e - s) * eased).coerceIn(0f, 1f)
                        slot.currentGain = gain
                        try {
                            slot.track?.setVolume(gain)
                        } catch (_: IllegalStateException) {
                        }
                    }
                }
                delay(16L)
            }

            mutex.withLock {
                if (!isSessionActive) return@launch
                for ((slotType, slot) in slots) {
                    val finalGain = (targetGains[slotType] ?: 0f).coerceIn(0f, 1f)
                    slot.currentGain = finalGain
                    try {
                        slot.track?.setVolume(finalGain)
                        if (finalGain <= 0.0005f && slot.track?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            slot.track?.pause()
                        }
                    } catch (_: IllegalStateException) {
                    }
                }
            }
        }
    }

    private fun applyLiveGainsLocked() {
        fadeJob?.cancel()
        val master = effectiveMasterGainLocked()
        val currentActive = activeSlot
        for ((slotType, slot) in slots) {
            val isCurrent = slotType == currentActive && activeSoundId != SoundLibrary.ID_SILENCE
            val desired = if (isCurrent) (activePhaseVolume * master).coerceIn(0f, 1f) else 0f
            slot.targetGain = desired
            slot.currentGain = desired
            try {
                slot.track?.setVolume(desired)
            } catch (_: IllegalStateException) {
            }
        }
        if (previewTrack != null) {
            val previewVol = if (latestSettings.isMuted) 0f else {
                (previewPhaseVolume * latestSettings.masterVolume).coerceIn(0f, 1f)
            }
            try {
                previewTrack?.setVolume(previewVol)
            } catch (_: IllegalStateException) {
            }
        }
        bellTrack?.let { bell ->
            try {
                if (bell.playState == AudioTrack.PLAYSTATE_PLAYING || bell.playState == AudioTrack.PLAYSTATE_PAUSED) {
                    val bellVol = if (latestSettings.isMuted) 0f else {
                        (latestSettings.bellVolume * latestSettings.masterVolume * duckMultiplier()).coerceIn(0f, 1f)
                    }
                    bell.setVolume(bellVol)
                }
            } catch (_: IllegalStateException) {
            }
        }
    }

    private fun effectiveMasterGainLocked(): Float {
        if (latestSettings.isMuted) return 0f
        return (latestSettings.masterVolume * duckMultiplier()).coerceIn(0f, 1f)
    }

    private fun duckMultiplier(): Float = if (isDucked) 0.25f else 1f

    private fun createStaticTrack(audio: SoundSynth.PcmAudio, loop: Boolean): AudioTrack? {
        if (audio.numFrames <= 0 || audio.samples.isEmpty()) return null
        val bufferBytes = audio.samples.size * 2
        return try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(audio.sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferBytes)
                .build()

            track.write(audio.samples, 0, audio.samples.size)
            if (loop) {
                track.setLoopPoints(0, audio.numFrames, -1)
            }
            track
        } catch (_: Exception) {
            null
        }
    }

    private fun releaseTrack(track: AudioTrack?) {
        if (track == null) return
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING ||
                track.playState == AudioTrack.PLAYSTATE_PAUSED
            ) {
                track.stop()
            }
        } catch (_: IllegalStateException) {
        }
        try {
            track.release()
        } catch (_: Exception) {
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(audioAttributes)
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
                .also { focusRequest = it }
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusChangeListener)
        }
    }

    fun release() {
        stopPreview()
        stopSession()
        releaseTrack(bellTrack)
        bellTrack = null
    }
}
