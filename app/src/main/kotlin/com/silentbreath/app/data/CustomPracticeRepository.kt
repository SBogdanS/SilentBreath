package com.silentbreath.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.silentbreath.app.R
import com.silentbreath.app.model.BreathPhase
import com.silentbreath.app.model.BreathPhaseType
import com.silentbreath.app.model.PracticeCategory
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.model.PracticeLengthMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private val Context.customPracticesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "custom_practices"
)

class CustomPracticeRepository(private val context: Context) {

    private object Keys {
        val PRACTICES_JSON = stringPreferencesKey("custom_practices_json")
    }

    companion object {
        const val MAX_PHASE_TENTHS = 600 // 60.0 s
        const val MAX_CYCLES = 200
        const val MAX_MINUTES = 60
        private const val EXPORT_FORMAT = "silentbreath_practice_v1"

        fun computeCyclesAndDuration(
            phases: List<BreathPhase>,
            lengthMode: PracticeLengthMode,
            requestedCycles: Int,
            requestedMinutes: Int
        ): Triple<Int, Int, Int> {
            val cycleTenths = phases.sumOf { it.durationTenths.coerceAtLeast(0) }.coerceAtLeast(1)
            return when (lengthMode) {
                PracticeLengthMode.CYCLES -> {
                    val cycles = requestedCycles.coerceIn(1, MAX_CYCLES)
                    val totalSecs = max(1, ((cycleTenths.toLong() * cycles) / 10.0).roundToInt())
                    val displayMins = max(1, (totalSecs / 60.0).roundToInt())
                    Triple(cycles, displayMins, totalSecs)
                }

                PracticeLengthMode.MINUTES -> {
                    val mins = requestedMinutes.coerceIn(1, MAX_MINUTES)
                    val targetTenths = mins * 600.0
                    val cycles = max(1, (targetTenths / cycleTenths).roundToInt()).coerceAtMost(MAX_CYCLES * 3)
                    val totalSecs = max(1, ((cycleTenths.toLong() * cycles) / 10.0).roundToInt())
                    Triple(cycles, mins, totalSecs)
                }
            }
        }

        fun exportPracticeToJson(practice: PracticeItem, context: Context): String {
            val pMap = practice.phases.associateBy { it.type }
            val obj = JSONObject().apply {
                put("format", EXPORT_FORMAT)
                put("name", practice.resolveTitle(context))
                put("description", practice.resolveDescription(context))
                put("tag", practice.resolveTag(context))
                put("inhaleTenths", pMap[BreathPhaseType.INHALE]?.durationTenths ?: 0)
                put("holdInTenths", pMap[BreathPhaseType.HOLD_IN]?.durationTenths ?: 0)
                put("exhaleTenths", pMap[BreathPhaseType.EXHALE]?.durationTenths ?: 0)
                put("holdOutTenths", pMap[BreathPhaseType.HOLD_OUT]?.durationTenths ?: 0)
                put("lengthMode", practice.lengthMode.name)
                put("cycles", practice.cycles)
                put("targetMinutes", practice.targetMinutes)
                put("isRatioMode", practice.isRatioMode)
                put("inhaleShares", practice.inhaleShares.toDouble())
                put("holdInShares", practice.holdInShares.toDouble())
                put("exhaleShares", practice.exhaleShares.toDouble())
                put("holdOutShares", practice.holdOutShares.toDouble())
                put("secondsPerShare", practice.secondsPerShare.toDouble())
                put("tempoScale", practice.tempoScale.toDouble())
            }
            return obj.toString(2)
        }

        fun parsePracticeFromJson(rawJson: String): Result<PracticeItem> = runCatching {
            val obj = JSONObject(rawJson.trim())
            val name = obj.optString("name", "").trim()
            require(name.isNotBlank()) { "Practice name is required" }

            val isRatio = obj.optBoolean("isRatioMode", false)
            val inShares = obj.optDouble("inhaleShares", 4.0).toFloat()
            val holdInShares = obj.optDouble("holdInShares", 0.0).toFloat()
            val exShares = obj.optDouble("exhaleShares", 4.0).toFloat()
            val holdOutShares = obj.optDouble("holdOutShares", 0.0).toFloat()
            val secPerShare = obj.optDouble("secondsPerShare", 1.0).toFloat().coerceIn(0.1f, 10.0f)
            val tempo = obj.optDouble("tempoScale", 1.0).toFloat().coerceIn(0.5f, 2.0f)

            val phases = if (isRatio) {
                buildRatioPhases(inShares, holdInShares, exShares, holdOutShares, secPerShare, tempo)
            } else {
                val inhale = obj.optInt("inhaleTenths", 40).coerceIn(0, MAX_PHASE_TENTHS)
                val holdIn = obj.optInt("holdInTenths", 0).coerceIn(0, MAX_PHASE_TENTHS)
                val exhale = obj.optInt("exhaleTenths", 40).coerceIn(0, MAX_PHASE_TENTHS)
                val holdOut = obj.optInt("holdOutTenths", 0).coerceIn(0, MAX_PHASE_TENTHS)
                buildPhases(inhale, holdIn, exhale, holdOut)
            }
            require(phases.any { it.durationTenths > 0 }) { "At least one phase must be non-zero" }

            val lengthMode = PracticeLengthMode.entries.firstOrNull {
                it.name == obj.optString("lengthMode", PracticeLengthMode.CYCLES.name)
            } ?: PracticeLengthMode.CYCLES
            val reqCycles = obj.optInt("cycles", 10).coerceIn(1, MAX_CYCLES)
            val reqMinutes = obj.optInt("targetMinutes", 5).coerceIn(1, MAX_MINUTES)
            val (cycles, mins, totalSecs) = computeCyclesAndDuration(phases, lengthMode, reqCycles, reqMinutes)

            PracticeItem(
                id = "custom_${System.currentTimeMillis()}_${(100..999).random()}",
                number = 0,
                customTitle = name.take(60),
                customSubtitle = null,
                customDescription = obj.optString("description", "").trim().take(200),
                durationMinutes = mins,
                totalDurationSeconds = totalSecs,
                cycles = cycles,
                levelResId = R.string.level_custom,
                customTag = obj.optString("tag", "").trim().take(32).ifBlank { null },
                category = PracticeCategory.MY_PRACTICES,
                phases = phases,
                isCustom = true,
                lengthMode = lengthMode,
                targetMinutes = reqMinutes,
                isRatioMode = isRatio,
                inhaleShares = inShares,
                holdInShares = holdInShares,
                exhaleShares = exShares,
                holdOutShares = holdOutShares,
                secondsPerShare = secPerShare,
                tempoScale = tempo
            )
        }

        fun buildPhases(
            inhaleTenths: Int,
            holdInTenths: Int,
            exhaleTenths: Int,
            holdOutTenths: Int
        ): List<BreathPhase> = listOf(
            BreathPhase(BreathPhaseType.INHALE, inhaleTenths.coerceIn(0, MAX_PHASE_TENTHS), R.string.cue_nasal_diaphragm),
            BreathPhase(BreathPhaseType.HOLD_IN, holdInTenths.coerceIn(0, MAX_PHASE_TENTHS), R.string.cue_stillness_peak),
            BreathPhase(BreathPhaseType.EXHALE, exhaleTenths.coerceIn(0, MAX_PHASE_TENTHS), R.string.cue_smooth_release),
            BreathPhase(BreathPhaseType.HOLD_OUT, holdOutTenths.coerceIn(0, MAX_PHASE_TENTHS), R.string.cue_empty_rest)
        )

        fun buildRatioPhases(
            inhaleShares: Float,
            holdInShares: Float,
            exhaleShares: Float,
            holdOutShares: Float,
            secondsPerShare: Float,
            tempoScale: Float
        ): List<BreathPhase> {
            val scale = (secondsPerShare * tempoScale).coerceIn(0.1f, 20.0f)
            val inhale = (inhaleShares.coerceAtLeast(0f) * scale * 10f).roundToInt()
            val holdIn = (holdInShares.coerceAtLeast(0f) * scale * 10f).roundToInt()
            val exhale = (exhaleShares.coerceAtLeast(0f) * scale * 10f).roundToInt()
            val holdOut = (holdOutShares.coerceAtLeast(0f) * scale * 10f).roundToInt()
            return buildPhases(inhale, holdIn, exhale, holdOut)
        }
    }

    val customPractices: Flow<List<PracticeItem>> = context.customPracticesDataStore.data.map { prefs ->
        decodePractices(prefs[Keys.PRACTICES_JSON])
    }

    suspend fun upsertPractice(practice: PracticeItem) {
        context.customPracticesDataStore.edit { prefs ->
            val list = decodePractices(prefs[Keys.PRACTICES_JSON]).toMutableList()
            val idx = list.indexOfFirst { it.id == practice.id }
            val normalized = practice.copy(
                isCustom = true,
                category = PracticeCategory.MY_PRACTICES,
                levelResId = R.string.level_custom
            )
            if (idx >= 0) {
                list[idx] = normalized
            } else {
                list.add(0, normalized)
            }
            prefs[Keys.PRACTICES_JSON] = encodePractices(renumber(list))
        }
    }

    suspend fun deletePractice(practiceId: String) {
        context.customPracticesDataStore.edit { prefs ->
            val list = decodePractices(prefs[Keys.PRACTICES_JSON]).filterNot { it.id == practiceId }
            prefs[Keys.PRACTICES_JSON] = encodePractices(renumber(list))
        }
    }

    private fun renumber(list: List<PracticeItem>): List<PracticeItem> {
        val base = SilentBreathRepository.allPractices.size
        return list.mapIndexed { idx, item -> item.copy(number = base + idx + 1) }
    }

    private fun decodePractices(raw: String?): List<PracticeItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val result = ArrayList<PracticeItem>(arr.length())
            val baseNumber = SilentBreathRepository.allPractices.size
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue
                val isRatio = obj.optBoolean("isRatioMode", false)
                val inShares = obj.optDouble("inhaleShares", 4.0).toFloat()
                val holdInShares = obj.optDouble("holdInShares", 0.0).toFloat()
                val exShares = obj.optDouble("exhaleShares", 4.0).toFloat()
                val holdOutShares = obj.optDouble("holdOutShares", 0.0).toFloat()
                val secPerShare = obj.optDouble("secondsPerShare", 1.0).toFloat().coerceIn(0.1f, 10.0f)
                val tempo = obj.optDouble("tempoScale", 1.0).toFloat().coerceIn(0.5f, 2.0f)

                val phases = if (isRatio) {
                    buildRatioPhases(inShares, holdInShares, exShares, holdOutShares, secPerShare, tempo)
                } else {
                    val inhale = obj.optInt("inhaleTenths", 40).coerceIn(0, MAX_PHASE_TENTHS)
                    val holdIn = obj.optInt("holdInTenths", 0).coerceIn(0, MAX_PHASE_TENTHS)
                    val exhale = obj.optInt("exhaleTenths", 40).coerceIn(0, MAX_PHASE_TENTHS)
                    val holdOut = obj.optInt("holdOutTenths", 0).coerceIn(0, MAX_PHASE_TENTHS)
                    buildPhases(inhale, holdIn, exhale, holdOut)
                }
                if (phases.none { it.durationTenths > 0 }) continue

                val lengthMode = PracticeLengthMode.entries.firstOrNull {
                    it.name == obj.optString("lengthMode", PracticeLengthMode.CYCLES.name)
                } ?: PracticeLengthMode.CYCLES
                val reqCycles = obj.optInt("cycles", 10).coerceIn(1, MAX_CYCLES)
                val reqMinutes = obj.optInt("targetMinutes", 5).coerceIn(1, MAX_MINUTES)
                val (cycles, mins, totalSecs) = computeCyclesAndDuration(phases, lengthMode, reqCycles, reqMinutes)

                result.add(
                    PracticeItem(
                        id = id,
                        number = baseNumber + result.size + 1,
                        customTitle = name,
                        customSubtitle = null,
                        customDescription = obj.optString("description", "").takeIf { it.isNotBlank() },
                        durationMinutes = mins,
                        totalDurationSeconds = totalSecs,
                        cycles = cycles,
                        levelResId = R.string.level_custom,
                        customTag = obj.optString("tag", "").takeIf { it.isNotBlank() },
                        category = PracticeCategory.MY_PRACTICES,
                        phases = phases,
                        isCustom = true,
                        lengthMode = lengthMode,
                        targetMinutes = reqMinutes,
                        isRatioMode = isRatio,
                        inhaleShares = inShares,
                        holdInShares = holdInShares,
                        exhaleShares = exShares,
                        holdOutShares = holdOutShares,
                        secondsPerShare = secPerShare,
                        tempoScale = tempo
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun encodePractices(list: List<PracticeItem>): String {
        val arr = JSONArray()
        for (p in list) {
            val pMap = p.phases.associateBy { it.type }
            val obj = JSONObject().apply {
                put("id", p.id)
                put("name", p.customTitle.orEmpty())
                put("description", p.customDescription.orEmpty())
                put("tag", p.customTag.orEmpty())
                put("inhaleTenths", pMap[BreathPhaseType.INHALE]?.durationTenths ?: 0)
                put("holdInTenths", pMap[BreathPhaseType.HOLD_IN]?.durationTenths ?: 0)
                put("exhaleTenths", pMap[BreathPhaseType.EXHALE]?.durationTenths ?: 0)
                put("holdOutTenths", pMap[BreathPhaseType.HOLD_OUT]?.durationTenths ?: 0)
                put("lengthMode", p.lengthMode.name)
                put("cycles", p.cycles)
                put("targetMinutes", p.targetMinutes)
                put("isRatioMode", p.isRatioMode)
                put("inhaleShares", p.inhaleShares.toDouble())
                put("holdInShares", p.holdInShares.toDouble())
                put("exhaleShares", p.exhaleShares.toDouble())
                put("holdOutShares", p.holdOutShares.toDouble())
                put("secondsPerShare", p.secondsPerShare.toDouble())
                put("tempoScale", p.tempoScale.toDouble())
            }
            arr.put(obj)
        }
        return arr.toString()
    }
}
