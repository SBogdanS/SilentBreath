package com.silentbreath.app.audio

import androidx.annotation.StringRes
import com.silentbreath.app.R

/**
 * Single extensible registry of synthesized ambient sounds.
 * To add a new sound, append a [SoundDefinition] entry to [sounds].
 */
data class SoundDefinition(
    val id: String,
    @param:StringRes val nameResId: Int,
    val isSilence: Boolean = false,
    val generator: (() -> SoundSynth.PcmAudio)?
)

object SoundLibrary {

    const val ID_SILENCE = "silence"
    const val ID_BOWL_136 = "bowl_136"
    const val ID_BOWL_174 = "bowl_174"
    const val ID_BOWL_220 = "bowl_220"
    const val ID_BOWL_256 = "bowl_256"
    const val ID_BOWL_432 = "bowl_432"
    const val ID_SOFT_PAD = "soft_pad"
    const val ID_OCEAN = "ocean"
    const val ID_RAIN = "rain"
    const val ID_WIND_CHIMES = "wind_chimes"

    const val ID_TRANSITION_BELL = "transition_bell"

    val sounds: List<SoundDefinition> = listOf(
        SoundDefinition(
            id = ID_SILENCE,
            nameResId = R.string.sound_silence,
            isSilence = true,
            generator = null
        ),
        SoundDefinition(
            id = ID_BOWL_136,
            nameResId = R.string.sound_bowl_136,
            generator = { SoundSynth.generateTibetanBowl(baseFreq = 136.1) }
        ),
        SoundDefinition(
            id = ID_BOWL_174,
            nameResId = R.string.sound_bowl_174,
            generator = { SoundSynth.generateTibetanBowl(baseFreq = 174.0) }
        ),
        SoundDefinition(
            id = ID_BOWL_220,
            nameResId = R.string.sound_bowl_220,
            generator = { SoundSynth.generateTibetanBowl(baseFreq = 220.0) }
        ),
        SoundDefinition(
            id = ID_BOWL_256,
            nameResId = R.string.sound_bowl_256,
            generator = { SoundSynth.generateTibetanBowl(baseFreq = 256.0) }
        ),
        SoundDefinition(
            id = ID_BOWL_432,
            nameResId = R.string.sound_bowl_432,
            generator = { SoundSynth.generateTibetanBowl(baseFreq = 432.0) }
        ),
        SoundDefinition(
            id = ID_SOFT_PAD,
            nameResId = R.string.sound_soft_pad,
            generator = { SoundSynth.generateSoftPad() }
        ),
        SoundDefinition(
            id = ID_OCEAN,
            nameResId = R.string.sound_ocean,
            generator = { SoundSynth.generateOcean() }
        ),
        SoundDefinition(
            id = ID_RAIN,
            nameResId = R.string.sound_rain,
            generator = { SoundSynth.generateRain() }
        ),
        SoundDefinition(
            id = ID_WIND_CHIMES,
            nameResId = R.string.sound_wind_chimes,
            generator = { SoundSynth.generateWindChimes() }
        )
    )

    fun findById(id: String): SoundDefinition =
        sounds.firstOrNull { it.id == id } ?: sounds.first()
}
