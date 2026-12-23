package com.silentbreath.app.data

import com.silentbreath.app.R
import com.silentbreath.app.model.BreathPhase
import com.silentbreath.app.model.BreathPhaseType
import com.silentbreath.app.model.CompletedPractice
import com.silentbreath.app.model.PracticeCategory
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.model.RoutineCategory
import com.silentbreath.app.model.RoutineItem
import com.silentbreath.app.model.SessionStats

object SilentBreathRepository {

    val allPractices: List<PracticeItem> = listOf(
        PracticeItem(
            id = "box_breathing",
            number = 1,
            titleResId = R.string.practice_box_title,
            subtitleResId = R.string.practice_box_subtitle,
            descriptionResId = R.string.practice_box_desc,
            durationMinutes = 5,
            cycles = 12,
            levelResId = R.string.level_beginner,
            tagResId = R.string.tag_down_regulate,
            category = PracticeCategory.ESSENTIALS,
            phases = listOf(
                BreathPhase(BreathPhaseType.INHALE, 40, R.string.cue_nasal_diaphragm),
                BreathPhase(BreathPhaseType.HOLD_IN, 40, R.string.cue_stillness_peak),
                BreathPhase(BreathPhaseType.EXHALE, 40, R.string.cue_smooth_release),
                BreathPhase(BreathPhaseType.HOLD_OUT, 40, R.string.cue_empty_rest)
            ),
            transitionSeconds = 0,
            useSoftBell = false
        ),
        PracticeItem(
            id = "relaxing_478",
            number = 2,
            titleResId = R.string.practice_478_title,
            subtitleResId = R.string.practice_478_subtitle,
            descriptionResId = R.string.practice_478_desc,
            durationMinutes = 8,
            cycles = 8,
            levelResId = R.string.level_intermediate,
            tagResId = R.string.tag_deep_rest,
            category = PracticeCategory.PRANAYAMA,
            phases = listOf(
                BreathPhase(BreathPhaseType.INHALE, 40, R.string.cue_quiet_inhale),
                BreathPhase(BreathPhaseType.HOLD_IN, 70, R.string.cue_calm_suspension),
                BreathPhase(BreathPhaseType.EXHALE, 80, R.string.cue_whoosh_exhale),
                BreathPhase(BreathPhaseType.HOLD_OUT, 10, R.string.cue_reset)
            ),
            transitionSeconds = 5,
            useSoftBell = true
        ),
        PracticeItem(
            id = "kapalabhati",
            number = 3,
            titleResId = R.string.practice_kapalabhati_title,
            subtitleResId = R.string.practice_kapalabhati_subtitle,
            descriptionResId = R.string.practice_kapalabhati_desc,
            durationMinutes = 4,
            cycles = 3,
            levelResId = R.string.level_advanced,
            tagResId = R.string.tag_vitality,
            category = PracticeCategory.TRADITIONS,
            phases = listOf(
                BreathPhase(BreathPhaseType.INHALE, 20, R.string.cue_passive_expansion),
                BreathPhase(BreathPhaseType.EXHALE, 10, R.string.cue_sharp_contraction),
                BreathPhase(BreathPhaseType.INHALE, 20, R.string.cue_gentle_recovery),
                BreathPhase(BreathPhaseType.HOLD_OUT, 30, R.string.cue_soothe_core)
            ),
            transitionSeconds = 0,
            useSoftBell = false
        ),
        PracticeItem(
            id = "coherent",
            number = 4,
            titleResId = R.string.practice_coherent_title,
            subtitleResId = R.string.practice_coherent_subtitle,
            descriptionResId = R.string.practice_coherent_desc,
            durationMinutes = 10,
            cycles = 15,
            levelResId = R.string.level_beginner,
            tagResId = R.string.tag_coherence,
            category = PracticeCategory.MODERN,
            phases = listOf(
                BreathPhase(BreathPhaseType.INHALE, 50, R.string.cue_smooth_inhalation),
                BreathPhase(BreathPhaseType.EXHALE, 50, R.string.cue_seamless_exhalation)
            ),
            transitionSeconds = 5,
            useSoftBell = true
        ),
        PracticeItem(
            id = "diaphragmatic",
            number = 5,
            titleResId = R.string.practice_diaphragmatic_title,
            subtitleResId = R.string.practice_diaphragmatic_subtitle,
            descriptionResId = R.string.practice_diaphragmatic_desc,
            durationMinutes = 6,
            cycles = 10,
            levelResId = R.string.level_beginner,
            tagResId = R.string.tag_grounding,
            category = PracticeCategory.APPLIED,
            phases = listOf(
                BreathPhase(BreathPhaseType.INHALE, 40, R.string.cue_belly_expands),
                BreathPhase(BreathPhaseType.HOLD_IN, 20, R.string.cue_gentle_hold),
                BreathPhase(BreathPhaseType.EXHALE, 60, R.string.cue_soft_sink),
                BreathPhase(BreathPhaseType.HOLD_OUT, 20, R.string.cue_rest)
            ),
            transitionSeconds = 0,
            useSoftBell = false
        ),
        PracticeItem(
            id = "nadi_shodhana",
            number = 6,
            titleResId = R.string.practice_nadi_title,
            subtitleResId = R.string.practice_nadi_subtitle,
            descriptionResId = R.string.practice_nadi_desc,
            durationMinutes = 7,
            cycles = 10,
            levelResId = R.string.level_intermediate,
            tagResId = R.string.tag_balance,
            category = PracticeCategory.PRANAYAMA,
            phases = listOf(
                BreathPhase(BreathPhaseType.INHALE, 40, R.string.cue_alternate_inhale),
                BreathPhase(BreathPhaseType.HOLD_IN, 40, R.string.cue_calm_suspension),
                BreathPhase(BreathPhaseType.EXHALE, 60, R.string.cue_alternate_exhale),
                BreathPhase(BreathPhaseType.HOLD_OUT, 20, R.string.cue_rest)
            ),
            transitionSeconds = 0,
            useSoftBell = false
        )
    )

    private const val DAY_MS = 86_400_000L

    fun createSampleRoutines(nowMillis: Long = System.currentTimeMillis()): List<RoutineItem> = listOf(
        RoutineItem(
            id = "evening_wind_down",
            titleResId = R.string.routine_evening_title,
            subtitleResId = R.string.routine_evening_subtitle,
            totalMinutes = 19,
            practiceCount = 3,
            transitionNoteResId = R.string.routine_evening_transition,
            transitionSeconds = 5,
            stepTitleResIds = listOf(
                R.string.practice_diaphragmatic_title,
                R.string.practice_478_title,
                R.string.practice_box_title
            ),
            timesPracticed = 14,
            isStreakFavorite = true,
            category = RoutineCategory.SLEEP_PREP,
            practiceIds = listOf("diaphragmatic", "relaxing_478", "box_breathing"),
            lastPracticedMillis = nowMillis - DAY_MS
        ),
        RoutineItem(
            id = "morning_vitality",
            titleResId = R.string.routine_morning_title,
            subtitleResId = R.string.routine_morning_subtitle,
            totalMinutes = 14,
            practiceCount = 2,
            transitionNoteResId = R.string.routine_morning_transition,
            transitionSeconds = 0,
            stepTitleResIds = listOf(
                R.string.practice_kapalabhati_title,
                R.string.practice_coherent_title
            ),
            timesPracticed = 9,
            isStreakFavorite = false,
            category = RoutineCategory.MORNING_VITALITY,
            practiceIds = listOf("kapalabhati", "coherent"),
            lastPracticedMillis = nowMillis - 2 * DAY_MS
        ),
        RoutineItem(
            id = "afternoon_reset",
            titleResId = R.string.routine_afternoon_title,
            subtitleResId = R.string.routine_afternoon_subtitle,
            totalMinutes = 11,
            practiceCount = 2,
            transitionNoteResId = R.string.routine_afternoon_transition,
            transitionSeconds = 3,
            stepTitleResIds = listOf(
                R.string.practice_box_title,
                R.string.practice_diaphragmatic_title
            ),
            timesPracticed = 19,
            isStreakFavorite = true,
            category = RoutineCategory.QUICK_BREAKS,
            practiceIds = listOf("box_breathing", "diaphragmatic"),
            lastPracticedMillis = nowMillis - 3 * DAY_MS
        ),
        RoutineItem(
            id = "pre_meditation",
            titleResId = R.string.routine_meditation_title,
            subtitleResId = R.string.routine_meditation_subtitle,
            totalMinutes = 22,
            practiceCount = 3,
            transitionNoteResId = R.string.routine_meditation_transition,
            transitionSeconds = 5,
            stepTitleResIds = listOf(
                R.string.practice_kapalabhati_title,
                R.string.practice_coherent_title,
                R.string.practice_478_title
            ),
            timesPracticed = 6,
            isStreakFavorite = false,
            category = RoutineCategory.ALL_SAVED,
            practiceIds = listOf("kapalabhati", "coherent", "relaxing_478"),
            lastPracticedMillis = nowMillis - 5 * DAY_MS
        )
    )

    fun getInitialSessionStats(nowMillis: Long = System.currentTimeMillis()): SessionStats = SessionStats(
        sequenceTitleResId = R.string.complete_default_subtitle,
        totalSeconds = 17 * 60 + 10,
        cyclesCompleted = 34,
        avgExhaleSeconds = 5.1,
        streakDays = 9,
        pacingAccuracy = 100,
        completedAtMillis = nowMillis,
        breakdown = listOf(
            CompletedPractice(number = 1, titleResId = R.string.practice_box_title, subtitleResId = R.string.practice_box_subtitle, durationMinutes = 5, cycles = 12),
            CompletedPractice(number = 2, titleResId = R.string.practice_478_title, subtitleResId = R.string.practice_478_subtitle, durationMinutes = 8, cycles = 8),
            CompletedPractice(number = 3, titleResId = R.string.practice_kapalabhati_title, subtitleResId = R.string.practice_kapalabhati_subtitle, durationMinutes = 4, cycles = 3)
        )
    )
}
