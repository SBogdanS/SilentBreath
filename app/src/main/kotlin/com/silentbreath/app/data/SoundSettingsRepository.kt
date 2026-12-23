package com.silentbreath.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.silentbreath.app.audio.SoundLibrary
import com.silentbreath.app.model.BreathPhaseType
import com.silentbreath.app.model.MetronomeMode
import com.silentbreath.app.model.MetronomeSettings
import com.silentbreath.app.model.MetronomeSoundType
import com.silentbreath.app.model.TimeSignature
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.soundSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sound_mixer_settings"
)

data class PhaseSoundConfig(
    val inhaleSoundId: String = SoundLibrary.ID_BOWL_136,
    val inhaleVolume: Float = 0.75f,
    val holdSoundId: String = SoundLibrary.ID_BOWL_136,
    val holdVolume: Float = 0.45f,
    val exhaleSoundId: String = SoundLibrary.ID_OCEAN,
    val exhaleVolume: Float = 0.70f
) {
    fun soundForPhase(type: BreathPhaseType): Pair<String, Float> = when (type) {
        BreathPhaseType.INHALE -> inhaleSoundId to inhaleVolume
        BreathPhaseType.HOLD_IN, BreathPhaseType.HOLD_OUT -> holdSoundId to holdVolume
        BreathPhaseType.EXHALE -> exhaleSoundId to exhaleVolume
        BreathPhaseType.TRANSITION -> SoundLibrary.ID_SILENCE to 0f
    }
}

data class SoundMixerSettings(
    val globalConfig: PhaseSoundConfig = PhaseSoundConfig(),
    val masterVolume: Float = 0.85f,
    val bellVolume: Float = 0.75f,
    val crossfadeMs: Int = 500,
    val isMuted: Boolean = false,
    val applyToAllPractices: Boolean = true,
    val mixWithOtherApps: Boolean = false,
    val practiceOverrides: Map<String, PhaseSoundConfig> = emptyMap(),
    val metronome: MetronomeSettings = MetronomeSettings(),
    val endOfPhaseFadeEnabled: Boolean = true,
    val endOfPhaseFadeSec: Float = 2.0f,
    val endOfPhaseFadeInhale: Boolean = false,
    val endOfPhaseFadeHoldIn: Boolean = true,
    val endOfPhaseFadeExhale: Boolean = true,
    val endOfPhaseFadeHoldOut: Boolean = true
) {
    fun effectiveConfigFor(practiceId: String?): PhaseSoundConfig {
        if (applyToAllPractices || practiceId == null) return globalConfig
        return practiceOverrides[practiceId] ?: globalConfig
    }

    fun isPhaseFadeEnabled(type: BreathPhaseType): Boolean {
        if (!endOfPhaseFadeEnabled) return false
        return when (type) {
            BreathPhaseType.INHALE -> endOfPhaseFadeInhale
            BreathPhaseType.HOLD_IN -> endOfPhaseFadeHoldIn
            BreathPhaseType.EXHALE -> endOfPhaseFadeExhale
            BreathPhaseType.HOLD_OUT -> endOfPhaseFadeHoldOut
            BreathPhaseType.TRANSITION -> false
        }
    }
}

class SoundSettingsRepository(private val context: Context) {

    private object Keys {
        val INHALE_SOUND = stringPreferencesKey("inhale_sound_id")
        val INHALE_VOL = floatPreferencesKey("inhale_volume")
        val HOLD_SOUND = stringPreferencesKey("hold_sound_id")
        val HOLD_VOL = floatPreferencesKey("hold_volume")
        val EXHALE_SOUND = stringPreferencesKey("exhale_sound_id")
        val EXHALE_VOL = floatPreferencesKey("exhale_volume")
        val MASTER_VOL = floatPreferencesKey("master_volume")
        val BELL_VOL = floatPreferencesKey("bell_volume")
        val CROSSFADE_MS = intPreferencesKey("crossfade_ms")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val APPLY_TO_ALL = booleanPreferencesKey("apply_to_all_practices")
        val MIX_OTHER_APPS = booleanPreferencesKey("mix_with_other_apps")
        val OVERRIDES_JSON = stringPreferencesKey("practice_overrides_json")
        val METRONOME_ENABLED = booleanPreferencesKey("metronome_enabled")
        val METRONOME_MODE = stringPreferencesKey("metronome_mode")
        val METRONOME_BPM = intPreferencesKey("metronome_bpm")
        val METRONOME_TIME_SIG = stringPreferencesKey("metronome_time_signature")
        val METRONOME_ACCENT = booleanPreferencesKey("metronome_accent_first_beat")
        val METRONOME_SOUND = stringPreferencesKey("metronome_sound_type")
        val METRONOME_VOL = floatPreferencesKey("metronome_volume")
        val METRONOME_VISUAL = booleanPreferencesKey("metronome_visual_pulse")
        val END_FADE_ENABLED = booleanPreferencesKey("end_fade_enabled")
        val END_FADE_SEC = floatPreferencesKey("end_fade_sec")
        val END_FADE_INHALE = booleanPreferencesKey("end_fade_inhale")
        val END_FADE_HOLD_IN = booleanPreferencesKey("end_fade_hold_in")
        val END_FADE_EXHALE = booleanPreferencesKey("end_fade_exhale")
        val END_FADE_HOLD_OUT = booleanPreferencesKey("end_fade_hold_out")
    }

    val settings: Flow<SoundMixerSettings> = context.soundSettingsDataStore.data.map { prefs ->
        val overrides = decodeOverrides(prefs[Keys.OVERRIDES_JSON])

        SoundMixerSettings(
            globalConfig = PhaseSoundConfig(
                inhaleSoundId = prefs[Keys.INHALE_SOUND] ?: SoundLibrary.ID_BOWL_136,
                inhaleVolume = (prefs[Keys.INHALE_VOL] ?: 0.75f).coerceIn(0f, 1f),
                holdSoundId = prefs[Keys.HOLD_SOUND] ?: SoundLibrary.ID_BOWL_136,
                holdVolume = (prefs[Keys.HOLD_VOL] ?: 0.45f).coerceIn(0f, 1f),
                exhaleSoundId = prefs[Keys.EXHALE_SOUND] ?: SoundLibrary.ID_OCEAN,
                exhaleVolume = (prefs[Keys.EXHALE_VOL] ?: 0.70f).coerceIn(0f, 1f)
            ),
            masterVolume = (prefs[Keys.MASTER_VOL] ?: 0.85f).coerceIn(0f, 1f),
            bellVolume = (prefs[Keys.BELL_VOL] ?: 0.75f).coerceIn(0f, 1f),
            crossfadeMs = (prefs[Keys.CROSSFADE_MS] ?: 500).coerceIn(300, 800),
            isMuted = prefs[Keys.IS_MUTED] ?: false,
            applyToAllPractices = prefs[Keys.APPLY_TO_ALL] ?: true,
            mixWithOtherApps = prefs[Keys.MIX_OTHER_APPS] ?: false,
            practiceOverrides = overrides,
            metronome = MetronomeSettings(
                enabled = prefs[Keys.METRONOME_ENABLED] ?: false,
                mode = prefs[Keys.METRONOME_MODE]?.let { name ->
                    MetronomeMode.entries.firstOrNull { it.name == name }
                } ?: MetronomeMode.FREE_BPM,
                bpm = (prefs[Keys.METRONOME_BPM] ?: 60).coerceIn(30, 200),
                timeSignature = prefs[Keys.METRONOME_TIME_SIG]?.let { name ->
                    TimeSignature.entries.firstOrNull { it.name == name }
                } ?: TimeSignature.FOUR_FOUR,
                accentFirstBeat = prefs[Keys.METRONOME_ACCENT] ?: true,
                soundType = prefs[Keys.METRONOME_SOUND]?.let { name ->
                    MetronomeSoundType.entries.firstOrNull { it.name == name }
                } ?: MetronomeSoundType.SOFT_CLICK,
                volume = (prefs[Keys.METRONOME_VOL] ?: 0.75f).coerceIn(0f, 1f),
                visualPulseEnabled = prefs[Keys.METRONOME_VISUAL] ?: true
            ),
            endOfPhaseFadeEnabled = prefs[Keys.END_FADE_ENABLED] ?: true,
            endOfPhaseFadeSec = (prefs[Keys.END_FADE_SEC] ?: 2.0f).coerceIn(1.0f, 4.0f),
            endOfPhaseFadeInhale = prefs[Keys.END_FADE_INHALE] ?: false,
            endOfPhaseFadeHoldIn = prefs[Keys.END_FADE_HOLD_IN] ?: true,
            endOfPhaseFadeExhale = prefs[Keys.END_FADE_EXHALE] ?: true,
            endOfPhaseFadeHoldOut = prefs[Keys.END_FADE_HOLD_OUT] ?: true
        )
    }

    suspend fun updateGlobalConfig(transform: (PhaseSoundConfig) -> PhaseSoundConfig) {
        context.soundSettingsDataStore.edit { prefs ->
            val current = PhaseSoundConfig(
                inhaleSoundId = prefs[Keys.INHALE_SOUND] ?: SoundLibrary.ID_BOWL_136,
                inhaleVolume = prefs[Keys.INHALE_VOL] ?: 0.75f,
                holdSoundId = prefs[Keys.HOLD_SOUND] ?: SoundLibrary.ID_BOWL_136,
                holdVolume = prefs[Keys.HOLD_VOL] ?: 0.45f,
                exhaleSoundId = prefs[Keys.EXHALE_SOUND] ?: SoundLibrary.ID_OCEAN,
                exhaleVolume = prefs[Keys.EXHALE_VOL] ?: 0.70f
            )
            val updated = transform(current)
            prefs[Keys.INHALE_SOUND] = updated.inhaleSoundId
            prefs[Keys.INHALE_VOL] = updated.inhaleVolume.coerceIn(0f, 1f)
            prefs[Keys.HOLD_SOUND] = updated.holdSoundId
            prefs[Keys.HOLD_VOL] = updated.holdVolume.coerceIn(0f, 1f)
            prefs[Keys.EXHALE_SOUND] = updated.exhaleSoundId
            prefs[Keys.EXHALE_VOL] = updated.exhaleVolume.coerceIn(0f, 1f)
        }
    }

    suspend fun setPracticeOverride(practiceId: String, config: PhaseSoundConfig?) {
        context.soundSettingsDataStore.edit { prefs ->
            val current = decodeOverrides(prefs[Keys.OVERRIDES_JSON]).toMutableMap()

            if (config == null) {
                current.remove(practiceId)
            } else {
                current[practiceId] = config.copy(
                    inhaleVolume = config.inhaleVolume.coerceIn(0f, 1f),
                    holdVolume = config.holdVolume.coerceIn(0f, 1f),
                    exhaleVolume = config.exhaleVolume.coerceIn(0f, 1f)
                )
            }
            prefs[Keys.OVERRIDES_JSON] = encodeOverrides(current)
        }
    }

    private fun decodeOverrides(raw: String?): Map<String, PhaseSoundConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, PhaseSoundConfig>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val obj = root.optJSONObject(id) ?: continue
                result[id] = PhaseSoundConfig(
                    inhaleSoundId = obj.optString("inhaleSoundId", SoundLibrary.ID_BOWL_136),
                    inhaleVolume = obj.optDouble("inhaleVolume", 0.75).toFloat().coerceIn(0f, 1f),
                    holdSoundId = obj.optString("holdSoundId", SoundLibrary.ID_BOWL_136),
                    holdVolume = obj.optDouble("holdVolume", 0.45).toFloat().coerceIn(0f, 1f),
                    exhaleSoundId = obj.optString("exhaleSoundId", SoundLibrary.ID_OCEAN),
                    exhaleVolume = obj.optDouble("exhaleVolume", 0.70).toFloat().coerceIn(0f, 1f)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun encodeOverrides(overrides: Map<String, PhaseSoundConfig>): String {
        val root = JSONObject()
        for ((id, cfg) in overrides) {
            val obj = JSONObject().apply {
                put("inhaleSoundId", cfg.inhaleSoundId)
                put("inhaleVolume", cfg.inhaleVolume.toDouble())
                put("holdSoundId", cfg.holdSoundId)
                put("holdVolume", cfg.holdVolume.toDouble())
                put("exhaleSoundId", cfg.exhaleSoundId)
                put("exhaleVolume", cfg.exhaleVolume.toDouble())
            }
            root.put(id, obj)
        }
        return root.toString()
    }

    suspend fun setMasterVolume(volume: Float) {
        context.soundSettingsDataStore.edit { it[Keys.MASTER_VOL] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setBellVolume(volume: Float) {
        context.soundSettingsDataStore.edit { it[Keys.BELL_VOL] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setCrossfadeMs(ms: Int) {
        context.soundSettingsDataStore.edit { it[Keys.CROSSFADE_MS] = ms.coerceIn(300, 800) }
    }

    suspend fun setMuted(muted: Boolean) {
        context.soundSettingsDataStore.edit { it[Keys.IS_MUTED] = muted }
    }

    suspend fun setApplyToAllPractices(applyAll: Boolean) {
        context.soundSettingsDataStore.edit { it[Keys.APPLY_TO_ALL] = applyAll }
    }

    suspend fun setMixWithOtherApps(mix: Boolean) {
        context.soundSettingsDataStore.edit { it[Keys.MIX_OTHER_APPS] = mix }
    }

    suspend fun updateMetronome(transform: (MetronomeSettings) -> MetronomeSettings) {
        context.soundSettingsDataStore.edit { prefs ->
            val current = MetronomeSettings(
                enabled = prefs[Keys.METRONOME_ENABLED] ?: false,
                mode = prefs[Keys.METRONOME_MODE]?.let { name ->
                    MetronomeMode.entries.firstOrNull { it.name == name }
                } ?: MetronomeMode.FREE_BPM,
                bpm = (prefs[Keys.METRONOME_BPM] ?: 60).coerceIn(30, 200),
                timeSignature = prefs[Keys.METRONOME_TIME_SIG]?.let { name ->
                    TimeSignature.entries.firstOrNull { it.name == name }
                } ?: TimeSignature.FOUR_FOUR,
                accentFirstBeat = prefs[Keys.METRONOME_ACCENT] ?: true,
                soundType = prefs[Keys.METRONOME_SOUND]?.let { name ->
                    MetronomeSoundType.entries.firstOrNull { it.name == name }
                } ?: MetronomeSoundType.SOFT_CLICK,
                volume = (prefs[Keys.METRONOME_VOL] ?: 0.75f).coerceIn(0f, 1f),
                visualPulseEnabled = prefs[Keys.METRONOME_VISUAL] ?: true
            )
            val updated = transform(current)
            prefs[Keys.METRONOME_ENABLED] = updated.enabled
            prefs[Keys.METRONOME_MODE] = updated.mode.name
            prefs[Keys.METRONOME_BPM] = updated.bpm.coerceIn(30, 200)
            prefs[Keys.METRONOME_TIME_SIG] = updated.timeSignature.name
            prefs[Keys.METRONOME_ACCENT] = updated.accentFirstBeat
            prefs[Keys.METRONOME_SOUND] = updated.soundType.name
            prefs[Keys.METRONOME_VOL] = updated.volume.coerceIn(0f, 1f)
            prefs[Keys.METRONOME_VISUAL] = updated.visualPulseEnabled
        }
    }

    suspend fun setEndOfPhaseFadeEnabled(enabled: Boolean) {
        context.soundSettingsDataStore.edit { it[Keys.END_FADE_ENABLED] = enabled }
    }

    suspend fun setEndOfPhaseFadeSec(sec: Float) {
        context.soundSettingsDataStore.edit { it[Keys.END_FADE_SEC] = sec.coerceIn(1.0f, 4.0f) }
    }

    suspend fun setEndOfPhaseFadePhases(
        inhale: Boolean,
        holdIn: Boolean,
        exhale: Boolean,
        holdOut: Boolean
    ) {
        context.soundSettingsDataStore.edit { prefs ->
            prefs[Keys.END_FADE_INHALE] = inhale
            prefs[Keys.END_FADE_HOLD_IN] = holdIn
            prefs[Keys.END_FADE_EXHALE] = exhale
            prefs[Keys.END_FADE_HOLD_OUT] = holdOut
        }
    }
}
