package com.silentbreath.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silentbreath.app.R
import com.silentbreath.app.data.CustomPracticeRepository
import com.silentbreath.app.model.BreathPhaseType
import com.silentbreath.app.model.PracticeCategory
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.model.PracticeLengthMode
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeEditorScreen(
    viewModel: SilentBreathViewModel,
    practiceId: String?,
    duplicateFromId: String?,
    onNavigateBack: () -> Unit,
    onStartTestSession: () -> Unit
) {
    val context = LocalContext.current
    val allPractices by viewModel.allPractices.collectAsState()

    val sourcePractice = remember(practiceId, duplicateFromId, allPractices) {
        val lookupId = practiceId ?: duplicateFromId
        if (lookupId != null) allPractices.firstOrNull { it.id == lookupId } else null
    }
    val isEditingExisting = practiceId != null && sourcePractice?.isCustom == true
    val copySuffix = stringResource(R.string.editor_copy_suffix)

    var name by remember(sourcePractice?.id, practiceId, duplicateFromId) {
        val initial = when {
            sourcePractice == null -> ""
            duplicateFromId != null -> "${sourcePractice.resolveTitle(context)} $copySuffix".take(60)
            else -> sourcePractice.resolveTitle(context)
        }
        mutableStateOf(initial)
    }

    var description by remember(sourcePractice?.id, practiceId, duplicateFromId) {
        mutableStateOf(sourcePractice?.resolveDescription(context).orEmpty())
    }

    var tag by remember(sourcePractice?.id, practiceId, duplicateFromId) {
        mutableStateOf(
            if (sourcePractice != null) sourcePractice.resolveTag(context)
            else context.getString(R.string.cat_my_practices)
        )
    }

    val phaseMap = remember(sourcePractice) {
        sourcePractice?.phases?.associateBy { it.type }.orEmpty()
    }

    var inhaleTenths by remember(sourcePractice?.id) {
        mutableIntStateOf(phaseMap[BreathPhaseType.INHALE]?.durationTenths ?: 40)
    }
    var holdInTenths by remember(sourcePractice?.id) {
        mutableIntStateOf(phaseMap[BreathPhaseType.HOLD_IN]?.durationTenths ?: 40)
    }
    var exhaleTenths by remember(sourcePractice?.id) {
        mutableIntStateOf(phaseMap[BreathPhaseType.EXHALE]?.durationTenths ?: 40)
    }
    var holdOutTenths by remember(sourcePractice?.id) {
        mutableIntStateOf(phaseMap[BreathPhaseType.HOLD_OUT]?.durationTenths ?: 40)
    }

    var lengthMode by remember(sourcePractice?.id) {
        mutableStateOf(sourcePractice?.lengthMode ?: PracticeLengthMode.CYCLES)
    }
    var cyclesInput by remember(sourcePractice?.id) {
        mutableIntStateOf((sourcePractice?.cycles ?: 10).coerceIn(1, CustomPracticeRepository.MAX_CYCLES))
    }
    var minutesInput by remember(sourcePractice?.id) {
        mutableIntStateOf((sourcePractice?.targetMinutes ?: 5).coerceIn(1, CustomPracticeRepository.MAX_MINUTES))
    }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    val phases = remember(inhaleTenths, holdInTenths, exhaleTenths, holdOutTenths) {
        CustomPracticeRepository.buildPhases(inhaleTenths, holdInTenths, exhaleTenths, holdOutTenths)
    }
    val cycleTenths = inhaleTenths + holdInTenths + exhaleTenths + holdOutTenths
    val (computedCycles, computedMins, computedTotalSecs) = remember(
        phases,
        lengthMode,
        cyclesInput,
        minutesInput
    ) {
        if (cycleTenths <= 0) Triple(1, 1, 0)
        else CustomPracticeRepository.computeCyclesAndDuration(phases, lengthMode, cyclesInput, minutesInput)
    }

    val errNameRequired = stringResource(R.string.editor_error_name_required)
    val errPhaseRequired = stringResource(R.string.editor_error_phase_required)
    val errMaxDuration = stringResource(R.string.editor_error_max_duration)

    fun buildValidatedPractice(overrideId: String? = null): PracticeItem? {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            errorMessage = errNameRequired
            return null
        }
        if (cycleTenths <= 0) {
            errorMessage = errPhaseRequired
            return null
        }
        if (computedTotalSecs > 120 * 60) {
            errorMessage = errMaxDuration
            return null
        }
        errorMessage = null
        val targetId = overrideId ?: if (isEditingExisting) {
            practiceId!!
        } else {
            "custom_${System.currentTimeMillis()}"
        }
        return PracticeItem(
            id = targetId,
            number = sourcePractice?.number ?: 0,
            customTitle = trimmedName.take(60),
            customSubtitle = null,
            customDescription = description.trim().take(200).ifBlank { null },
            durationMinutes = computedMins,
            totalDurationSeconds = computedTotalSecs,
            cycles = computedCycles,
            levelResId = R.string.level_custom,
            customTag = tag.trim().take(32).ifBlank { null },
            category = PracticeCategory.MY_PRACTICES,
            phases = phases,
            isCustom = true,
            lengthMode = lengthMode,
            targetMinutes = minutesInput
        )
    }

    val presetTags = listOf(
        stringResource(R.string.tag_down_regulate),
        stringResource(R.string.tag_deep_rest),
        stringResource(R.string.tag_vitality),
        stringResource(R.string.tag_coherence),
        stringResource(R.string.tag_grounding),
        stringResource(R.string.tag_balance)
    )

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
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val testItem = buildValidatedPractice(overrideId = "preview_test_${System.currentTimeMillis()}")
                            if (testItem != null) {
                                viewModel.testPracticeNow(testItem)
                                onStartTestSession()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, TealPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = TealPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.editor_test),
                            color = TealPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            val saved = buildValidatedPractice()
                            if (saved != null) {
                                viewModel.saveCustomPractice(saved)
                                onNavigateBack()
                            }
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.editor_save),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            // Top bar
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
                Text(
                    text = stringResource(
                        if (isEditingExisting) R.string.editor_title_edit
                        else if (duplicateFromId != null) R.string.editor_title_duplicate
                        else R.string.editor_title_new
                    ),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val practice = buildValidatedPractice(overrideId = "export_${System.currentTimeMillis()}")
                        if (practice != null) {
                            val json = viewModel.exportPracticeJson(practice)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, practice.resolveTitle(context))
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    shareIntent,
                                    context.getString(R.string.editor_export_share_title)
                                )
                            )
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = stringResource(R.string.editor_export_json),
                        tint = TealPrimary
                    )
                }
            }

            if (errorMessage != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                    border = BorderStroke(1.dp, Color(0xFFEF9A9A))
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = Color(0xFFC62828),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Live Pattern Preview Card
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
                        Text(
                            text = stringResource(R.string.editor_live_preview),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateDark
                        )
                        Text(
                            text = stringResource(
                                R.string.editor_cycle_duration,
                                Formatters.formatDurationTenths(cycleTenths)
                            ),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TealPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Proportional timeline bar
                    val nonZero = phases.filter { it.durationTenths > 0 }
                    if (nonZero.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(18.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(SurfaceContainerLow),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            nonZero.forEach { phase ->
                                val barColor = when (phase.type) {
                                    BreathPhaseType.INHALE -> TealPrimary
                                    BreathPhaseType.HOLD_IN -> AmberSecondary
                                    BreathPhaseType.EXHALE -> TealDark
                                    BreathPhaseType.HOLD_OUT -> SlateMedium
                                    BreathPhaseType.TRANSITION -> SlateLight
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(phase.durationTenths.toFloat())
                                        .height(18.dp)
                                        .background(barColor)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(18.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(SurfaceContainerLow)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        phases.filter { it.durationTenths > 0 }.forEach { phase ->
                            Text(
                                text = stringResource(
                                    R.string.player_phase_chip,
                                    stringResource(phase.type.actionTextResId),
                                    Formatters.formatDurationTenths(phase.durationTenths)
                                ),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMedium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            R.string.editor_total_summary,
                            pluralStringResource(R.plurals.cycles_count, computedCycles, computedCycles),
                            Formatters.formatTimerMmSs(computedTotalSecs)
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TealDark
                    )
                }
            }

            // General info Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                border = BorderStroke(1.dp, SlateExtraLight)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it.take(60)
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.editor_name_label)) },
                        placeholder = { Text(stringResource(R.string.editor_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealPrimary,
                            focusedLabelColor = TealPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(200) },
                        label = { Text(stringResource(R.string.editor_description_label)) },
                        placeholder = { Text(stringResource(R.string.editor_description_hint)) },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealPrimary,
                            focusedLabelColor = TealPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = tag,
                        onValueChange = { tag = it.take(32) },
                        label = { Text(stringResource(R.string.editor_tag_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealPrimary,
                            focusedLabelColor = TealPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetTags.forEach { preset ->
                            val selected = tag.equals(preset, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) TealPrimary else SurfaceContainerLow)
                                    .clickable { tag = preset }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = preset,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (selected) SurfaceWhite else SlateDark
                                )
                            }
                        }
                    }
                }
            }

            // Phase durations Card (0.1 s precision)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                border = BorderStroke(1.dp, SlateExtraLight)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.editor_phases_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateDark
                    )
                    Text(
                        text = stringResource(R.string.editor_phases_hint),
                        fontSize = 11.sp,
                        color = SlateMedium
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    PhaseDurationRow(
                        label = stringResource(R.string.editor_phase_inhale),
                        accentColor = TealPrimary,
                        tenths = inhaleTenths,
                        onTenthsChange = {
                            inhaleTenths = it
                            errorMessage = null
                        }
                    )
                    PhaseDivider()
                    PhaseDurationRow(
                        label = stringResource(R.string.editor_phase_hold_in),
                        accentColor = AmberSecondary,
                        tenths = holdInTenths,
                        onTenthsChange = {
                            holdInTenths = it
                            errorMessage = null
                        }
                    )
                    PhaseDivider()
                    PhaseDurationRow(
                        label = stringResource(R.string.editor_phase_exhale),
                        accentColor = TealDark,
                        tenths = exhaleTenths,
                        onTenthsChange = {
                            exhaleTenths = it
                            errorMessage = null
                        }
                    )
                    PhaseDivider()
                    PhaseDurationRow(
                        label = stringResource(R.string.editor_phase_hold_out),
                        accentColor = SlateMedium,
                        tenths = holdOutTenths,
                        onTenthsChange = {
                            holdOutTenths = it
                            errorMessage = null
                        }
                    )
                }
            }

            // Practice length Card (cycles or total minutes)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                border = BorderStroke(1.dp, SlateExtraLight)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.editor_length_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateDark
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LengthModeChip(
                            label = stringResource(R.string.editor_length_by_cycles),
                            selected = lengthMode == PracticeLengthMode.CYCLES,
                            onClick = { lengthMode = PracticeLengthMode.CYCLES },
                            modifier = Modifier.weight(1f)
                        )
                        LengthModeChip(
                            label = stringResource(R.string.editor_length_by_minutes),
                            selected = lengthMode == PracticeLengthMode.MINUTES,
                            onClick = { lengthMode = PracticeLengthMode.MINUTES },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (lengthMode == PracticeLengthMode.CYCLES) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pluralStringResource(R.plurals.cycles_count, cyclesInput, cyclesInput),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmallStepButton(
                                    icon = Icons.Default.Remove,
                                    contentDescription = stringResource(R.string.editor_cd_decrease),
                                    onClick = { cyclesInput = (cyclesInput - 1).coerceAtLeast(1) }
                                )
                                SmallStepButton(
                                    icon = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.editor_cd_increase),
                                    onClick = {
                                        cyclesInput = (cyclesInput + 1).coerceAtMost(CustomPracticeRepository.MAX_CYCLES)
                                    }
                                )
                            }
                        }
                        Slider(
                            value = cyclesInput.toFloat(),
                            onValueChange = {
                                cyclesInput = it.roundToInt().coerceIn(1, CustomPracticeRepository.MAX_CYCLES)
                            },
                            valueRange = 1f..60f,
                            colors = SliderDefaults.colors(
                                thumbColor = TealPrimary,
                                activeTrackColor = TealPrimary
                            )
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pluralStringResource(R.plurals.minutes_count, minutesInput, minutesInput),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmallStepButton(
                                    icon = Icons.Default.Remove,
                                    contentDescription = stringResource(R.string.editor_cd_decrease),
                                    onClick = { minutesInput = (minutesInput - 1).coerceAtLeast(1) }
                                )
                                SmallStepButton(
                                    icon = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.editor_cd_increase),
                                    onClick = {
                                        minutesInput = (minutesInput + 1).coerceAtMost(CustomPracticeRepository.MAX_MINUTES)
                                    }
                                )
                            }
                        }
                        Slider(
                            value = minutesInput.toFloat(),
                            onValueChange = {
                                minutesInput = it.roundToInt().coerceIn(1, CustomPracticeRepository.MAX_MINUTES)
                            },
                            valueRange = 1f..CustomPracticeRepository.MAX_MINUTES.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = TealPrimary,
                                activeTrackColor = TealPrimary
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhaseDurationRow(
    label: String,
    accentColor: Color,
    tenths: Int,
    onTenthsChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor)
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
                text = if (tenths == 0) {
                    stringResource(R.string.editor_phase_skipped)
                } else {
                    stringResource(R.string.duration_sec_short, Formatters.formatDecimal(tenths / 10.0, 1))
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (tenths == 0) SlateLight else accentColor
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextStepChip(
                text = stringResource(R.string.editor_step_minus_1s),
                onClick = { onTenthsChange((tenths - 10).coerceAtLeast(0)) }
            )
            TextStepChip(
                text = stringResource(R.string.editor_step_minus_01s),
                onClick = { onTenthsChange((tenths - 1).coerceAtLeast(0)) }
            )
            Slider(
                value = tenths.toFloat().coerceIn(0f, 300f),
                onValueChange = { raw ->
                    onTenthsChange(raw.roundToInt().coerceIn(0, CustomPracticeRepository.MAX_PHASE_TENTHS))
                },
                valueRange = 0f..300f,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor
                )
            )
            TextStepChip(
                text = stringResource(R.string.editor_step_plus_01s),
                onClick = {
                    onTenthsChange((tenths + 1).coerceAtMost(CustomPracticeRepository.MAX_PHASE_TENTHS))
                }
            )
            TextStepChip(
                text = stringResource(R.string.editor_step_plus_1s),
                onClick = {
                    onTenthsChange((tenths + 10).coerceAtMost(CustomPracticeRepository.MAX_PHASE_TENTHS))
                }
            )
        }
    }
}

@Composable
private fun PhaseDivider() {
    Spacer(modifier = Modifier.height(10.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SlateExtraLight)
    )
    Spacer(modifier = Modifier.height(10.dp))
}

@Composable
private fun TextStepChip(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceContainerLow)
            .border(1.dp, SlateExtraLight, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = SlateDark,
            maxLines = 1
        )
    }
}

@Composable
private fun SmallStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(SurfaceContainerLow)
            .border(1.dp, SlateExtraLight, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = SlateDark,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun LengthModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) TealPrimary else SurfaceContainerLow)
            .border(1.dp, if (selected) TealPrimary else SlateExtraLight, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) SurfaceWhite else SlateDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
