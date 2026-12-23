package com.silentbreath.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.silentbreath.app.R
import com.silentbreath.app.SilentBreathApp
import com.silentbreath.app.audio.PhaseSlot
import com.silentbreath.app.audio.SoundCacheState
import com.silentbreath.app.data.CustomPracticeRepository
import com.silentbreath.app.data.PhaseSoundConfig
import com.silentbreath.app.data.SoundMixerSettings
import com.silentbreath.app.model.MetronomeBeatEvent
import com.silentbreath.app.model.MetronomeMode
import com.silentbreath.app.model.MetronomeSoundType
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.model.RoutineItem
import com.silentbreath.app.model.SessionStats
import com.silentbreath.app.model.TimeSignature
import com.silentbreath.app.model.VisualColorTheme
import com.silentbreath.app.model.VisualSettings
import com.silentbreath.app.model.VisualStyle
import com.silentbreath.app.util.Formatters
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.ceil

data class ActiveSessionState(
    val sessionId: Long = 0L,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isPreparing: Boolean = false,
    val prepSecondsRemaining: Int = 0,
    val currentPracticeIndex: Int = 0,
    val currentPhaseIndex: Int = 0,
    val phaseTenthsRemaining: Int = 40,
    val phaseTotalTenths: Int = 40,
    val phaseRemainingMs: Long = 4000L,
    val phaseTotalMs: Long = 4000L,
    val currentCycle: Int = 1,
    val totalCyclesForPractice: Int = 12,
    val sessionElapsedSeconds: Int = 0,
    val sessionTotalSeconds: Int = 17 * 60,
    val isTransitioning: Boolean = false,
    val transitionSecondsRemaining: Int = 0,
    val transitionRemainingMs: Long = 0L
) {
    val phaseSecondsRemaining: Int
        get() = ceil(phaseRemainingMs / 1000.0).toInt().coerceAtLeast(1)

    val phaseTotalSeconds: Int
        get() = ceil(phaseTotalMs / 1000.0).toInt().coerceAtLeast(1)
}

class SilentBreathViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SilentBreathApp
    private val controller = app.sessionController
    private val settingsRepo = app.soundSettingsRepository
    private val customPracticeRepo = app.customPracticeRepository

    private val visualSettingsRepo = app.visualSettingsRepository

    val allPractices: StateFlow<List<PracticeItem>> = controller.allPractices
    val customPractices: StateFlow<List<PracticeItem>> = controller.customPractices
    val selectedPracticeIds: StateFlow<Set<String>> = controller.selectedPracticeIds
    val builderChain: StateFlow<List<PracticeItem>> = controller.builderChain
    val activeSessionChain: StateFlow<List<PracticeItem>> = controller.activeSessionChain
    val routines: StateFlow<List<RoutineItem>> = controller.routines
    val sessionState: StateFlow<ActiveSessionState> = controller.sessionState
    val sessionStats: StateFlow<SessionStats> = controller.sessionStats
    val soundSettings: StateFlow<SoundMixerSettings> = controller.soundSettings
    val visualSettings: StateFlow<VisualSettings> = controller.visualSettings
    val soundCacheState: StateFlow<SoundCacheState> = controller.cacheManager.state
    val previewingSlot: StateFlow<PhaseSlot?> = controller.previewingSlot
    val isPreviewingMetronome: StateFlow<Boolean> = controller.isPreviewingMetronome
    val metronomeBeatEvents: SharedFlow<MetronomeBeatEvent> = controller.metronomeBeatEvents
    val sessionCompletedEvents: StateFlow<Int> = controller.sessionCompletedEvents
    val sessionErrorMessage: StateFlow<String?> = controller.sessionErrorMessage
    val chainRepeatCount: StateFlow<Int> = controller.chainRepeatCount

    fun clearSessionError() = controller.clearSessionError()

    fun togglePracticeSelection(practiceId: String) =
        controller.togglePracticeSelection(practiceId)

    fun addPracticeInstanceToChain(practiceId: String) =
        controller.addPracticeInstanceToChain(practiceId)

    fun duplicatePracticeInstance(instanceId: String) =
        controller.duplicatePracticeInstance(instanceId)

    fun removePracticeInstanceFromChain(instanceId: String) =
        controller.removePracticeInstanceFromChain(instanceId)

    fun setChainRepeatCount(count: Int) =
        controller.setChainRepeatCount(count)

    fun clearSelection() = controller.clearSelection()

    fun removePracticeFromChain(practiceId: String) =
        controller.removePracticeInstanceFromChain(practiceId)

    fun movePracticeInChain(fromIndex: Int, toIndex: Int) =
        controller.movePracticeInChain(fromIndex, toIndex)

    fun cycleTransitionPause(index: Int) =
        controller.cycleTransitionPause(index)

    fun startSessionWithChain(customList: List<PracticeItem>? = null) =
        controller.startSessionWithChain(customList)

    fun startRoutine(routine: RoutineItem) =
        controller.startRoutine(routine)

    fun testPracticeNow(practice: PracticeItem) =
        controller.startSessionWithChain(listOf(practice))

    fun saveCurrentChainAsRoutine() {
        val count = builderChain.value.size
        val formattedCount = Formatters.formatInt(count)
        val title = app.getString(R.string.routines_saved_custom_title, formattedCount)
        val subtitle = app.getString(R.string.routines_saved_custom_subtitle)
        controller.saveCurrentChainAsRoutine(title, subtitle)
    }

    fun togglePause() = controller.togglePause()

    fun skipToNextPractice() = controller.skipToNextPractice()

    fun endSessionEarly() = controller.endSessionEarly()

    fun stopSessionOnExit() = controller.stopSessionSilently()

    // Custom practices CRUD + export/import
    fun saveCustomPractice(practice: PracticeItem) {
        viewModelScope.launch {
            customPracticeRepo.upsertPractice(practice)
        }
    }

    fun deleteCustomPractice(practiceId: String) {
        viewModelScope.launch {
            customPracticeRepo.deletePractice(practiceId)
            settingsRepo.setPracticeOverride(practiceId, null)
        }
    }

    fun exportPracticeJson(practice: PracticeItem): String =
        CustomPracticeRepository.exportPracticeToJson(practice, app)

    fun importPracticeJson(rawJson: String, onResult: (Result<PracticeItem>) -> Unit) {
        val parsed = CustomPracticeRepository.parsePracticeFromJson(rawJson)
        parsed.onSuccess { practice ->
            viewModelScope.launch {
                customPracticeRepo.upsertPractice(practice)
                onResult(Result.success(practice))
            }
        }.onFailure { err ->
            onResult(Result.failure(err))
        }
    }

    // Sound Mixer actions
    fun setPhaseSound(practiceId: String?, slot: PhaseSlot, soundId: String) {
        viewModelScope.launch {
            if (practiceId == null) {
                settingsRepo.updateGlobalConfig { current ->
                    updateSlotSound(current, slot, soundId)
                }
            } else {
                val base = soundSettings.value.practiceOverrides[practiceId] ?: soundSettings.value.globalConfig
                settingsRepo.setPracticeOverride(practiceId, updateSlotSound(base, slot, soundId))
            }
        }
    }

    fun setPhaseVolume(practiceId: String?, slot: PhaseSlot, volume: Float) {
        viewModelScope.launch {
            if (practiceId == null) {
                settingsRepo.updateGlobalConfig { current ->
                    updateSlotVolume(current, slot, volume)
                }
            } else {
                val base = soundSettings.value.practiceOverrides[practiceId] ?: soundSettings.value.globalConfig
                settingsRepo.setPracticeOverride(practiceId, updateSlotVolume(base, slot, volume))
            }
        }
    }

    fun setPracticeOverrideEnabled(practiceId: String, enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                val base = soundSettings.value.practiceOverrides[practiceId] ?: soundSettings.value.globalConfig
                settingsRepo.setPracticeOverride(practiceId, base)
            } else {
                settingsRepo.setPracticeOverride(practiceId, null)
            }
        }
    }

    fun setMasterVolume(volume: Float) {
        viewModelScope.launch { settingsRepo.setMasterVolume(volume) }
    }

    fun setBellVolume(volume: Float) {
        viewModelScope.launch { settingsRepo.setBellVolume(volume) }
    }

    fun setCrossfadeMs(ms: Int) {
        viewModelScope.launch { settingsRepo.setCrossfadeMs(ms) }
    }

    fun setMuted(muted: Boolean) {
        viewModelScope.launch { settingsRepo.setMuted(muted) }
    }

    fun setApplyToAllPractices(applyAll: Boolean) {
        viewModelScope.launch { settingsRepo.setApplyToAllPractices(applyAll) }
    }

    fun setMixWithOtherApps(mix: Boolean) {
        viewModelScope.launch { settingsRepo.setMixWithOtherApps(mix) }
    }

    fun togglePreview(slot: PhaseSlot, soundId: String, phaseVolume: Float) {
        controller.soundEngine.togglePreview(slot, soundId, phaseVolume, soundSettings.value)
    }

    fun stopPreview() {
        controller.soundEngine.stopPreview()
        controller.stopMetronomePreview()
    }

    // Metronome actions
    fun setMetronomeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateMetronome { it.copy(enabled = enabled) }
        }
    }

    fun toggleMetronomeEnabled() {
        val current = soundSettings.value.metronome.enabled
        setMetronomeEnabled(!current)
    }

    fun setMetronomeMode(mode: MetronomeMode) {
        viewModelScope.launch {
            settingsRepo.updateMetronome { it.copy(mode = mode) }
        }
    }

    fun setMetronomeBpm(bpm: Int) {
        viewModelScope.launch {
            settingsRepo.updateMetronome { it.copy(bpm = bpm.coerceIn(30, 200)) }
        }
    }

    fun setMetronomeTimeSignature(signature: TimeSignature) {
        viewModelScope.launch {
            settingsRepo.updateMetronome { it.copy(timeSignature = signature) }
        }
    }

    fun setMetronomeAccentFirstBeat(accent: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateMetronome { it.copy(accentFirstBeat = accent) }
        }
    }

    fun setMetronomeSoundType(soundType: MetronomeSoundType) {
        viewModelScope.launch {
            settingsRepo.updateMetronome { it.copy(soundType = soundType) }
        }
    }

    fun setMetronomeVolume(volume: Float) {
        viewModelScope.launch {
            settingsRepo.updateMetronome { it.copy(volume = volume.coerceIn(0f, 1f)) }
        }
    }

    fun setMetronomeVisualPulse(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateMetronome { it.copy(visualPulseEnabled = enabled) }
        }
    }

    fun toggleMetronomePreview() {
        controller.toggleMetronomePreview()
    }

    // End of Phase Fade actions
    fun setEndOfPhaseFadeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setEndOfPhaseFadeEnabled(enabled) }
    }

    fun setEndOfPhaseFadeSec(sec: Float) {
        viewModelScope.launch { settingsRepo.setEndOfPhaseFadeSec(sec) }
    }

    fun setEndOfPhaseFadePhases(inhale: Boolean, holdIn: Boolean, exhale: Boolean, holdOut: Boolean) {
        viewModelScope.launch { settingsRepo.setEndOfPhaseFadePhases(inhale, holdIn, exhale, holdOut) }
    }

    // Visual Settings actions
    fun setVisualStyle(style: VisualStyle) {
        viewModelScope.launch {
            visualSettingsRepo.updateSettings { it.copy(selectedStyle = style) }
        }
    }

    fun setVisualColorTheme(theme: VisualColorTheme) {
        viewModelScope.launch {
            visualSettingsRepo.updateSettings { it.copy(colorTheme = theme) }
        }
    }

    fun setShowCycleGraph(show: Boolean) {
        viewModelScope.launch {
            visualSettingsRepo.updateSettings { it.copy(showCycleGraph = show) }
        }
    }

    fun setPrepTimerSeconds(seconds: Int) {
        viewModelScope.launch {
            visualSettingsRepo.updateSettings { it.copy(prepTimerSeconds = seconds.coerceIn(0, 30)) }
        }
    }

    fun setReduceMotion(reduce: Boolean) {
        viewModelScope.launch {
            visualSettingsRepo.updateSettings { it.copy(reduceMotion = reduce) }
        }
    }

    private fun updateSlotSound(cfg: PhaseSoundConfig, slot: PhaseSlot, soundId: String): PhaseSoundConfig =
        when (slot) {
            PhaseSlot.INHALE -> cfg.copy(inhaleSoundId = soundId)
            PhaseSlot.HOLD -> cfg.copy(holdSoundId = soundId)
            PhaseSlot.EXHALE -> cfg.copy(exhaleSoundId = soundId)
        }

    private fun updateSlotVolume(cfg: PhaseSoundConfig, slot: PhaseSlot, volume: Float): PhaseSoundConfig =
        when (slot) {
            PhaseSlot.INHALE -> cfg.copy(inhaleVolume = volume.coerceIn(0f, 1f))
            PhaseSlot.HOLD -> cfg.copy(holdVolume = volume.coerceIn(0f, 1f))
            PhaseSlot.EXHALE -> cfg.copy(exhaleVolume = volume.coerceIn(0f, 1f))
        }
}
