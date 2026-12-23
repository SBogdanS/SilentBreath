package com.silentbreath.app.ui.components.visuals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silentbreath.app.R
import com.silentbreath.app.model.BreathPhaseType
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.model.VisualColorTheme
import com.silentbreath.app.ui.ActiveSessionState
import com.silentbreath.app.util.Formatters

@Composable
fun SegmentedRingVisual(
    practice: PracticeItem,
    sessionState: ActiveSessionState,
    theme: VisualColorTheme,
    modifier: Modifier = Modifier
) {
    val activePhases = remember(practice) {
        practice.phases.filter { it.durationTenths > 0 }
    }
    val totalCycleTenths = activePhases.sumOf { it.durationTenths }.coerceAtLeast(1)

    val currentPhaseIndex = sessionState.currentPhaseIndex.coerceIn(0, (practice.phases.size - 1).coerceAtLeast(0))
    val currentPhase = practice.phases.getOrNull(currentPhaseIndex)

    val activePhaseIdxInNonZero = remember(currentPhaseIndex, activePhases) {
        val active = activePhases.indexOfFirst { it.type == currentPhase?.type }
        if (active >= 0) active else 0
    }

    val phaseTotalTenths = currentPhase?.durationTenths?.coerceAtLeast(1) ?: 1
    val phaseTenthsElapsed = (phaseTotalTenths - sessionState.phaseTenthsRemaining).coerceIn(0, phaseTotalTenths)
    val currentPhaseProgress = (phaseTenthsElapsed.toFloat() / phaseTotalTenths.toFloat()).coerceIn(0f, 1f)

    val currentPhaseTitle = if (sessionState.isTransitioning) {
        stringResource(R.string.phase_pause_reset)
    } else {
        stringResource(currentPhase?.type?.actionTextResId ?: R.string.phase_inhale)
    }
    val secondsLeft = if (sessionState.isTransitioning) {
        sessionState.transitionSecondsRemaining
    } else {
        sessionState.phaseSecondsRemaining
    }

    val totalTimeText = Formatters.formatTimerMmSs(sessionState.sessionTotalSeconds)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .aspectRatio(1f)
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = size.minDimension * 0.42f
            val innerRadius = outerRadius * 0.82f
            val gapAngle = 4f // gap between arcs in degrees

            val outerStrokeWidth = 14.dp.toPx()
            val innerStrokeWidth = 6.dp.toPx()

            var startAngle = -90f

            // 1. Draw segmented outer arcs proportional to phase durations
            for (phase in activePhases) {
                val sweepAngle = (phase.durationTenths.toFloat() / totalCycleTenths.toFloat()) * 360f - gapAngle
                val phaseColor = when (phase.type) {
                    BreathPhaseType.INHALE -> theme.inhaleColor
                    BreathPhaseType.HOLD_IN, BreathPhaseType.HOLD_OUT -> theme.holdColor
                    BreathPhaseType.EXHALE -> theme.exhaleColor
                    else -> theme.inhaleColor
                }

                drawArc(
                    color = phaseColor,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle.coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                    size = Size(outerRadius * 2f, outerRadius * 2f),
                    style = Stroke(width = outerStrokeWidth, cap = StrokeCap.Round)
                )

                startAngle += sweepAngle + gapAngle
            }

            // 2. Draw thin inner track
            drawCircle(
                color = theme.exhaleColor.copy(alpha = 0.2f),
                radius = innerRadius,
                center = center,
                style = Stroke(width = innerStrokeWidth)
            )

            // 3. Draw thin inner filling ring for current phase
            drawArc(
                color = theme.accentGlowColor,
                startAngle = -90f,
                sweepAngle = 360f * currentPhaseProgress,
                useCenter = false,
                topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
                size = Size(innerRadius * 2f, innerRadius * 2f),
                style = Stroke(width = innerStrokeWidth + 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Center Content: Phase name, seconds left, total time
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = currentPhaseTitle.uppercase(),
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = theme.accentGlowColor
            )
            Text(
                text = "$secondsLeft с",
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
                color = theme.inhaleColor
            )
            Text(
                text = "Всего: $totalTimeText",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = theme.holdColor
            )
        }
    }
}
