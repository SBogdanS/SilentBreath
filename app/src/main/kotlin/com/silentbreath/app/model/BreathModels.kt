package com.silentbreath.app.model

import android.content.Context
import androidx.annotation.StringRes
import com.silentbreath.app.R
import kotlin.math.max
import kotlin.math.roundToInt

enum class BreathPhaseType(
    @param:StringRes val labelResId: Int,
    @param:StringRes val actionTextResId: Int,
    val targetScale: Float
) {
    INHALE(R.string.phase_label_1, R.string.phase_inhale, 1.55f),
    HOLD_IN(R.string.phase_label_2, R.string.phase_hold, 1.55f),
    EXHALE(R.string.phase_label_3, R.string.phase_exhale, 1.0f),
    HOLD_OUT(R.string.phase_label_4, R.string.phase_hold, 1.0f),
    TRANSITION(R.string.phase_label_transition, R.string.phase_pause_reset, 1.2f)
}

enum class PracticeCategory(@param:StringRes val labelResId: Int) {
    ALL(R.string.cat_all),
    MY_PRACTICES(R.string.cat_my_practices),
    ESSENTIALS(R.string.cat_essentials),
    PRANAYAMA(R.string.cat_pranayama),
    TRADITIONS(R.string.cat_traditions),
    MODERN(R.string.cat_modern),
    APPLIED(R.string.cat_applied)
}

enum class RoutineCategory(@param:StringRes val labelResId: Int) {
    ALL_SAVED(R.string.routines_filter_all),
    MORNING_VITALITY(R.string.routines_filter_morning),
    SLEEP_PREP(R.string.routines_filter_sleep),
    QUICK_BREAKS(R.string.routines_filter_breaks)
}

enum class PracticeLengthMode {
    CYCLES,
    MINUTES
}

data class BreathPhase(
    val type: BreathPhaseType,
    val durationTenths: Int,
    @param:StringRes val cueResId: Int
) {
    val durationSeconds: Double get() = durationTenths / 10.0
    val durationMs: Long get() = durationTenths * 100L
}

data class PracticeItem(
    val id: String,
    val instanceId: String = id,
    val number: Int,
    @param:StringRes val titleResId: Int = 0,
    val customTitle: String? = null,
    @param:StringRes val subtitleResId: Int = 0,
    val customSubtitle: String? = null,
    @param:StringRes val descriptionResId: Int = 0,
    val customDescription: String? = null,
    val durationMinutes: Int,
    val totalDurationSeconds: Int = durationMinutes * 60,
    val cycles: Int,
    @param:StringRes val levelResId: Int = R.string.level_custom,
    @param:StringRes val tagResId: Int = 0,
    val customTag: String? = null,
    val category: PracticeCategory,
    val phases: List<BreathPhase>,
    val transitionSeconds: Int = 0,
    val useSoftBell: Boolean = false,
    val isCustom: Boolean = false,
    val lengthMode: PracticeLengthMode = PracticeLengthMode.CYCLES,
    val targetMinutes: Int = durationMinutes,
    val isRatioMode: Boolean = false,
    val inhaleShares: Float = 4f,
    val holdInShares: Float = 4f,
    val exhaleShares: Float = 4f,
    val holdOutShares: Float = 4f,
    val secondsPerShare: Float = 1.0f,
    val tempoScale: Float = 1.0f
) {
    val cycleDurationTenths: Int
        get() = phases.sumOf { it.durationTenths.coerceAtLeast(0) }

    val computedTotalSeconds: Int
        get() = if (totalDurationSeconds > 0) {
            totalDurationSeconds
        } else {
            val tenths = cycleDurationTenths.toLong() * cycles.coerceAtLeast(1)
            max(1, (tenths / 10.0).roundToInt())
        }

    fun resolveTitle(context: Context): String =
        customTitle?.takeIf { it.isNotBlank() }
            ?: if (titleResId != 0) context.getString(titleResId) else ""

    fun resolveSubtitle(context: Context): String =
        customSubtitle?.takeIf { it.isNotBlank() }
            ?: if (subtitleResId != 0) context.getString(subtitleResId) else buildPatternSubtitle()

    fun resolveDescription(context: Context): String =
        customDescription?.takeIf { it.isNotBlank() }
            ?: if (descriptionResId != 0) context.getString(descriptionResId) else ""

    fun resolveTag(context: Context): String =
        customTag?.takeIf { it.isNotBlank() }
            ?: if (tagResId != 0) context.getString(tagResId) else context.getString(R.string.cat_my_practices)

    fun buildPatternSubtitle(): String = phases.joinToString("-") { p ->
        if (p.durationTenths % 10 == 0) (p.durationTenths / 10).toString()
        else String.format(java.util.Locale.US, "%.1f", p.durationTenths / 10.0)
    }
}

data class RoutineChainEntry(
    val instanceId: String = "",
    val practiceId: String,
    val transitionSeconds: Int = 0,
    val useSoftBell: Boolean = false
)

data class RoutineItem(
    val id: String,
    @param:StringRes val titleResId: Int? = null,
    val customTitle: String? = null,
    @param:StringRes val subtitleResId: Int? = null,
    val customSubtitle: String? = null,
    val totalMinutes: Int,
    val practiceCount: Int,
    @param:StringRes val transitionNoteResId: Int? = null,
    val transitionSeconds: Int = 0,
    val stepTitleResIds: List<Int> = emptyList(),
    val stepCustomTitles: List<String?> = emptyList(),
    val timesPracticed: Int,
    val isStreakFavorite: Boolean,
    val category: RoutineCategory,
    val practiceIds: List<String>,
    val chainEntries: List<RoutineChainEntry> = emptyList(),
    val lastPracticedMillis: Long
) {
    fun resolveEntries(): List<RoutineChainEntry> {
        if (chainEntries.isNotEmpty()) return chainEntries
        return practiceIds.mapIndexed { idx, pId ->
            RoutineChainEntry(
                instanceId = "${pId}_legacy_$idx",
                practiceId = pId,
                transitionSeconds = transitionSeconds,
                useSoftBell = transitionSeconds > 0
            )
        }
    }
}

data class CompletedPractice(
    val number: Int,
    @param:StringRes val titleResId: Int = 0,
    val customTitle: String? = null,
    @param:StringRes val subtitleResId: Int = 0,
    val customSubtitle: String? = null,
    val durationMinutes: Int,
    val cycles: Int
) {
    fun resolveTitle(context: Context): String =
        customTitle?.takeIf { it.isNotBlank() }
            ?: if (titleResId != 0) context.getString(titleResId) else ""

    fun resolveSubtitle(context: Context): String =
        customSubtitle?.takeIf { it.isNotBlank() }
            ?: if (subtitleResId != 0) context.getString(subtitleResId) else ""
}

data class SessionStats(
    @param:StringRes val sequenceTitleResId: Int,
    val totalSeconds: Int,
    val cyclesCompleted: Int,
    val avgExhaleSeconds: Double,
    val streakDays: Int,
    val pacingAccuracy: Int,
    val completedAtMillis: Long,
    val breakdown: List<CompletedPractice>
)
