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
import com.silentbreath.app.model.VisualColorTheme
import com.silentbreath.app.model.VisualSettings
import com.silentbreath.app.model.VisualStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.visualSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "visual_settings_prefs"
)

class VisualSettingsRepository(private val context: Context) {

    private object Keys {
        val SELECTED_STYLE = stringPreferencesKey("visual_selected_style")
        val COLOR_THEME = stringPreferencesKey("visual_color_theme")
        val SHOW_CYCLE_GRAPH = booleanPreferencesKey("visual_show_cycle_graph")
        val ANIMATION_SPEED = floatPreferencesKey("visual_animation_speed")
        val SAME_FOR_ALL = booleanPreferencesKey("visual_same_for_all")
        val PREP_TIMER_SEC = intPreferencesKey("visual_prep_timer_sec")
        val REDUCE_MOTION = booleanPreferencesKey("visual_reduce_motion")
    }

    val settings: Flow<VisualSettings> = context.visualSettingsDataStore.data.map { prefs ->
        VisualSettings(
            selectedStyle = prefs[Keys.SELECTED_STYLE]?.let { name ->
                VisualStyle.entries.firstOrNull { it.name == name }
            } ?: VisualStyle.PATH_SHAPE,
            colorTheme = prefs[Keys.COLOR_THEME]?.let { name ->
                VisualColorTheme.entries.firstOrNull { it.name == name }
            } ?: VisualColorTheme.TEAL,
            showCycleGraph = prefs[Keys.SHOW_CYCLE_GRAPH] ?: true,
            animationSpeed = (prefs[Keys.ANIMATION_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            sameForAllPhases = prefs[Keys.SAME_FOR_ALL] ?: true,
            prepTimerSeconds = (prefs[Keys.PREP_TIMER_SEC] ?: 3).coerceIn(0, 30),
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false
        )
    }

    suspend fun updateSettings(transform: (VisualSettings) -> VisualSettings) {
        context.visualSettingsDataStore.edit { prefs ->
            val current = VisualSettings(
                selectedStyle = prefs[Keys.SELECTED_STYLE]?.let { name ->
                    VisualStyle.entries.firstOrNull { it.name == name }
                } ?: VisualStyle.PATH_SHAPE,
                colorTheme = prefs[Keys.COLOR_THEME]?.let { name ->
                    VisualColorTheme.entries.firstOrNull { it.name == name }
                } ?: VisualColorTheme.TEAL,
                showCycleGraph = prefs[Keys.SHOW_CYCLE_GRAPH] ?: true,
                animationSpeed = (prefs[Keys.ANIMATION_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
                sameForAllPhases = prefs[Keys.SAME_FOR_ALL] ?: true,
                prepTimerSeconds = (prefs[Keys.PREP_TIMER_SEC] ?: 3).coerceIn(0, 30),
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false
            )
            val updated = transform(current)
            prefs[Keys.SELECTED_STYLE] = updated.selectedStyle.name
            prefs[Keys.COLOR_THEME] = updated.colorTheme.name
            prefs[Keys.SHOW_CYCLE_GRAPH] = updated.showCycleGraph
            prefs[Keys.ANIMATION_SPEED] = updated.animationSpeed.coerceIn(0.5f, 2.0f)
            prefs[Keys.SAME_FOR_ALL] = updated.sameForAllPhases
            prefs[Keys.PREP_TIMER_SEC] = updated.prepTimerSeconds.coerceIn(0, 30)
            prefs[Keys.REDUCE_MOTION] = updated.reduceMotion
        }
    }
}
