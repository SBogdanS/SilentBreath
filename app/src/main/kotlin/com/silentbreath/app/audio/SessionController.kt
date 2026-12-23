package com.silentbreath.app.audio

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.silentbreath.app.R
import com.silentbreath.app.data.CustomPracticeRepository
import com.silentbreath.app.data.SilentBreathRepository
import com.silentbreath.app.data.SoundMixerSettings
import com.silentbreath.app.data.SoundSettingsRepository
import com.silentbreath.app.model.BreathPhase
import com.silentbreath.app.model.BreathPhaseType
import com.silentbreath.app.model.CompletedPractice
import com.silentbreath.app.model.MetronomeBeatEvent
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.model.RoutineCategory
import com.silentbreath.app.model.RoutineChainEntry
import com.silentbreath.app.model.RoutineItem
import com.silentbreath.app.model.SessionStats
import com.silentbreath.app.ui.ActiveSessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

import com.silentbreath.app.data.VisualSettingsRepository
import com.silentbreath.app.model.VisualSettings

/**
 * Coordinates breathing session timer (0.1s precision via monotonic clock), audio phase crossfades,
 * sample-accurate metronome, foreground service lifecycle, and audio focus pause/resume events.
 */
class SessionController(
    private val appContext: Context,
    val cacheManager: SoundCacheManager,
    val settingsRepository: SoundSettingsRepository,
    val visualSettingsRepository: VisualSettingsRepository,
    val customPracticeRepository: CustomPracticeRepository,
    val soundEngine: SoundEngine,
    val metronomeEngine: MetronomeEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val soundSettings: StateFlow<SoundMixerSettings> = settingsRepository.settings
        .stateIn(scope, SharingStarted.Eagerly, SoundMixerSettings())

    val visualSettings: StateFlow<VisualSettings> = visualSettingsRepository.settings
        .stateIn(scope, SharingStarted.Eagerly, VisualSettings())

    val customPractices: StateFlow<List<PracticeItem>> = customPracticeRepository.customPractices
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val allPractices: StateFlow<List<PracticeItem>> = customPracticeRepository.customPractices
        .map { custom -> SilentBreathRepository.allPractices + custom }
        .stateIn(scope, SharingStarted.Eagerly, SilentBreathRepository.allPractices)

    val metronomeBeatEvents: SharedFlow<MetronomeBeatEvent> = metronomeEngine.beatEvents

    private val _selectedPracticeIds = MutableStateFlow(
        setOf("box_breathing", "relaxing_478", "kapalabhati")
    )
    val selectedPracticeIds: StateFlow<Set<String>> = _selectedPracticeIds.asStateFlow()

    private val _builderChain = MutableStateFlow(
        SilentBreathRepository.allPractices.filter {
            it.id in setOf("box_breathing", "relaxing_478", "kapalabhati")
        }
    )
    val builderChain: StateFlow<List<PracticeItem>> = _builderChain.asStateFlow()

    private val _routines = MutableStateFlow(SilentBreathRepository.createSampleRoutines())
    val routines: StateFlow<List<RoutineItem>> = _routines.asStateFlow()

    private val _sessionState = MutableStateFlow(ActiveSessionState())
    val sessionState: StateFlow<ActiveSessionState> = _sessionState.asStateFlow()

    private val _sessionStats = MutableStateFlow(SilentBreathRepository.getInitialSessionStats())
    val sessionStats: StateFlow<SessionStats> = _sessionStats.asStateFlow()

    private val _previewingSlot = MutableStateFlow<PhaseSlot?>(null)
    val previewingSlot: StateFlow<PhaseSlot?> = _previewingSlot.asStateFlow()

    private val _isPreviewingMetronome = MutableStateFlow(false)
    val isPreviewingMetronome: StateFlow<Boolean> = _isPreviewingMetronome.asStateFlow()

    private val _sessionCompletedEvents = MutableStateFlow(0)
    val sessionCompletedEvents: StateFlow<Int> = _sessionCompletedEvents.asStateFlow()

    private val _sessionErrorMessage = MutableStateFlow<String?>(null)
    val sessionErrorMessage: StateFlow<String?> = _sessionErrorMessage.asStateFlow()

    fun clearSessionError() {
        _sessionErrorMessage.value = null
    }

    private val _activeSessionChain = MutableStateFlow<List<PracticeItem>>(emptyList())
    val activeSessionChain: StateFlow<List<PracticeItem>> = _activeSessionChain.asStateFlow()

    private var timerJob: Job? = null
    private var activeChain: List<PracticeItem> = emptyList()
    private var nextSessionId: Long = 1L

    init {
        soundEngine.onAudioFocusPauseRequested = {
            if (_sessionState.value.isRunning && !_sessionState.value.isPaused) {
                pauseSession()
            }
        }
        soundEngine.onAudioFocusResumeRequested = {
            if (_sessionState.value.isRunning && _sessionState.value.isPaused) {
                resumeSession()
            }
        }
        soundEngine.onPreviewStateChanged = { slot ->
            _previewingSlot.value = slot
        }

        // Keep builderChain synchronized when custom practices are updated or deleted
        scope.launch {
            allPractices.collect { latestAll ->
                val byId = latestAll.associateBy { it.id }
                _builderChain.update { current ->
                    current.mapNotNull { item ->
                        byId[item.id]?.copy(
                            transitionSeconds = item.transitionSeconds,
                            useSoftBell = item.useSoftBell
                        )
                    }
                }
                _selectedPracticeIds.update { ids -> ids.filterTo(mutableSetOf()) { it in byId } }
            }
        }

        // Propagate live mixer and metronome settings updates
        scope.launch {
            soundSettings.collect { settings ->
                val state = _sessionState.value
                metronomeEngine.updateSettings(settings.metronome, settings.isMuted)
                if (state.isRunning) {
                    val practice = activeChain.getOrNull(state.currentPracticeIndex)
                    val phaseType = if (state.isTransitioning) {
                        BreathPhaseType.TRANSITION
                    } else {
                        practice?.phases?.getOrNull(state.currentPhaseIndex)?.type
                    }
                    soundEngine.updateSettings(settings, practice?.id, phaseType)
                }
            }
        }
    }

    private val _chainRepeatCount = MutableStateFlow(1)
    val chainRepeatCount: StateFlow<Int> = _chainRepeatCount.asStateFlow()

    fun setChainRepeatCount(count: Int) {
        _chainRepeatCount.value = count.coerceIn(1, 10)
    }

    fun togglePracticeSelection(practiceId: String) {
        _selectedPracticeIds.update { current ->
            if (practiceId in current) {
                _builderChain.update { list -> list.filterNot { it.id == practiceId } }
                current - practiceId
            } else {
                val item = allPractices.value.firstOrNull { it.id == practiceId }
                if (item != null) {
                    val inst = item.copy(instanceId = "${practiceId}_inst_${System.currentTimeMillis()}_${(1000..9999).random()}")
                    _builderChain.update { it + inst }
                }
                current + practiceId
            }
        }
    }

    fun addPracticeInstanceToChain(practiceId: String) {
        val target = allPractices.value.firstOrNull { it.id == practiceId } ?: return
        val newInstance = target.copy(
            instanceId = "${practiceId}_inst_${System.currentTimeMillis()}_${(1000..9999).random()}"
        )
        _builderChain.update { it + newInstance }
        _selectedPracticeIds.update { it + practiceId }
    }

    fun duplicatePracticeInstance(instanceId: String) {
        _builderChain.update { list ->
            val idx = list.indexOfFirst { it.instanceId == instanceId }
            if (idx >= 0) {
                val source = list[idx]
                val dup = source.copy(
                    instanceId = "${source.id}_inst_${System.currentTimeMillis()}_${(1000..9999).random()}"
                )
                val mutable = list.toMutableList()
                mutable.add(idx + 1, dup)
                mutable
            } else {
                list
            }
        }
    }

    fun removePracticeInstanceFromChain(instanceId: String) {
        _builderChain.update { list ->
            val updated = list.filterNot { it.instanceId == instanceId }
            _selectedPracticeIds.value = updated.map { it.id }.toSet()
            updated
        }
    }

    fun movePracticeInChain(fromIndex: Int, toIndex: Int) {
        _builderChain.update { list ->
            if (fromIndex in list.indices && toIndex in list.indices) {
                val mutable = list.toMutableList()
                val item = mutable.removeAt(fromIndex)
                mutable.add(toIndex, item)
                mutable
            } else {
                list
            }
        }
    }

    fun cycleTransitionPause(index: Int) {
        _builderChain.update { list ->
            list.mapIndexed { idx, item ->
                if (idx != index) {
                    item
                } else {
                    val nextSec = when (item.transitionSeconds) {
                        0 -> 3
                        3 -> 5
                        else -> 0
                    }
                    item.copy(transitionSeconds = nextSec, useSoftBell = nextSec > 0)
                }
            }
        }
    }

    fun clearSelection() {
        _selectedPracticeIds.value = emptySet()
        _builderChain.value = emptyList()
    }

    fun startSessionWithChain(customList: List<PracticeItem>? = null) {
        try {
            val list = customList ?: _builderChain.value
            if (list.isEmpty()) {
                _sessionErrorMessage.value = appContext.getString(R.string.error_empty_practice_chain)
                return
            }

            val validPractices = list.filter { p -> p.phases.any { it.durationTenths > 0 } }
            if (validPractices.isEmpty()) {
                _sessionErrorMessage.value = appContext.getString(R.string.error_invalid_practice_phases)
                return
            }
            _sessionErrorMessage.value = null

            // Multiply chain if repeat count > 1
            val repeatTimes = if (customList != null) 1 else _chainRepeatCount.value
            val expandedChain = ArrayList<PracticeItem>()
            for (r in 0 until repeatTimes) {
                for (p in validPractices) {
                    expandedChain.add(
                        p.copy(instanceId = "${p.id}_pass_${r}_${System.currentTimeMillis()}_${(100..999).random()}")
                    )
                }
            }

            // Cancel any lingering previous session cleanly before establishing fresh state
            timerJob?.cancel()
            timerJob = null
            _isPreviewingMetronome.value = false
            metronomeEngine.setPreviewActive(false, soundSettings.value.metronome, soundSettings.value.isMuted)

            val sessionId = nextSessionId++
            activeChain = expandedChain
            _activeSessionChain.value = activeChain

            val totalSecs = max(
                1,
                activeChain.sumOf { it.computedTotalSeconds } + activeChain.dropLast(1).sumOf { it.transitionSeconds }
            )
            val firstPractice = activeChain[0]
            val firstValidIdx = findNextNonZeroPhaseIndex(firstPractice.phases, 0) ?: 0
            val firstPhase = firstPractice.phases.getOrNull(firstValidIdx)
                ?: BreathPhase(BreathPhaseType.INHALE, 40, R.string.cue_nasal_diaphragm)
            val firstPhaseTenths = firstPhase.durationTenths.coerceAtLeast(1)
            val firstPhaseMs = firstPhaseTenths * 100L

            val prepSec = visualSettings.value.prepTimerSeconds
            val isPrep = prepSec > 0

            _sessionState.value = ActiveSessionState(
                sessionId = sessionId,
                isRunning = true,
                isPaused = false,
                isPreparing = isPrep,
                prepSecondsRemaining = prepSec,
                currentPracticeIndex = 0,
                currentPhaseIndex = firstValidIdx,
                phaseTenthsRemaining = firstPhaseTenths,
                phaseTotalTenths = firstPhaseTenths,
                phaseRemainingMs = firstPhaseMs,
                phaseTotalMs = firstPhaseMs,
                currentCycle = 1,
                totalCyclesForPractice = firstPractice.cycles,
                sessionElapsedSeconds = 0,
                sessionTotalSeconds = totalSecs,
                isTransitioning = false,
                transitionSecondsRemaining = 0,
                transitionRemainingMs = 0L
            )

            val currentSettings = soundSettings.value
            if (!isPrep) {
                soundEngine.onPhaseChanged(firstPhase.type, firstPractice.id, currentSettings)
                metronomeEngine.startSession(currentSettings.metronome, currentSettings.isMuted)
                metronomeEngine.onPhaseChanged(firstPhase.type == BreathPhaseType.INHALE)
            }
            startForegroundAudioService()
            startTimer(activeChain, sessionId, prepSec = prepSec)
        } catch (t: Throwable) {
            _sessionErrorMessage.value = appContext.getString(
                R.string.error_session_start_failed,
                t.localizedMessage ?: t.javaClass.simpleName
            )
            stopAudioAndService()
        }
    }

    fun startRoutine(routine: RoutineItem) {
        val byId = allPractices.value.associateBy { it.id }
        val entries = routine.resolveEntries()
        val practices = entries.mapNotNull { entry ->
            val p = byId[entry.practiceId] ?: return@mapNotNull null
            p.copy(
                instanceId = entry.instanceId.ifBlank { "${entry.practiceId}_inst_${System.currentTimeMillis()}_${(100..999).random()}" },
                transitionSeconds = entry.transitionSeconds,
                useSoftBell = entry.useSoftBell
            )
        }
        if (practices.isEmpty()) return
        _builderChain.value = practices
        _selectedPracticeIds.value = practices.map { it.id }.toSet()
        startSessionWithChain(practices)
    }

    fun saveCurrentChainAsRoutine(customTitle: String, customSubtitle: String) {
        val chain = _builderChain.value
        if (chain.isEmpty()) return
        val totalSeconds = chain.sumOf { it.computedTotalSeconds } + chain.dropLast(1).sumOf { it.transitionSeconds }
        val totalMinutes = max(1, (totalSeconds / 60.0).roundToInt())
        val transitionSec = chain.dropLast(1).firstOrNull { it.transitionSeconds > 0 }?.transitionSeconds ?: 0
        val noteRes = when {
            transitionSec >= 5 -> R.string.routine_evening_transition
            transitionSec > 0 -> R.string.routine_afternoon_transition
            else -> R.string.routine_morning_transition
        }
        val chainEntries = chain.map { item ->
            RoutineChainEntry(
                instanceId = item.instanceId,
                practiceId = item.id,
                transitionSeconds = item.transitionSeconds,
                useSoftBell = item.useSoftBell
            )
        }
        val newRoutine = RoutineItem(
            id = "custom_${System.currentTimeMillis()}",
            customTitle = customTitle,
            customSubtitle = customSubtitle,
            totalMinutes = totalMinutes,
            practiceCount = chain.size,
            transitionNoteResId = noteRes,
            transitionSeconds = transitionSec,
            stepTitleResIds = chain.map { it.titleResId },
            stepCustomTitles = chain.map { it.resolveTitle(appContext) },
            timesPracticed = 1,
            isStreakFavorite = false,
            category = RoutineCategory.ALL_SAVED,
            practiceIds = chain.map { it.id },
            chainEntries = chainEntries,
            lastPracticedMillis = System.currentTimeMillis()
        )
        _routines.update { listOf(newRoutine) + it }
    }

    private fun startTimer(chain: List<PracticeItem>, sessionId: Long, initialElapsedMs: Long = 0L, prepSec: Int = 0) {
        timerJob?.cancel()
        timerJob = scope.launch {
            var lastTickMs = SystemClock.elapsedRealtime()
            var elapsedMs = initialElapsedMs
            var phaseRemMs = _sessionState.value.phaseRemainingMs
            var transitionRemMs = _sessionState.value.transitionRemainingMs
            var prepRemMs = prepSec * 1000L

            while (isActive) {
                delay(50L)
                val now = SystemClock.elapsedRealtime()
                val deltaMs = (now - lastTickMs).coerceAtLeast(0L)
                lastTickMs = now

                val state = _sessionState.value
                if (!state.isRunning || state.sessionId != sessionId) break
                if (state.isPaused) continue

                if (state.isPreparing) {
                    prepRemMs -= deltaMs
                    if (prepRemMs <= 0L) {
                        val firstPractice = chain.getOrNull(0) ?: break
                        val firstValidIdx = findNextNonZeroPhaseIndex(firstPractice.phases, 0) ?: 0
                        val firstPhase = firstPractice.phases.getOrNull(firstValidIdx)
                            ?: BreathPhase(BreathPhaseType.INHALE, 40, R.string.cue_nasal_diaphragm)
                        _sessionState.value = state.copy(isPreparing = false, prepSecondsRemaining = 0)
                        val currentSettings = soundSettings.value
                        soundEngine.onPhaseChanged(firstPhase.type, firstPractice.id, currentSettings)
                        metronomeEngine.startSession(currentSettings.metronome, currentSettings.isMuted)
                        metronomeEngine.onPhaseChanged(firstPhase.type == BreathPhaseType.INHALE)
                    } else {
                        val secRem = ceil(prepRemMs / 1000.0).toInt().coerceAtLeast(1)
                        if (secRem != state.prepSecondsRemaining) {
                            _sessionState.value = state.copy(prepSecondsRemaining = secRem)
                        }
                    }
                    continue
                }

                elapsedMs += deltaMs
                val newElapsedSec = (elapsedMs / 1000L).toInt()

                if (state.isTransitioning) {
                    transitionRemMs -= deltaMs
                    if (transitionRemMs <= 0L) {
                        val nextPracticeIdx = state.currentPracticeIndex + 1
                        if (nextPracticeIdx < chain.size) {
                            phaseRemMs = enterPractice(chain[nextPracticeIdx], nextPracticeIdx, newElapsedSec)
                        } else {
                            completeSession(chain)
                            break
                        }
                    } else {
                        val secRem = ceil(transitionRemMs / 1000.0).toInt().coerceAtLeast(1)
                        if (secRem != state.transitionSecondsRemaining ||
                            newElapsedSec != state.sessionElapsedSeconds
                        ) {
                            _sessionState.value = state.copy(
                                transitionSecondsRemaining = secRem,
                                transitionRemainingMs = transitionRemMs,
                                sessionElapsedSeconds = newElapsedSec
                            )
                        }
                    }
                    continue
                }

                val currentPractice = chain.getOrNull(state.currentPracticeIndex) ?: break
                val currentPhases = currentPractice.phases
                phaseRemMs -= deltaMs
                soundEngine.updatePhaseProgress(phaseRemMs, state.phaseTotalMs)

                if (phaseRemMs > 0L) {
                    val tenthsRem = ceil(phaseRemMs / 100.0).toInt().coerceAtLeast(1)
                    if (tenthsRem != state.phaseTenthsRemaining ||
                        newElapsedSec != state.sessionElapsedSeconds
                    ) {
                        _sessionState.value = state.copy(
                            phaseTenthsRemaining = tenthsRem,
                            phaseRemainingMs = phaseRemMs,
                            sessionElapsedSeconds = newElapsedSec
                        )
                    }
                } else {
                    val nextPhaseIdx = findNextNonZeroPhaseIndex(currentPhases, state.currentPhaseIndex + 1)
                    if (nextPhaseIdx != null) {
                        val nextPhase = currentPhases[nextPhaseIdx]
                        val nextTenths = nextPhase.durationTenths.coerceAtLeast(1)
                        phaseRemMs = nextTenths * 100L
                        _sessionState.value = state.copy(
                            currentPhaseIndex = nextPhaseIdx,
                            phaseTenthsRemaining = nextTenths,
                            phaseTotalTenths = nextTenths,
                            phaseRemainingMs = phaseRemMs,
                            phaseTotalMs = phaseRemMs,
                            sessionElapsedSeconds = newElapsedSec
                        )
                        soundEngine.onPhaseChanged(nextPhase.type, currentPractice.id, soundSettings.value)
                        metronomeEngine.onPhaseChanged(nextPhase.type == BreathPhaseType.INHALE)
                    } else {
                        val nextCycle = state.currentCycle + 1
                        if (nextCycle <= currentPractice.cycles) {
                            val firstPhaseIdx = findNextNonZeroPhaseIndex(currentPhases, 0)
                            if (firstPhaseIdx != null) {
                                val firstPhase = currentPhases[firstPhaseIdx]
                                val firstTenths = firstPhase.durationTenths.coerceAtLeast(1)
                                phaseRemMs = firstTenths * 100L
                                _sessionState.value = state.copy(
                                    currentPhaseIndex = firstPhaseIdx,
                                    currentCycle = nextCycle,
                                    phaseTenthsRemaining = firstTenths,
                                    phaseTotalTenths = firstTenths,
                                    phaseRemainingMs = phaseRemMs,
                                    phaseTotalMs = phaseRemMs,
                                    sessionElapsedSeconds = newElapsedSec
                                )
                                soundEngine.onPhaseChanged(firstPhase.type, currentPractice.id, soundSettings.value)
                                metronomeEngine.onPhaseChanged(firstPhase.type == BreathPhaseType.INHALE)
                            }
                        } else {
                            val nextPracticeIdx = state.currentPracticeIndex + 1
                            if (nextPracticeIdx < chain.size) {
                                if (currentPractice.transitionSeconds > 0) {
                                    transitionRemMs = currentPractice.transitionSeconds * 1000L
                                    _sessionState.value = state.copy(
                                        isTransitioning = true,
                                        transitionSecondsRemaining = currentPractice.transitionSeconds,
                                        transitionRemainingMs = transitionRemMs,
                                        sessionElapsedSeconds = newElapsedSec
                                    )
                                    soundEngine.onPhaseChanged(
                                        BreathPhaseType.TRANSITION,
                                        currentPractice.id,
                                        soundSettings.value
                                    )
                                    soundEngine.playTransitionBell(soundSettings.value)
                                    metronomeEngine.onPhaseChanged(false)
                                } else {
                                    // 0s pause: re-evaluate phase assignments without stopping/resetting sound engine or metronome
                                    phaseRemMs = enterPractice(chain[nextPracticeIdx], nextPracticeIdx, newElapsedSec)
                                }
                            } else {
                                completeSession(chain)
                                break
                            }
                        }
                    }
                }
            }
        }
    }

    private fun enterPractice(nextPractice: PracticeItem, nextPracticeIdx: Int, newElapsed: Int): Long {
        val firstPhaseIdx = findNextNonZeroPhaseIndex(nextPractice.phases, 0) ?: 0
        val firstPhase = nextPractice.phases.getOrNull(firstPhaseIdx)
            ?: BreathPhase(BreathPhaseType.INHALE, 40, R.string.cue_nasal_diaphragm)
        val firstTenths = firstPhase.durationTenths.coerceAtLeast(1)
        val firstMs = firstTenths * 100L

        _sessionState.value = _sessionState.value.copy(
            isTransitioning = false,
            transitionSecondsRemaining = 0,
            transitionRemainingMs = 0L,
            currentPracticeIndex = nextPracticeIdx,
            currentPhaseIndex = firstPhaseIdx,
            phaseTenthsRemaining = firstTenths,
            phaseTotalTenths = firstTenths,
            phaseRemainingMs = firstMs,
            phaseTotalMs = firstMs,
            currentCycle = 1,
            totalCyclesForPractice = nextPractice.cycles,
            sessionElapsedSeconds = newElapsed
        )
        soundEngine.onPhaseChanged(firstPhase.type, nextPractice.id, soundSettings.value)
        metronomeEngine.onPhaseChanged(firstPhase.type == BreathPhaseType.INHALE)
        return firstMs
    }

    /**
     * Finds the next phase with durationTenths > 0 so 0-second phases are skipped without a sound glitch.
     */
    internal fun findNextNonZeroPhaseIndex(phases: List<BreathPhase>, startIndex: Int): Int? =
        SessionPhaseFinder.findNextNonZeroPhaseIndex(phases, startIndex)

    private fun completeSession(chain: List<PracticeItem>) {
        val elapsedSecs = _sessionState.value.sessionElapsedSeconds
        val totalCycles = chain.sumOf { it.cycles }
        val exhales = chain.flatMap { it.phases }.filter {
            it.type == BreathPhaseType.EXHALE && it.durationTenths > 0
        }
        val avgExhale = if (exhales.isNotEmpty()) exhales.map { it.durationSeconds }.average() else 5.1

        val breakdownList = chain.mapIndexed { idx, p ->
            CompletedPractice(
                number = idx + 1,
                titleResId = p.titleResId,
                customTitle = p.resolveTitle(appContext),
                subtitleResId = p.subtitleResId,
                customSubtitle = p.resolveSubtitle(appContext),
                durationMinutes = p.durationMinutes,
                cycles = p.cycles
            )
        }

        _sessionStats.value = SessionStats(
            sequenceTitleResId = R.string.complete_mindful_subtitle,
            totalSeconds = if (elapsedSecs > 0) elapsedSecs else max(1, chain.sumOf { it.computedTotalSeconds }),
            cyclesCompleted = if (totalCycles > 0) totalCycles else 1,
            avgExhaleSeconds = avgExhale,
            streakDays = _sessionStats.value.streakDays + 1,
            pacingAccuracy = 100,
            completedAtMillis = System.currentTimeMillis(),
            breakdown = breakdownList
        )

        stopAudioAndService()
        _sessionCompletedEvents.update { it + 1 }
    }

    fun togglePause() {
        if (!_sessionState.value.isRunning) return
        if (_sessionState.value.isPaused) resumeSession() else pauseSession()
    }

    fun pauseSession() {
        _sessionState.update { it.copy(isPaused = true) }
        soundEngine.pauseSession()
        metronomeEngine.pauseSession()
    }

    fun resumeSession() {
        _sessionState.update { it.copy(isPaused = false) }
        soundEngine.resumeSession()
        metronomeEngine.resumeSession()
    }

    fun skipToNextPractice() {
        val chain = activeChain.ifEmpty { _builderChain.value }
        val state = _sessionState.value
        if (!state.isRunning) return
        val nextIdx = state.currentPracticeIndex + 1
        if (nextIdx < chain.size) {
            val nextPractice = chain[nextIdx]
            val firstPhaseIdx = findNextNonZeroPhaseIndex(nextPractice.phases, 0) ?: 0
            val firstPhase = nextPractice.phases.getOrNull(firstPhaseIdx)
                ?: BreathPhase(BreathPhaseType.INHALE, 40, R.string.cue_nasal_diaphragm)
            val firstTenths = firstPhase.durationTenths.coerceAtLeast(1)
            val firstMs = firstTenths * 100L

            _sessionState.value = state.copy(
                isTransitioning = false,
                transitionSecondsRemaining = 0,
                transitionRemainingMs = 0L,
                currentPracticeIndex = nextIdx,
                currentPhaseIndex = firstPhaseIdx,
                phaseTenthsRemaining = firstTenths,
                phaseTotalTenths = firstTenths,
                phaseRemainingMs = firstMs,
                phaseTotalMs = firstMs,
                currentCycle = 1,
                totalCyclesForPractice = nextPractice.cycles
            )
            soundEngine.onPhaseChanged(firstPhase.type, nextPractice.id, soundSettings.value)
            metronomeEngine.onPhaseChanged(firstPhase.type == BreathPhaseType.INHALE)
            // Restart timer loop with fresh phaseRemainingMs for the skipped practice
            startTimer(chain, state.sessionId, state.sessionElapsedSeconds * 1000L)
        } else {
            completeSession(chain)
        }
    }

    fun endSessionEarly() {
        val chain = activeChain.ifEmpty { _builderChain.value }
        completeSession(chain)
    }

    fun stopSessionSilently() {
        stopAudioAndService()
    }

    fun toggleMetronomePreview() {
        val next = !_isPreviewingMetronome.value
        _isPreviewingMetronome.value = next
        val settings = soundSettings.value
        metronomeEngine.setPreviewActive(
            active = next,
            settings = settings.metronome.copy(enabled = true),
            masterMuted = settings.isMuted
        )
    }

    fun stopMetronomePreview() {
        if (_isPreviewingMetronome.value) {
            _isPreviewingMetronome.value = false
            val settings = soundSettings.value
            metronomeEngine.setPreviewActive(false, settings.metronome, settings.isMuted)
        }
    }

    private fun stopAudioAndService() {
        timerJob?.cancel()
        timerJob = null
        activeChain = emptyList()
        _activeSessionChain.value = emptyList()
        _sessionState.update { it.copy(isRunning = false, isPaused = false) }
        soundEngine.stopSession()
        metronomeEngine.stopSession()
    }

    private fun startForegroundAudioService() {
        val intent = Intent(appContext, BreathingAudioService::class.java).apply {
            action = BreathingAudioService.ACTION_START
        }
        ContextCompat.startForegroundService(appContext, intent)
    }
}

/**
 * Pure phase-selection helper extracted for deterministic JVM unit testing.
 */
object SessionPhaseFinder {
    fun findNextNonZeroPhaseIndex(phases: List<BreathPhase>, startIndex: Int): Int? {
        for (idx in startIndex until phases.size) {
            if (phases[idx].durationTenths > 0) return idx
        }
        return null
    }
}
