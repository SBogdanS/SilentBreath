package com.silentbreath.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.silentbreath.app.ui.components.VisualPaletteBottomSheet
import com.silentbreath.app.ui.components.visuals.PhaseVisualContainer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silentbreath.app.R
import com.silentbreath.app.audio.SoundLibrary
import com.silentbreath.app.model.BreathPhaseType
import com.silentbreath.app.ui.SilentBreathViewModel
import com.silentbreath.app.ui.theme.AmberSecondary
import com.silentbreath.app.ui.theme.BackgroundSerene
import com.silentbreath.app.ui.theme.SlateDark
import com.silentbreath.app.ui.theme.SlateExtraLight
import com.silentbreath.app.ui.theme.SlateLight
import com.silentbreath.app.ui.theme.SlateMedium
import com.silentbreath.app.ui.theme.SurfaceContainerLow
import com.silentbreath.app.ui.theme.SurfaceWhite
import com.silentbreath.app.ui.theme.TealDark
import com.silentbreath.app.ui.theme.TealLight
import com.silentbreath.app.ui.theme.TealPrimary
import com.silentbreath.app.util.Formatters

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: SilentBreathViewModel,
    onNavigateBack: () -> Unit,
    onSessionComplete: () -> Unit,
    onNavigateToSoundMixer: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.sessionState.collectAsState()
    val builderChain by viewModel.builderChain.collectAsState()
    val activeChain by viewModel.activeSessionChain.collectAsState()
    val chain = activeChain.ifEmpty { builderChain }
    val soundSettings by viewModel.soundSettings.collectAsState()
    val visualSettings by viewModel.visualSettings.collectAsState()
    val completedEvents by viewModel.sessionCompletedEvents.collectAsState()
    val sessionError by viewModel.sessionErrorMessage.collectAsState()

    val paletteSheetState = rememberModalBottomSheetState()
    var showPaletteSheet by remember { mutableStateOf(false) }

    var initialCompletedCount by remember { mutableIntStateOf(completedEvents) }
    LaunchedEffect(completedEvents) {
        if (completedEvents > initialCompletedCount) {
            initialCompletedCount = completedEvents
            onSessionComplete()
        }
    }

    val currentPractice = chain.getOrNull(state.currentPracticeIndex)
        ?: chain.firstOrNull()
    val nextPractice = chain.getOrNull(state.currentPracticeIndex + 1)
    val currentPhase = currentPractice?.phases?.getOrNull(state.currentPhaseIndex)

    val elapsedText = Formatters.formatTimerMmSs(state.sessionElapsedSeconds)
    val totalText = Formatters.formatTimerMmSs(state.sessionTotalSeconds)
    val timerText = stringResource(R.string.player_timer_format, elapsedText, totalText)

    val scaleAnim = remember { Animatable(1.0f) }

    LaunchedEffect(
        state.currentPracticeIndex,
        state.currentPhaseIndex,
        state.isTransitioning,
        state.isPaused
    ) {
        if (state.isPaused) {
            scaleAnim.stop()
        } else if (state.isTransitioning) {
            val remainingMs = (state.transitionSecondsRemaining.coerceAtLeast(1) * 1000)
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
            val durationMs = (state.phaseSecondsRemaining.coerceAtLeast(1) * 1000)
            scaleAnim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "breathingGlow")
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseGlow"
    )

    val activeConfig = soundSettings.effectiveConfigFor(currentPractice?.id)
    val activePhaseSoundName = if (soundSettings.isMuted) {
        stringResource(R.string.player_sound_muted)
    } else {
        val phaseType = currentPhase?.type ?: BreathPhaseType.INHALE
        val soundId = activeConfig.soundForPhase(phaseType).first
        stringResource(SoundLibrary.findById(soundId).nameResId)
    }

    Scaffold(
        containerColor = BackgroundSerene,
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(16.dp),
                color = SurfaceWhite
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.skipToNextPractice() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SurfaceContainerLow)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = stringResource(R.string.action_skip),
                            tint = SlateDark
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(TealPrimary, TealDark)
                                )
                            )
                            .clickable { viewModel.togglePause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (state.isPaused) {
                                stringResource(R.string.action_resume)
                            } else {
                                stringResource(R.string.action_pause)
                            },
                            tint = SurfaceWhite,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.endSessionEarly() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SurfaceContainerLow)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = stringResource(R.string.action_end_session),
                            tint = SlateDark
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = SlateDark
                    )
                }

                Text(
                    text = stringResource(R.string.player_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )

                IconButton(onClick = { showPaletteSheet = true }) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = stringResource(R.string.visual_title),
                        tint = TealPrimary
                    )
                }

                IconButton(onClick = onNavigateToSoundMixer) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = stringResource(R.string.sound_mixer_title),
                        tint = TealPrimary
                    )
                }
            }

            // Current Practice Badge & Overall Time
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                border = BorderStroke(1.dp, SlateExtraLight)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(TealPrimary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val practiceTitle = currentPractice?.resolveTitle(context)
                                ?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.phase_breathe)
                            Text(
                                text = stringResource(
                                    R.string.player_practice_progress,
                                    Formatters.formatInt(state.currentPracticeIndex + 1),
                                    Formatters.formatInt(chain.size.coerceAtLeast(1)),
                                    practiceTitle
                                ),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.player_cycle_progress,
                                Formatters.formatInt(state.currentCycle),
                                Formatters.formatInt(state.totalCyclesForPractice)
                            ),
                            fontSize = 11.sp,
                            color = SlateMedium,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = timerText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TealPrimary,
                        maxLines = 1
                    )
                }
            }

            if (nextPractice != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = TealLight.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = TealPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                R.string.player_up_next,
                                nextPractice.resolveTitle(context),
                                nextPractice.resolveSubtitle(context)
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TealDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Central Native Breathing Visualizer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                currentPractice?.let { practiceItem ->
                    PhaseVisualContainer(
                        practice = practiceItem,
                        sessionState = state,
                        visualSettings = visualSettings
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Rhythm Guide Chips (FlowRow prevents overflow on long Russian phase names)
            FlowRow(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceWhite)
                    .border(1.dp, SlateExtraLight, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val validPhases = currentPractice?.phases?.filter { it.durationSeconds > 0 }.orEmpty()
                validPhases.forEachIndexed { idx, phase ->
                    val originalIndex = currentPractice?.phases?.indexOf(phase) ?: -1
                    val isCurrent = originalIndex == state.currentPhaseIndex && !state.isTransitioning
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(
                                R.string.player_phase_chip,
                                stringResource(phase.type.actionTextResId),
                                Formatters.formatDurationTenths(phase.durationTenths)
                            ),
                            fontSize = 11.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) TealPrimary else SlateMedium
                        )
                        if (idx < validPhases.lastIndex) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "•", color = SlateLight, fontSize = 10.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Soundscape Control Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clickable { onNavigateToSoundMixer() },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                border = BorderStroke(1.dp, SlateExtraLight)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(TealLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = TealPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.player_acoustic_resonance),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activePhaseSoundName,
                                fontSize = 12.sp,
                                color = TealPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.setMuted(!soundSettings.isMuted) }) {
                            Icon(
                                imageVector = if (soundSettings.isMuted) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = stringResource(R.string.mixer_mute_all),
                                tint = if (soundSettings.isMuted) SlateLight else TealPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(TealLight)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.player_open_mixer),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TealDark,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        if (showPaletteSheet) {
            VisualPaletteBottomSheet(
                sheetState = paletteSheetState,
                settings = visualSettings,
                onSelectStyle = { viewModel.setVisualStyle(it) },
                onSelectTheme = { viewModel.setVisualColorTheme(it) },
                onToggleCycleGraph = { viewModel.setShowCycleGraph(it) },
                onDismiss = { showPaletteSheet = false }
            )
        }

        if (sessionError != null) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {
                    viewModel.clearSessionError()
                    onNavigateBack()
                },
                title = { Text(stringResource(R.string.error_dialog_title)) },
                text = { Text(sessionError.orEmpty()) },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            viewModel.clearSessionError()
                            onNavigateBack()
                        }
                    ) {
                        Text(stringResource(R.string.action_ok), color = TealPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}
