package com.silentbreath.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import com.silentbreath.app.model.MetronomeMode
import com.silentbreath.app.model.MetronomeSoundType
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silentbreath.app.R
import com.silentbreath.app.audio.PhaseSlot
import com.silentbreath.app.audio.SoundLibrary
import com.silentbreath.app.model.PracticeItem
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
import kotlin.math.roundToInt

@Composable
fun SoundMixerScreen(
    viewModel: SilentBreathViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val allPractices by viewModel.allPractices.collectAsState()
    val settings by viewModel.soundSettings.collectAsState()
    val cacheState by viewModel.soundCacheState.collectAsState()
    val previewingSlot by viewModel.previewingSlot.collectAsState()

    var selectedPracticeId by remember {
        mutableStateOf(allPractices.firstOrNull()?.id.orEmpty())
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopPreview() }
    }

    val editingPracticeId: String? = if (settings.applyToAllPractices) null else selectedPracticeId
    val selectedPractice = allPractices.firstOrNull { it.id == selectedPracticeId }
        ?: allPractices.firstOrNull()
    val resolvedSelectedPracticeId = selectedPractice?.id ?: selectedPracticeId
    val hasOverride = resolvedSelectedPracticeId in settings.practiceOverrides
    val activeConfig = if (editingPracticeId == null || !hasOverride) {
        settings.globalConfig
    } else {
        settings.practiceOverrides[resolvedSelectedPracticeId] ?: settings.globalConfig
    }

    val targetPracticeForUpdate: String? = if (settings.applyToAllPractices) null else resolvedSelectedPracticeId

    Scaffold(
        containerColor = BackgroundSerene
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = SlateDark
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.sound_mixer_title),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.sound_mixer_subtitle),
                            fontSize = 12.sp,
                            color = SlateMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (cacheState.isGenerating) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                        border = BorderStroke(1.dp, SlateExtraLight)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.sound_cache_preparing,
                                    Formatters.formatInt(cacheState.completedCount),
                                    Formatters.formatInt(cacheState.totalCount)
                                ),
                                fontSize = 12.sp,
                                color = TealDark
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { cacheState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = TealPrimary,
                                trackColor = TealLight
                            )
                        }
                    }
                }
            }

            // Scope Card (Apply to all practices vs per-practice override)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    border = BorderStroke(1.dp, SlateExtraLight)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.mixer_apply_all),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateDark
                                )
                                Text(
                                    text = stringResource(R.string.mixer_apply_all_hint),
                                    fontSize = 12.sp,
                                    color = SlateMedium
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.applyToAllPractices,
                                onCheckedChange = { viewModel.setApplyToAllPractices(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                            )
                        }

                        if (!settings.applyToAllPractices) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(SlateExtraLight)
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = stringResource(R.string.mixer_practice_selector),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            PracticeSelectorDropdown(
                                practices = allPractices,
                                selectedId = resolvedSelectedPracticeId,
                                overrideIds = settings.practiceOverrides.keys,
                                onSelected = { selectedPracticeId = it }
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.mixer_override_switch),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlateDark,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = hasOverride,
                                    onCheckedChange = { enabled ->
                                        viewModel.setPracticeOverrideEnabled(resolvedSelectedPracticeId, enabled)
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                                )
                            }

                            if (hasOverride) {
                                OutlinedButton(
                                    onClick = { viewModel.setPracticeOverrideEnabled(resolvedSelectedPracticeId, false) },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, SlateExtraLight)
                                ) {
                                    Text(
                                        text = stringResource(R.string.mixer_reset_override),
                                        fontSize = 12.sp,
                                        color = SlateMedium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(TealLight)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (targetPracticeForUpdate == null) {
                                    stringResource(R.string.mixer_editing_global)
                                } else {
                                    stringResource(
                                        R.string.mixer_editing_practice,
                                        selectedPractice?.resolveTitle(context).orEmpty()
                                    )
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TealDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Three phase rows: Inhale, Hold / Pause, Exhale
            item {
                PhaseSoundRowCard(
                    titleResId = R.string.mixer_phase_inhale,
                    soundId = activeConfig.inhaleSoundId,
                    volume = activeConfig.inhaleVolume,
                    isPreviewing = previewingSlot == PhaseSlot.INHALE,
                    onSoundSelected = { id ->
                        viewModel.setPhaseSound(targetPracticeForUpdate, PhaseSlot.INHALE, id)
                    },
                    onVolumeChanged = { vol ->
                        viewModel.setPhaseVolume(targetPracticeForUpdate, PhaseSlot.INHALE, vol)
                    },
                    onTogglePreview = {
                        viewModel.togglePreview(
                            PhaseSlot.INHALE,
                            activeConfig.inhaleSoundId,
                            activeConfig.inhaleVolume
                        )
                    }
                )
            }

            item {
                PhaseSoundRowCard(
                    titleResId = R.string.mixer_phase_hold,
                    soundId = activeConfig.holdSoundId,
                    volume = activeConfig.holdVolume,
                    isPreviewing = previewingSlot == PhaseSlot.HOLD,
                    onSoundSelected = { id ->
                        viewModel.setPhaseSound(targetPracticeForUpdate, PhaseSlot.HOLD, id)
                    },
                    onVolumeChanged = { vol ->
                        viewModel.setPhaseVolume(targetPracticeForUpdate, PhaseSlot.HOLD, vol)
                    },
                    onTogglePreview = {
                        viewModel.togglePreview(
                            PhaseSlot.HOLD,
                            activeConfig.holdSoundId,
                            activeConfig.holdVolume
                        )
                    }
                )
            }

            item {
                PhaseSoundRowCard(
                    titleResId = R.string.mixer_phase_exhale,
                    soundId = activeConfig.exhaleSoundId,
                    volume = activeConfig.exhaleVolume,
                    isPreviewing = previewingSlot == PhaseSlot.EXHALE,
                    onSoundSelected = { id ->
                        viewModel.setPhaseSound(targetPracticeForUpdate, PhaseSlot.EXHALE, id)
                    },
                    onVolumeChanged = { vol ->
                        viewModel.setPhaseVolume(targetPracticeForUpdate, PhaseSlot.EXHALE, vol)
                    },
                    onTogglePreview = {
                        viewModel.togglePreview(
                            PhaseSlot.EXHALE,
                            activeConfig.exhaleSoundId,
                            activeConfig.exhaleVolume
                        )
                    }
                )
            }

            // Master volume, Bell volume, Crossfade, Mute, Mix with other apps
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    border = BorderStroke(1.dp, SlateExtraLight)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Master volume
                        VolumeHeaderRow(
                            label = stringResource(R.string.mixer_master_volume),
                            valueText = stringResource(
                                R.string.mixer_percent_value,
                                Formatters.formatInt((settings.masterVolume * 100).roundToInt())
                            ),
                            icon = if (settings.isMuted) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            }
                        )
                        Slider(
                            value = settings.masterVolume,
                            onValueChange = { viewModel.setMasterVolume(it) },
                            colors = SliderDefaults.colors(
                                thumbColor = TealPrimary,
                                activeTrackColor = TealPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Bell volume
                        VolumeHeaderRow(
                            label = stringResource(R.string.mixer_bell_volume),
                            valueText = stringResource(
                                R.string.mixer_percent_value,
                                Formatters.formatInt((settings.bellVolume * 100).roundToInt())
                            ),
                            icon = Icons.Default.NotificationsActive
                        )
                        Text(
                            text = stringResource(R.string.mixer_bell_hint),
                            fontSize = 11.sp,
                            color = SlateMedium
                        )
                        Slider(
                            value = settings.bellVolume,
                            onValueChange = { viewModel.setBellVolume(it) },
                            colors = SliderDefaults.colors(
                                thumbColor = AmberSecondary,
                                activeTrackColor = AmberSecondary
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Crossfade duration (300 - 800 ms)
                        VolumeHeaderRow(
                            label = stringResource(R.string.mixer_crossfade_label),
                            valueText = stringResource(
                                R.string.mixer_crossfade_ms,
                                Formatters.formatInt(settings.crossfadeMs)
                            ),
                            icon = Icons.Default.GraphicEq
                        )
                        Slider(
                            value = settings.crossfadeMs.toFloat(),
                            onValueChange = { raw ->
                                val snapped = ((raw / 50f).roundToInt() * 50).coerceIn(300, 800)
                                viewModel.setCrossfadeMs(snapped)
                            },
                            valueRange = 300f..800f,
                            steps = 9,
                            colors = SliderDefaults.colors(
                                thumbColor = TealPrimary,
                                activeTrackColor = TealPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(SlateExtraLight)
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        // Mute switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.mixer_mute_all),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateDark,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.isMuted,
                                onCheckedChange = { viewModel.setMuted(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Mix with other apps switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.mixer_mix_other_apps),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateDark
                                )
                                Text(
                                    text = stringResource(R.string.mixer_mix_other_apps_hint),
                                    fontSize = 11.sp,
                                    color = SlateMedium
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.mixWithOtherApps,
                                onCheckedChange = { viewModel.setMixWithOtherApps(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                            )
                        }
                    }
                }
            }

            // End of Phase Fade Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    border = BorderStroke(1.dp, SlateExtraLight)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.mixer_end_fade_title),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateDark
                                )
                                Text(
                                    text = stringResource(R.string.mixer_end_fade_subtitle),
                                    fontSize = 11.sp,
                                    color = SlateMedium
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = settings.endOfPhaseFadeEnabled,
                                onCheckedChange = { viewModel.setEndOfPhaseFadeEnabled(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                            )
                        }

                        if (settings.endOfPhaseFadeEnabled) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SlateExtraLight))
                            Spacer(modifier = Modifier.height(14.dp))

                            VolumeHeaderRow(
                                label = stringResource(R.string.mixer_end_fade_duration_label),
                                valueText = stringResource(
                                    R.string.mixer_end_fade_sec_format,
                                    Formatters.formatDecimal(settings.endOfPhaseFadeSec.toDouble(), 1)
                                ),
                                icon = Icons.Default.GraphicEq
                            )
                            Slider(
                                value = settings.endOfPhaseFadeSec,
                                onValueChange = { viewModel.setEndOfPhaseFadeSec(((it * 2).roundToInt() / 2f).coerceIn(1f, 4f)) },
                                valueRange = 1f..4f,
                                steps = 5,
                                colors = SliderDefaults.colors(thumbColor = TealPrimary, activeTrackColor = TealPrimary)
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.mixer_end_fade_phases_label),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateDark
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = stringResource(R.string.phase_checkbox_hold_in), fontSize = 13.sp, color = SlateDark)
                                    Switch(
                                        checked = settings.endOfPhaseFadeHoldIn,
                                        onCheckedChange = {
                                            viewModel.setEndOfPhaseFadePhases(
                                                settings.endOfPhaseFadeInhale,
                                                it,
                                                settings.endOfPhaseFadeExhale,
                                                settings.endOfPhaseFadeHoldOut
                                            )
                                        },
                                        colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = stringResource(R.string.phase_checkbox_exhale), fontSize = 13.sp, color = SlateDark)
                                    Switch(
                                        checked = settings.endOfPhaseFadeExhale,
                                        onCheckedChange = {
                                            viewModel.setEndOfPhaseFadePhases(
                                                settings.endOfPhaseFadeInhale,
                                                settings.endOfPhaseFadeHoldIn,
                                                it,
                                                settings.endOfPhaseFadeHoldOut
                                            )
                                        },
                                        colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = stringResource(R.string.phase_checkbox_hold_out), fontSize = 13.sp, color = SlateDark)
                                    Switch(
                                        checked = settings.endOfPhaseFadeHoldOut,
                                        onCheckedChange = {
                                            viewModel.setEndOfPhaseFadePhases(
                                                settings.endOfPhaseFadeInhale,
                                                settings.endOfPhaseFadeHoldIn,
                                                settings.endOfPhaseFadeExhale,
                                                it
                                            )
                                        },
                                        colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = stringResource(R.string.phase_checkbox_inhale), fontSize = 13.sp, color = SlateDark)
                                    Switch(
                                        checked = settings.endOfPhaseFadeInhale,
                                        onCheckedChange = {
                                            viewModel.setEndOfPhaseFadePhases(
                                                it,
                                                settings.endOfPhaseFadeHoldIn,
                                                settings.endOfPhaseFadeExhale,
                                                settings.endOfPhaseFadeHoldOut
                                            )
                                        },
                                        colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                                    )
                                }
                            }
                        }
                    }
                }
            }

    // Metronome Card
    item {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateExtraLight)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(TealPrimary.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = TealPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.mixer_metronome_title),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateDark
                            )
                            Text(
                                text = stringResource(R.string.mixer_metronome_subtitle),
                                fontSize = 11.sp,
                                color = SlateMedium
                            )
                        }
                    }
                    Switch(
                        checked = settings.metronome.enabled,
                        onCheckedChange = { viewModel.setMetronomeEnabled(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                    )
                }

                if (settings.metronome.enabled) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SlateExtraLight))
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.mixer_metronome_mode_label),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlateDark
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MetronomeMode.entries.forEach { mode ->
                            val selected = settings.metronome.mode == mode
                            Button(
                                onClick = { viewModel.setMetronomeMode(mode) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) TealPrimary else SlateExtraLight
                                ),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = stringResource(mode.labelResId),
                                    fontSize = 10.sp,
                                    color = if (selected) SurfaceWhite else SlateDark,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (settings.metronome.mode != MetronomeMode.SYNC_PHASE_CHANGE) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.mixer_metronome_bpm, settings.metronome.bpm),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateDark
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { viewModel.setMetronomeBpm(settings.metronome.bpm - 1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = null, tint = TealPrimary)
                                }
                                IconButton(
                                    onClick = { viewModel.setMetronomeBpm(settings.metronome.bpm + 1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = TealPrimary)
                                }
                            }
                        }
                        Slider(
                            value = settings.metronome.bpm.toFloat(),
                            onValueChange = { viewModel.setMetronomeBpm(it.roundToInt()) },
                            valueRange = 30f..200f,
                            colors = SliderDefaults.colors(thumbColor = TealPrimary, activeTrackColor = TealPrimary)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.mixer_metronome_sound_label),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlateDark
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MetronomeSoundType.entries.forEach { stype ->
                            val selected = settings.metronome.soundType == stype
                            Button(
                                onClick = { viewModel.setMetronomeSoundType(stype) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) TealPrimary else SlateExtraLight
                                ),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = stringResource(stype.labelResId),
                                    fontSize = 9.sp,
                                    color = if (selected) SurfaceWhite else SlateDark,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    VolumeHeaderRow(
                        label = stringResource(R.string.mixer_metronome_volume_label),
                        valueText = stringResource(
                            R.string.mixer_percent_value,
                            Formatters.formatInt((settings.metronome.volume * 100).roundToInt())
                        ),
                        icon = Icons.AutoMirrored.Filled.VolumeUp
                    )
                    Slider(
                        value = settings.metronome.volume,
                        onValueChange = { viewModel.setMetronomeVolume(it) },
                        colors = SliderDefaults.colors(thumbColor = TealPrimary, activeTrackColor = TealPrimary)
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    val isPreviewing by viewModel.isPreviewingMetronome.collectAsState()
                    Button(
                        onClick = { viewModel.toggleMetronomePreview() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPreviewing) SlateDark else TealPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isPreviewing) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPreviewing) {
                                stringResource(R.string.mixer_metronome_stop_test)
                            } else {
                                stringResource(R.string.mixer_metronome_start_test)
                            }
                        )
                    }
                }
            }
        }
    }

        }
    }
}

@Composable
private fun VolumeHeaderRow(
    label: String,
    valueText: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TealPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = SlateDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = valueText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TealPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun PhaseSoundRowCard(
    @StringRes titleResId: Int,
    soundId: String,
    volume: Float,
    isPreviewing: Boolean,
    onSoundSelected: (String) -> Unit,
    onVolumeChanged: (Float) -> Unit,
    onTogglePreview: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedSound = SoundLibrary.findById(soundId)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, SlateExtraLight)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(titleResId),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateDark,
                    modifier = Modifier.weight(1f)
                )

                // Preview play/stop button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selectedSound.isSilence) SurfaceContainerLow
                            else if (isPreviewing) AmberSecondary.copy(alpha = 0.15f)
                            else TealLight
                        )
                        .clickable(enabled = !selectedSound.isSilence) { onTogglePreview() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isPreviewing) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = stringResource(
                                if (isPreviewing) R.string.mixer_preview_stop else R.string.mixer_preview_play
                            ),
                            tint = if (selectedSound.isSilence) SlateLight
                            else if (isPreviewing) AmberSecondary
                            else TealPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(
                                if (isPreviewing) R.string.mixer_preview_stop else R.string.mixer_preview_play
                            ),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selectedSound.isSilence) SlateLight
                            else if (isPreviewing) AmberSecondary
                            else TealDark,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Sound picker dropdown
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceContainerLow)
                        .border(1.dp, SlateExtraLight, RoundedCornerShape(14.dp))
                        .clickable { expanded = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(selectedSound.nameResId),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = SlateDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = stringResource(R.string.mixer_select_sound),
                        tint = SlateMedium
                    )
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    SoundLibrary.sounds.forEach { def ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(def.nameResId),
                                    fontWeight = if (def.id == soundId) FontWeight.Bold else FontWeight.Normal,
                                    color = if (def.id == soundId) TealPrimary else SlateDark
                                )
                            },
                            onClick = {
                                expanded = false
                                onSoundSelected(def.id)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.mixer_volume_label),
                    fontSize = 12.sp,
                    color = SlateMedium
                )
                Text(
                    text = stringResource(
                        R.string.mixer_percent_value,
                        Formatters.formatInt((volume * 100).roundToInt())
                    ),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TealPrimary
                )
            }
            Slider(
                value = volume,
                onValueChange = onVolumeChanged,
                enabled = !selectedSound.isSilence,
                colors = SliderDefaults.colors(
                    thumbColor = TealPrimary,
                    activeTrackColor = TealPrimary
                )
            )
        }
    }
}

@Composable
private fun PracticeSelectorDropdown(
    practices: List<PracticeItem>,
    selectedId: String,
    overrideIds: Set<String>,
    onSelected: (String) -> Unit
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    val selected = practices.firstOrNull { it.id == selectedId }
        ?: practices.firstOrNull()

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceContainerLow)
                .border(1.dp, SlateExtraLight, RoundedCornerShape(14.dp))
                .clickable(enabled = practices.isNotEmpty()) { expanded = true }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selected?.resolveTitle(context).orEmpty(),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = SlateDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected != null && selected.id in overrideIds) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(TealLight)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.mixer_override_active_badge),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TealDark
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = stringResource(R.string.mixer_practice_selector),
                tint = SlateMedium
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            practices.forEach { practice ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = practice.resolveTitle(context),
                                fontWeight = if (practice.id == selectedId) FontWeight.Bold else FontWeight.Normal,
                                color = if (practice.id == selectedId) TealPrimary else SlateDark
                            )
                            if (practice.id in overrideIds) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "•",
                                    color = TealPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelected(practice.id)
                    }
                )
            }
        }
    }
}
