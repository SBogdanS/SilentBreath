package com.silentbreath.app.audio

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class SoundCacheState(
    val isGenerating: Boolean = false,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val readySoundIds: Set<String> = emptySet()
) {
    val progress: Float
        get() = if (totalCount > 0) completedCount.toFloat() / totalCount else 1f
}

/**
 * Generates synthesized PCM loops on a background coroutine on first launch,
 * caches them as WAV files in app cacheDir, and loads from cache on subsequent launches.
 */
class SoundCacheManager(context: Context) {

    private val cacheDir = File(context.cacheDir, "sound_cache_v1").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val generationMutex = Mutex()
    private val memoryCache = ConcurrentHashMap<String, SoundSynth.PcmAudio>()

    private val _state = MutableStateFlow(SoundCacheState())
    val state: StateFlow<SoundCacheState> = _state.asStateFlow()

    @Volatile
    private var started = false

    fun ensurePreloaded() {
        if (started) return
        started = true
        scope.launch {
            val synthesizable = SoundLibrary.sounds.filter { !it.isSilence && it.generator != null }
            val total = synthesizable.size + 1 // +1 for transition bell
            val ready = mutableSetOf<String>()

            // Check which files already exist in cache
            val missing = mutableListOf<Pair<String, () -> SoundSynth.PcmAudio>>()
            for (def in synthesizable) {
                val file = wavFile(def.id)
                if (isValidCacheFile(file)) {
                    ready.add(def.id)
                } else {
                    def.generator?.let { missing.add(def.id to it) }
                }
            }
            if (!isValidCacheFile(wavFile(SoundLibrary.ID_TRANSITION_BELL))) {
                missing.add(SoundLibrary.ID_TRANSITION_BELL to { SoundSynth.generateTransitionBell() })
            } else {
                ready.add(SoundLibrary.ID_TRANSITION_BELL)
            }

            if (missing.isEmpty()) {
                _state.value = SoundCacheState(
                    isGenerating = false,
                    completedCount = total,
                    totalCount = total,
                    readySoundIds = ready
                )
                return@launch
            }

            _state.value = SoundCacheState(
                isGenerating = true,
                completedCount = ready.size,
                totalCount = total,
                readySoundIds = ready.toSet()
            )

            for ((id, generator) in missing) {
                generationMutex.withLock {
                    val file = wavFile(id)
                    if (!isValidCacheFile(file)) {
                        val audio = generator()
                        SoundSynth.writeWavFile(audio, file)
                        memoryCache[id] = audio
                    }
                    ready.add(id)
                    _state.value = SoundCacheState(
                        isGenerating = ready.size < total,
                        completedCount = ready.size,
                        totalCount = total,
                        readySoundIds = ready.toSet()
                    )
                }
            }
        }
    }

    suspend fun getOrLoadSound(soundId: String): SoundSynth.PcmAudio? = withContext(Dispatchers.IO) {
        if (soundId == SoundLibrary.ID_SILENCE) return@withContext null

        memoryCache[soundId]?.let { return@withContext it }

        val file = wavFile(soundId)
        if (isValidCacheFile(file)) {
            SoundSynth.readWavPcm(file)?.let { loaded ->
                memoryCache[soundId] = loaded
                return@withContext loaded
            }
        }

        generationMutex.withLock {
            memoryCache[soundId]?.let { return@withLock it }
            val rechecked = SoundSynth.readWavPcm(file)
            if (rechecked != null) {
                memoryCache[soundId] = rechecked
                return@withLock rechecked
            }

            val audio = if (soundId == SoundLibrary.ID_TRANSITION_BELL) {
                SoundSynth.generateTransitionBell()
            } else {
                SoundLibrary.findById(soundId).generator?.invoke()
            } ?: return@withLock null

            SoundSynth.writeWavFile(audio, file)
            memoryCache[soundId] = audio
            audio
        }
    }

    private fun wavFile(soundId: String): File = File(cacheDir, "$soundId.wav")

    private fun isValidCacheFile(file: File): Boolean = file.exists() && file.length() > 44L
}
