package com.silentbreath.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silentbreath.app.R
import com.silentbreath.app.model.PracticeCategory
import com.silentbreath.app.model.PracticeItem
import com.silentbreath.app.ui.SilentBreathViewModel
import com.silentbreath.app.ui.components.AppBottomNavBar
import com.silentbreath.app.ui.components.AppNavTab
import com.silentbreath.app.ui.theme.AmberContainer
import com.silentbreath.app.ui.theme.AmberSecondary
import com.silentbreath.app.ui.theme.BackgroundSerene
import com.silentbreath.app.ui.theme.SlateDark
import com.silentbreath.app.ui.theme.SlateExtraLight
import com.silentbreath.app.ui.theme.SlateLight
import com.silentbreath.app.ui.theme.SlateMedium
import com.silentbreath.app.ui.theme.SurfaceContainerLow
import com.silentbreath.app.ui.theme.SurfaceWhite
import com.silentbreath.app.ui.theme.TealDark
import com.silentbreath.app.ui.theme.TealFixedDim
import com.silentbreath.app.ui.theme.TealLight
import com.silentbreath.app.ui.theme.TealPrimary
import com.silentbreath.app.util.Formatters
import kotlinx.coroutines.launch

import androidx.compose.material.icons.filled.Palette

@Composable
fun LibraryScreen(
    viewModel: SilentBreathViewModel,
    onNavigateToBuilder: () -> Unit,
    onNavigateToRoutines: () -> Unit,
    onNavigateToStats: () -> Unit,
    onNavigateToSoundMixer: () -> Unit,
    onNavigateToVisuals: () -> Unit = {},
    onNavigateToCreatePractice: () -> Unit,
    onNavigateToEditPractice: (String) -> Unit,
    onNavigateToDuplicatePractice: (String) -> Unit
) {
    val context = LocalContext.current
    val allPractices by viewModel.allPractices.collectAsState()
    val selectedIds by viewModel.selectedPracticeIds.collectAsState()
    val builderChain by viewModel.builderChain.collectAsState()
    val soundCacheState by viewModel.soundCacheState.collectAsState()
    var selectedCategory by remember { mutableStateOf(PracticeCategory.ALL) }
    val categories = PracticeCategory.entries

    var practiceToDelete by remember { mutableStateOf<PracticeItem?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val importSuccessMsg = stringResource(R.string.editor_import_success)
    val importErrorMsg = stringResource(R.string.editor_import_error)

    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                viewModel.importPracticeJson(content) { res ->
                    res.onSuccess {
                        selectedCategory = PracticeCategory.MY_PRACTICES
                        showImportDialog = false
                        importJsonText = ""
                        importError = null
                        scope.launch { snackbarHostState.showSnackbar(importSuccessMsg) }
                    }.onFailure {
                        importError = importErrorMsg
                    }
                }
            } else {
                importError = importErrorMsg
            }
        }
    }

    val displayedPractices = when (selectedCategory) {
        PracticeCategory.ALL -> allPractices
        PracticeCategory.MY_PRACTICES -> allPractices.filter { it.isCustom }
        else -> allPractices.filter { it.category == selectedCategory }
    }

    val selectedPractices = allPractices.filter { it.id in selectedIds }
    val totalMinutes = selectedPractices.sumOf { it.durationMinutes }

    if (practiceToDelete != null) {
        val target = practiceToDelete!!
        AlertDialog(
            onDismissRequest = { practiceToDelete = null },
            title = { Text(stringResource(R.string.library_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.library_delete_confirm,
                        target.resolveTitle(context)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomPractice(target.id)
                        practiceToDelete = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_remove),
                        color = Color(0xFFC62828),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { practiceToDelete = null }) {
                    Text(stringResource(R.string.action_cancel), color = SlateMedium)
                }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = {
                showImportDialog = false
                importError = null
            },
            title = { Text(stringResource(R.string.editor_import_json)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = importJsonText,
                        onValueChange = {
                            importJsonText = it
                            importError = null
                        },
                        label = { Text(stringResource(R.string.editor_import_hint)) },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (importError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = importError.orEmpty(),
                            color = Color(0xFFC62828),
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { fileImportLauncher.launch("*/*") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.editor_import_pick_file))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.importPracticeJson(importJsonText) { res ->
                            res.onSuccess {
                                selectedCategory = PracticeCategory.MY_PRACTICES
                                showImportDialog = false
                                importJsonText = ""
                                importError = null
                                scope.launch { snackbarHostState.showSnackbar(importSuccessMsg) }
                            }.onFailure {
                                importError = importErrorMsg
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.editor_import_confirm), color = TealPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showImportDialog = false
                        importError = null
                    }
                ) {
                    Text(stringResource(R.string.action_cancel), color = SlateMedium)
                }
            }
        )
    }

    Scaffold(
        containerColor = BackgroundSerene,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AppBottomNavBar(
                currentTab = AppNavTab.PRACTICES,
                onTabSelected = { tab ->
                    when (tab) {
                        AppNavTab.PRACTICES -> {}
                        AppNavTab.BUILDER -> onNavigateToBuilder()
                        AppNavTab.ROUTINES -> onNavigateToRoutines()
                        AppNavTab.INSIGHTS -> onNavigateToStats()
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 124.dp)
            ) {
                // Top App Bar
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(TealLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Air,
                                    contentDescription = null,
                                    tint = TealPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.library_brand_subtitle),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TealPrimary,
                                    letterSpacing = 0.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.library_title),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onNavigateToCreatePractice) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.library_create_practice),
                                    tint = TealPrimary
                                )
                            }
                            IconButton(onClick = { showImportDialog = true }) {
                                Icon(
                                    imageVector = Icons.Default.FileDownload,
                                    contentDescription = stringResource(R.string.editor_import_json),
                                    tint = SlateMedium
                                )
                            }
                            IconButton(onClick = onNavigateToSoundMixer) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = stringResource(R.string.cd_sound_mixer),
                                    tint = TealPrimary
                                )
                            }
                            IconButton(onClick = onNavigateToVisuals) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = stringResource(R.string.visual_title),
                                    tint = TealPrimary
                                )
                            }
                            IconButton(onClick = onNavigateToStats) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = stringResource(R.string.cd_profile),
                                    tint = SlateMedium
                                )
                            }
                        }
                    }
                }

                // Subtle sound cache generation progress indicator on first launch
                if (soundCacheState.isGenerating) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            border = BorderStroke(1.dp, SlateExtraLight)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.sound_cache_preparing,
                                        Formatters.formatInt(soundCacheState.completedCount),
                                        Formatters.formatInt(soundCacheState.totalCount)
                                    ),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TealDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { soundCacheState.progress },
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

                // Search Bar
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(SurfaceWhite)
                            .border(1.dp, SlateExtraLight, RoundedCornerShape(24.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = SlateLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.library_search_hint),
                            color = SlateLight,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.cd_filter),
                            tint = SlateMedium,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onNavigateToSoundMixer() }
                        )
                    }
                }

                // Flow Builder Active Banner
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = TealLight)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Dataset,
                                        contentDescription = null,
                                        tint = TealPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.library_banner_title),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TealDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.library_banner_subtitle),
                                    fontSize = 12.sp,
                                    color = TealDark.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfaceWhite)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = TealPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.library_multi_select),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TealPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Horizontal Category Chips
                item {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categories) { category ->
                            val isSelected = category == selectedCategory
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isSelected) TealPrimary else SurfaceWhite)
                                    .border(
                                        1.dp,
                                        if (isSelected) TealPrimary else SlateExtraLight,
                                        RoundedCornerShape(20.dp)
                                    )
                                    .clickable { selectedCategory = category }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(category.labelResId),
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) SurfaceWhite else SlateMedium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (selectedCategory == PracticeCategory.MY_PRACTICES && displayedPractices.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            border = BorderStroke(1.dp, SlateExtraLight)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(R.string.library_my_empty_title),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateDark,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.library_my_empty_subtitle),
                                    fontSize = 13.sp,
                                    color = SlateMedium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onNavigateToCreatePractice,
                                        colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.library_create_practice))
                                    }
                                    OutlinedButton(
                                        onClick = { showImportDialog = true },
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Text(stringResource(R.string.editor_import_json), color = SlateDark)
                                    }
                                }
                            }
                        }
                    }
                }

                // Practice Cards
                items(displayedPractices, key = { it.id }) { practice ->
                    val isSelected = practice.id in selectedIds
                    val instanceCount = builderChain.count { it.id == practice.id }
                    PracticeCard(
                        practice = practice,
                        isSelected = isSelected,
                        instanceCount = instanceCount,
                        onAddInstance = { viewModel.addPracticeInstanceToChain(practice.id) },
                        onRemoveInstance = { viewModel.removePracticeInstanceFromChain(practice.id) },
                        onToggle = { viewModel.togglePracticeSelection(practice.id) },
                        onEdit = if (practice.isCustom) {
                            { onNavigateToEditPractice(practice.id) }
                        } else null,
                        onDuplicate = { onNavigateToDuplicatePractice(practice.id) },
                        onDelete = if (practice.isCustom) {
                            { practiceToDelete = practice }
                        } else null,
                        onExport = {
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
                    )
                }
            }

            // Floating Bottom Summary Bar
            if (selectedIds.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .fillMaxWidth()
                        .shadow(16.dp, RoundedCornerShape(32.dp)),
                    shape = RoundedCornerShape(32.dp),
                    color = SurfaceWhite.copy(alpha = 0.98f),
                    border = BorderStroke(1.dp, SlateExtraLight)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                selectedPractices.take(3).forEachIndexed { index, p ->
                                    val bg = when (index) {
                                        0 -> TealPrimary
                                        1 -> AmberSecondary
                                        else -> TealFixedDim
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(bg)
                                            .border(2.dp, SurfaceWhite, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = Formatters.formatInt(p.number),
                                            color = SurfaceWhite,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pluralStringResource(R.plurals.selected_count, selectedIds.size, selectedIds.size),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = SlateDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(
                                        R.string.duration_total_flow,
                                        Formatters.formatInt(totalMinutes)
                                    ),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TealPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { viewModel.clearSelection() },
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, SlateExtraLight),
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    color = SlateMedium,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Button(
                                onClick = onNavigateToBuilder,
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.library_chain_button,
                                        Formatters.formatInt(selectedIds.size)
                                    ),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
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
fun PracticeCard(
    practice: PracticeItem,
    isSelected: Boolean,
    instanceCount: Int = 0,
    onAddInstance: () -> Unit = {},
    onRemoveInstance: () -> Unit = {},
    onToggle: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onDuplicate: () -> Unit = {},
    onDelete: (() -> Unit)? = null,
    onExport: () -> Unit = {}
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    val title = practice.resolveTitle(context)
    val subtitle = practice.resolveSubtitle(context)
    val description = practice.resolveDescription(context)
    val tag = practice.resolveTag(context)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clickable { onToggle() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(
            if (isSelected) 1.5.dp else 1.dp,
            if (isSelected) TealPrimary else SlateExtraLight
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) TealPrimary else SurfaceContainerLow),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = Formatters.formatInt(practice.number),
                            color = if (isSelected) SurfaceWhite else SlateMedium,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AmberContainer.copy(alpha = 0.35f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = tag,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AmberSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (practice.isCustom) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(TealLight)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.cat_my_practices),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TealDark,
                                maxLines = 1
                            )
                        }
                    }

                    if (instanceCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(TealPrimary)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.library_count_badge, instanceCount),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SurfaceWhite
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.action_options),
                                tint = SlateMedium,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            if (onEdit != null) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    text = { Text(stringResource(R.string.action_edit)) },
                                    onClick = {
                                        menuExpanded = false
                                        onEdit()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                text = { Text(stringResource(R.string.action_duplicate)) },
                                onClick = {
                                    menuExpanded = false
                                    onDuplicate()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                text = { Text(stringResource(R.string.editor_export_json)) },
                                onClick = {
                                    menuExpanded = false
                                    onExport()
                                }
                            )
                            if (onDelete != null) {
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            tint = Color(0xFFC62828)
                                        )
                                    },
                                    text = {
                                        Text(
                                            stringResource(R.string.action_remove),
                                            color = Color(0xFFC62828)
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) TealPrimary else Color.Transparent)
                            .border(
                                1.5.dp,
                                if (isSelected) TealPrimary else SlateLight,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.cd_selected),
                                tint = SurfaceWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = SlateDark
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TealPrimary
            )
            if (description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = description,
                    fontSize = 13.sp,
                    color = SlateMedium,
                    lineHeight = 18.sp
                )
            }

            if (instanceCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onAddInstance,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 32.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.library_add_again),
                            fontSize = 11.sp,
                            color = TealPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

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
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = SlateLight,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(
                            R.string.duration_min_short,
                            Formatters.formatInt(practice.durationMinutes)
                        ),
                        fontSize = 12.sp,
                        color = SlateMedium,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.label_level_dot, stringResource(practice.levelResId)),
                        fontSize = 12.sp,
                        color = SlateMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = pluralStringResource(R.plurals.cycles_count, practice.cycles, practice.cycles),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TealDark,
                    maxLines = 1
                )
            }
        }
    }
}
