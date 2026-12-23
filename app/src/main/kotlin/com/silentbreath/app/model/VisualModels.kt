package com.silentbreath.app.model

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.silentbreath.app.R

enum class VisualStyle(@StringRes val titleResId: Int, @StringRes val descResId: Int) {
    PATH_SHAPE(R.string.visual_style_shape_title, R.string.visual_style_shape_desc),
    PATTERN_GRAPH(R.string.visual_style_graph_title, R.string.visual_style_graph_desc),
    SEGMENTED_RING(R.string.visual_style_ring_title, R.string.visual_style_ring_desc),
    CLASSIC_CIRCLE(R.string.visual_style_circle_title, R.string.visual_style_circle_desc)
}

enum class VisualColorTheme(
    @StringRes val titleResId: Int,
    val inhaleColor: Color,
    val holdColor: Color,
    val exhaleColor: Color,
    val accentGlowColor: Color,
    val backgroundColor: Color
) {
    TEAL(
        titleResId = R.string.theme_teal,
        inhaleColor = Color(0xFF00B4D8),
        holdColor = Color(0xFFE9C46A),
        exhaleColor = Color(0xFF264653),
        accentGlowColor = Color(0xFF48CAE4),
        backgroundColor = Color(0xFFF4F9F9)
    ),
    SAND(
        titleResId = R.string.theme_sand,
        inhaleColor = Color(0xFFE76F51),
        holdColor = Color(0xFFF4A261),
        exhaleColor = Color(0xFFD4A373),
        accentGlowColor = Color(0xFFFAEDCD),
        backgroundColor = Color(0xFFFAF7F2)
    ),
    DUSK(
        titleResId = R.string.theme_dusk,
        inhaleColor = Color(0xFF7209B7),
        holdColor = Color(0xFFB5179E),
        exhaleColor = Color(0xFF3F37C9),
        accentGlowColor = Color(0xFF4CC9F0),
        backgroundColor = Color(0xFFF5F3F7)
    ),
    FOREST(
        titleResId = R.string.theme_forest,
        inhaleColor = Color(0xFF2D6A4F),
        holdColor = Color(0xFF52B788),
        exhaleColor = Color(0xFF1B4332),
        accentGlowColor = Color(0xFF74C69D),
        backgroundColor = Color(0xFFF2F7F4)
    ),
    MONO_DARK(
        titleResId = R.string.theme_mono_dark,
        inhaleColor = Color(0xFFE0E0E0),
        holdColor = Color(0xFF9E9E9E),
        exhaleColor = Color(0xFF616161),
        accentGlowColor = Color(0xFFFFFFFF),
        backgroundColor = Color(0xFF121212)
    ),
    DARK_GREEN(
        titleResId = R.string.theme_dark_green,
        inhaleColor = Color(0xFF55A630),
        holdColor = Color(0xFF2B9348),
        exhaleColor = Color(0xFF007F5F),
        accentGlowColor = Color(0xFF80B918),
        backgroundColor = Color(0xFF0D1F17)
    )
}

data class VisualSettings(
    val selectedStyle: VisualStyle = VisualStyle.PATH_SHAPE,
    val colorTheme: VisualColorTheme = VisualColorTheme.TEAL,
    val showCycleGraph: Boolean = true,
    val animationSpeed: Float = 1.0f,
    val sameForAllPhases: Boolean = true,
    val prepTimerSeconds: Int = 3,
    val reduceMotion: Boolean = false
)
