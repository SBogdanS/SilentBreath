package com.silentbreath.app.ui.components.visuals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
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

@Composable
fun PatternGraphVisual(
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

    val tenthsCompletedInPrevious = activePhases.take(activePhaseIdxInNonZero).sumOf { it.durationTenths }
    val phaseTotalTenths = currentPhase?.durationTenths?.coerceAtLeast(1) ?: 1
    val phaseTenthsElapsed = (phaseTotalTenths - sessionState.phaseTenthsRemaining).coerceIn(0, phaseTotalTenths)
    val overallElapsedTenths = tenthsCompletedInPrevious + phaseTenthsElapsed
    val cycleProgress = (overallElapsedTenths.toFloat() / totalCycleTenths.toFloat()).coerceIn(0f, 1f)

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

    val sessionProgress = (sessionState.sessionElapsedSeconds.toFloat() / sessionState.sessionTotalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top: Phase name & seconds remaining
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = currentPhaseTitle.uppercase(),
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = theme.accentGlowColor
            )
            Text(
                text = "$secondsLeft с",
                fontSize = 38.sp,
                fontWeight = FontWeight.Bold,
                color = theme.inhaleColor
            )
        }

        // Center: Canvas Pattern Line Chart
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .aspectRatio(1.6f)
            ) {
                val w = size.width
                val h = size.height
                val paddingX = w * 0.08f
                val paddingY = h * 0.15f
                val chartW = w - paddingX * 2f
                val chartH = h - paddingY * 2f

                val yLow = paddingY + chartH
                val yHigh = paddingY

                // Build points for segments
                var currentX = paddingX
                val points = ArrayList<Offset>()
                points.add(Offset(currentX, yLow))

                for (phase in activePhases) {
                    val phaseFraction = phase.durationTenths.toFloat() / totalCycleTenths.toFloat()
                    val dx = phaseFraction * chartW
                    val nextX = currentX + dx

                    val targetY = when (phase.type) {
                        BreathPhaseType.INHALE -> yHigh
                        BreathPhaseType.HOLD_IN -> yHigh
                        BreathPhaseType.EXHALE -> yLow
                        BreathPhaseType.HOLD_OUT -> yLow
                        else -> yLow
                    }
                    points.add(Offset(nextX, targetY))
                    currentX = nextX
                }

                // Draw segments with phase colors
                var px = paddingX
                for (i in activePhases.indices) {
                    val phase = activePhases[i]
                    val phaseColor = when (phase.type) {
                        BreathPhaseType.INHALE -> theme.inhaleColor
                        BreathPhaseType.HOLD_IN, BreathPhaseType.HOLD_OUT -> theme.holdColor
                        BreathPhaseType.EXHALE -> theme.exhaleColor
                        else -> theme.inhaleColor
                    }

                    val pStart = points[i]
                    val pEnd = points[i + 1]

                    drawLine(
                        color = phaseColor,
                        start = pStart,
                        end = pEnd,
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    px = pEnd.x
                }

                // Build full path for cursor distance measuring
                val fullPath = Path().apply {
                    if (points.isNotEmpty()) {
                        moveTo(points[0].x, points[0].y)
                        for (i in 1 until points.size) {
                            lineTo(points[i].x, points[i].y)
                        }
                    }
                }
                val measure = PathMeasure().apply { setPath(fullPath, false) }
                val totalLength = measure.length.coerceAtLeast(1f)
                val cursorDist = totalLength * cycleProgress

                val cursorPos = measure.getPosition(cursorDist)

                // Vertical cursor line
                drawLine(
                    color = theme.accentGlowColor.copy(alpha = 0.5f),
                    start = Offset(cursorPos.x, yHigh - 10.dp.toPx()),
                    end = Offset(cursorPos.x, yLow + 10.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Moving marker dot
                drawCircle(
                    color = theme.accentGlowColor.copy(alpha = 0.4f),
                    radius = 12.dp.toPx(),
                    center = cursorPos
                )
                drawCircle(
                    color = Color.White,
                    radius = 6.dp.toPx(),
                    center = cursorPos
                )
            }
        }

        // Bottom: Overall Session Progress Bar
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LinearProgressIndicator(
                progress = { sessionProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = theme.inhaleColor,
                trackColor = theme.exhaleColor.copy(alpha = 0.2f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${(sessionProgress * 100).toInt()}% завершено",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = theme.holdColor
            )
        }
    }
}
