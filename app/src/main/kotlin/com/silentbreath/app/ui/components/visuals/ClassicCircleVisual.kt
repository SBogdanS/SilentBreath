package com.silentbreath.app.ui.components.visuals

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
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
fun ClassicCircleVisual(
    practice: PracticeItem,
    sessionState: ActiveSessionState,
    theme: VisualColorTheme,
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val currentPhaseIndex = sessionState.currentPhaseIndex.coerceIn(0, (practice.phases.size - 1).coerceAtLeast(0))
    val currentPhase = practice.phases.getOrNull(currentPhaseIndex)

    val scaleAnim = remember { Animatable(1.0f) }

    LaunchedEffect(
        sessionState.currentPracticeIndex,
        sessionState.currentPhaseIndex,
        sessionState.isTransitioning,
        sessionState.isPaused,
        reduceMotion
    ) {
        if (reduceMotion || sessionState.isPaused) {
            scaleAnim.stop()
        } else if (sessionState.isTransitioning) {
            val remainingMs = (sessionState.transitionSecondsRemaining.coerceAtLeast(1) * 1000)
            scaleAnim.animateTo(
                targetValue = 1.15f,
                animationSpec = tween(durationMillis = minOf(1000, remainingMs), easing = FastOutSlowInEasing)
            )
        } else {
            val target = when (currentPhase?.type) {
                BreathPhaseType.INHALE -> 1.55f
                BreathPhaseType.HOLD_IN -> 1.55f
                BreathPhaseType.EXHALE -> 1.0f
                BreathPhaseType.HOLD_OUT -> 1.0f
                else -> 1.0f
            }
            val durationMs = (sessionState.phaseSecondsRemaining.coerceAtLeast(1) * 1000)
            scaleAnim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulseGlow")
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseGlow"
    )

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

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(240.dp)
                .aspectRatio(1f)
                .scale(scaleAnim.value * pulseGlow)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            theme.inhaleColor,
                            theme.exhaleColor
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = currentPhaseTitle.uppercase(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = theme.accentGlowColor
                )
                Text(
                    text = "$secondsLeft с",
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                    color = theme.backgroundColor
                )
            }
        }
    }
}
