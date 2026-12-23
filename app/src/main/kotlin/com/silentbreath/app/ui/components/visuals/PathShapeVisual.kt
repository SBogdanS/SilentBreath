package com.silentbreath.app.ui.components.visuals

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silentbreath.app.R
import com.silentbreath.app.model.BreathPhase
import com.silentbreath.app.model.BreathPhaseType
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.model.VisualColorTheme
import com.silentbreath.app.ui.ActiveSessionState
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PathShapeVisual(
    practice: PracticeItem,
    sessionState: ActiveSessionState,
    theme: VisualColorTheme,
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Filter out 0s phases
    val activePhases = remember(practice) {
        practice.phases.filter { it.durationTenths > 0 }
    }
    val phaseCount = activePhases.size.coerceAtLeast(2)
    val totalCycleTenths = activePhases.sumOf { it.durationTenths }.coerceAtLeast(1)

    // Current phase & progression inside cycle (0.0 to 1.0)
    val currentPhaseIndex = sessionState.currentPhaseIndex.coerceIn(0, (practice.phases.size - 1).coerceAtLeast(0))
    val currentPhase = practice.phases.getOrNull(currentPhaseIndex)

    val activePhaseIdxInNonZero = remember(currentPhaseIndex, activePhases) {
        val active = activePhases.indexOfFirst { it.type == currentPhase?.type }
        if (active >= 0) active else 0
    }

    // Compute exact cycle progress [0.0..1.0] with 0.1s precision
    val tenthsCompletedInPreviousPhases = activePhases.take(activePhaseIdxInNonZero).sumOf { it.durationTenths }
    val phaseTotalTenths = currentPhase?.durationTenths?.coerceAtLeast(1) ?: 1
    val phaseTenthsElapsed = (phaseTotalTenths - sessionState.phaseTenthsRemaining).coerceIn(0, phaseTotalTenths)
    val overallElapsedTenths = tenthsCompletedInPreviousPhases + phaseTenthsElapsed
    val cycleProgress = (overallElapsedTenths.toFloat() / totalCycleTenths.toFloat()).coerceIn(0f, 1f)

    // Smoothly animate core scale (0.0 to 1.0) based on phase
    val coreExpansionTarget = when (currentPhase?.type) {
        BreathPhaseType.INHALE -> 1.0f - (sessionState.phaseTenthsRemaining.toFloat() / phaseTotalTenths.toFloat())
        BreathPhaseType.HOLD_IN -> 1.0f
        BreathPhaseType.EXHALE -> sessionState.phaseTenthsRemaining.toFloat() / phaseTotalTenths.toFloat()
        BreathPhaseType.HOLD_OUT -> 0.15f
        else -> 0.5f
    }.coerceIn(0.15f, 1.0f)

    val animatedCoreScale by animateFloatAsState(
        targetValue = if (reduceMotion) 0.5f else coreExpansionTarget,
        animationSpec = tween(durationMillis = 200, easing = LinearEasing),
        label = "coreScale"
    )

    // Morph parameter for shape transition (e.g. 3 vs 4 vertices)
    val shapeVerticesTarget = phaseCount.toFloat()
    val animatedVertices by animateFloatAsState(
        targetValue = shapeVerticesTarget,
        animationSpec = tween(durationMillis = 600),
        label = "shapeVertices"
    )

    val practiceTitle = practice.resolveTitle(context)
    val patternSubtitle = remember(practice) {
        activePhases.joinToString(" · ") { phase ->
            val label = context.resources.getString(phase.type.actionTextResId).uppercase()
            "$label ${phase.durationSeconds.toInt()}"
        }
    }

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

    if (isLandscape) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                CanvasShapeDrawing(
                    activePhases = activePhases,
                    totalCycleTenths = totalCycleTenths,
                    cycleProgress = cycleProgress,
                    animatedVertices = animatedVertices,
                    coreScale = animatedCoreScale,
                    theme = theme,
                    context = context
                )
            }
            Column(
                modifier = Modifier
                    .weight(0.8f)
                    .padding(start = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = practiceTitle,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = theme.inhaleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = patternSubtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = theme.holdColor,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = currentPhaseTitle.uppercase(),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = theme.accentGlowColor
                )
                Text(
                    text = "$secondsLeft с",
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    color = theme.inhaleColor
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header: practice title & pattern
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = practiceTitle,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = theme.inhaleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = patternSubtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = theme.holdColor,
                    textAlign = TextAlign.Center
                )
            }

            // Shape Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                CanvasShapeDrawing(
                    activePhases = activePhases,
                    totalCycleTenths = totalCycleTenths,
                    cycleProgress = cycleProgress,
                    animatedVertices = animatedVertices,
                    coreScale = animatedCoreScale,
                    theme = theme,
                    context = context
                )
            }

            // Footer: current phase name & countdown
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = currentPhaseTitle.uppercase(),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = theme.accentGlowColor
                )
                Text(
                    text = "$secondsLeft с",
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = theme.inhaleColor
                )
            }
        }
    }
}

@Composable
private fun CanvasShapeDrawing(
    activePhases: List<BreathPhase>,
    totalCycleTenths: Int,
    cycleProgress: Float,
    animatedVertices: Float,
    coreScale: Float,
    theme: VisualColorTheme,
    context: android.content.Context
) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .aspectRatio(1f)
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.36f
        val numVertices = animatedVertices.toInt().coerceAtLeast(2)

        // Build geometric polygon path
        val vertices = ArrayList<Offset>()
        if (numVertices == 3) {
            // Triangle: Inhale = bottom to top-left, Hold = top edge, Exhale = right to bottom
            val pBottom = Offset(center.x, center.y + radius)
            val pTopLeft = Offset(center.x - radius * 0.866f, center.y - radius * 0.5f)
            val pTopRight = Offset(center.x + radius * 0.866f, center.y - radius * 0.5f)
            vertices.add(pBottom)
            vertices.add(pTopLeft)
            vertices.add(pTopRight)
        } else if (numVertices == 4) {
            // Square: Top-left, Top-right, Bottom-right, Bottom-left
            val half = radius * 0.75f
            vertices.add(Offset(center.x - half, center.y + half)) // Bottom-Left
            vertices.add(Offset(center.x - half, center.y - half)) // Top-Left
            vertices.add(Offset(center.x + half, center.y - half)) // Top-Right
            vertices.add(Offset(center.x + half, center.y + half)) // Bottom-Right
        } else {
            // 2 vertices: Lens / Line
            vertices.add(Offset(center.x - radius, center.y))
            vertices.add(Offset(center.x + radius, center.y))
        }

        val basePath = Path().apply {
            if (vertices.isNotEmpty()) {
                moveTo(vertices[0].x, vertices[0].y)
                for (i in 1 until vertices.size) {
                    lineTo(vertices[i].x, vertices[i].y)
                }
                close()
            }
        }

        val pathMeasure = PathMeasure().apply {
            setPath(basePath, true)
        }
        val totalLength = pathMeasure.length.coerceAtLeast(1f)

        // 1. Draw inner soft translucent core that expands on Inhale & contracts on Exhale
        val coreRadius = radius * 0.55f * coreScale
        drawCircle(
            color = theme.accentGlowColor.copy(alpha = 0.18f),
            radius = coreRadius,
            center = center
        )

        // 2. Draw muted background path
        drawPath(
            path = basePath,
            color = theme.exhaleColor.copy(alpha = 0.35f),
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        )

        // 3. Draw completed path in bright white/accent and remaining in phase accent color
        val progressLen = totalLength * cycleProgress
        val completedPath = Path()
        pathMeasure.getSegment(0f, progressLen, completedPath, true)

        drawPath(
            path = completedPath,
            color = Color.White,
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
        )

        // 4. Draw tick marks along every edge (one per second of phase)
        val edgeCount = vertices.size
        if (activePhases.isNotEmpty()) {
            for (i in 0 until edgeCount) {
                val vStart = vertices[i]
                val vEnd = vertices[(i + 1) % edgeCount]
                val phase = activePhases.getOrNull(i % activePhases.size) ?: continue
                val phaseSeconds = phase.durationSeconds.toInt().coerceAtLeast(1)

                for (sec in 1..phaseSeconds) {
                    val fraction = sec.toFloat() / phaseSeconds.toFloat()
                    val tickX = vStart.x + (vEnd.x - vStart.x) * fraction
                    val tickY = vStart.y + (vEnd.y - vStart.y) * fraction

                    val dx = vEnd.x - vStart.x
                    val dy = vEnd.y - vStart.y
                    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                    val nx = -dy / len
                    val ny = dx / len

                    val tickLen = 6.dp.toPx()
                    drawLine(
                        color = theme.accentGlowColor.copy(alpha = 0.6f),
                        start = Offset(tickX - nx * tickLen, tickY - ny * tickLen),
                        end = Offset(tickX + nx * tickLen, tickY + ny * tickLen),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 5. Draw glowing marker dot moving smoothly along path with 0.1s precision
        val markerPos = pathMeasure.getPosition(progressLen)

        // Outer glow
        drawCircle(
            color = theme.accentGlowColor.copy(alpha = 0.45f),
            radius = 14.dp.toPx(),
            center = markerPos
        )
        // Core dot
        drawCircle(
            color = Color.White,
            radius = 7.dp.toPx(),
            center = markerPos
        )
    }
}
