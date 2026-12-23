package com.silentbreath.app.ui.components.visuals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silentbreath.app.R
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.model.VisualSettings
import com.silentbreath.app.model.VisualStyle
import com.silentbreath.app.ui.ActiveSessionState

@Composable
fun PhaseVisualContainer(
    practice: PracticeItem,
    sessionState: ActiveSessionState,
    visualSettings: VisualSettings,
    modifier: Modifier = Modifier
) {
    val theme = visualSettings.colorTheme

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
            .background(theme.backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        if (sessionState.isPreparing) {
            // Display Setup Time (Prep Timer) Countdown before practice begins
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = stringResource(R.string.visual_prep_timer_label).uppercase(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = theme.holdColor
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.visual_prep_countdown, sessionState.prepSecondsRemaining),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = theme.inhaleColor
                )
            }
        } else {
            when (visualSettings.selectedStyle) {
                VisualStyle.PATH_SHAPE -> PathShapeVisual(
                    practice = practice,
                    sessionState = sessionState,
                    theme = theme,
                    reduceMotion = visualSettings.reduceMotion
                )
                VisualStyle.PATTERN_GRAPH -> PatternGraphVisual(
                    practice = practice,
                    sessionState = sessionState,
                    theme = theme
                )
                VisualStyle.SEGMENTED_RING -> SegmentedRingVisual(
                    practice = practice,
                    sessionState = sessionState,
                    theme = theme
                )
                VisualStyle.CLASSIC_CIRCLE -> ClassicCircleVisual(
                    practice = practice,
                    sessionState = sessionState,
                    theme = theme,
                    reduceMotion = visualSettings.reduceMotion
                )
            }
        }
    }
}
