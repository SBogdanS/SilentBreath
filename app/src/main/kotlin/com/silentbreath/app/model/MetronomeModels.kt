package com.silentbreath.app.model

import androidx.annotation.StringRes
import com.silentbreath.app.R

enum class MetronomeMode(@param:StringRes val labelResId: Int) {
    FREE_BPM(R.string.metronome_mode_free),
    SYNC_ONE_PER_SECOND(R.string.metronome_mode_sync_1s),
    SYNC_PHASE_CHANGE(R.string.metronome_mode_sync_phase)
}

enum class TimeSignature(
    val beatsPerBar: Int,
    val noteValue: Int,
    val label: String
) {
    TWO_FOUR(2, 4, "2/4"),
    THREE_FOUR(3, 4, "3/4"),
    FOUR_FOUR(4, 4, "4/4"),
    SIX_EIGHT(6, 8, "6/8")
}

enum class MetronomeSoundType(@param:StringRes val labelResId: Int) {
    SOFT_CLICK(R.string.metronome_sound_soft_click),
    WOOD(R.string.metronome_sound_wood),
    TICK(R.string.metronome_sound_tick),
    SOFT_BELL(R.string.metronome_sound_soft_bell)
}

data class MetronomeSettings(
    val enabled: Boolean = false,
    val mode: MetronomeMode = MetronomeMode.FREE_BPM,
    val bpm: Int = 60,
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val accentFirstBeat: Boolean = true,
    val soundType: MetronomeSoundType = MetronomeSoundType.SOFT_CLICK,
    val volume: Float = 0.75f,
    val visualPulseEnabled: Boolean = true
)

data class MetronomeBeatEvent(
    val sequenceNumber: Long,
    val isAccented: Boolean,
    val beatInBar: Int
)
