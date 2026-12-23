package com.silentbreath.app.ui.components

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.silentbreath.app.model.VisualColorTheme
import com.silentbreath.app.model.VisualSettings
import com.silentbreath.app.model.VisualStyle
import com.silentbreath.app.ui.theme.BackgroundSerene
import com.silentbreath.app.ui.theme.SlateDark
import com.silentbreath.app.ui.theme.SlateExtraLight
import com.silentbreath.app.ui.theme.SlateMedium
import com.silentbreath.app.ui.theme.SurfaceWhite
import com.silentbreath.app.ui.theme.TealPrimary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VisualPaletteBottomSheet(
    sheetState: SheetState,
    settings: VisualSettings,
    onSelectStyle: (VisualStyle) -> Unit,
    onSelectTheme: (VisualColorTheme) -> Unit,
    onToggleCycleGraph: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BackgroundSerene
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.visual_title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = SlateDark
            )
            Text(
                text = stringResource(R.string.visual_subtitle),
                fontSize = 12.sp,
                color = SlateMedium
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Style Picker Cards
            Text(
                text = "Стиль отображения",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SlateDark
            )
            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VisualStyle.entries.forEach { style ->
                    val isSelected = settings.selectedStyle == style
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectStyle(style) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) TealPrimary.copy(alpha = 0.1f) else SurfaceWhite
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) TealPrimary else SlateExtraLight
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(style.titleResId),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) TealPrimary else SlateDark
                                )
                                Text(
                                    text = stringResource(style.descResId),
                                    fontSize = 11.sp,
                                    color = SlateMedium
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = TealPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Color Themes
            Text(
                text = "Цветовая гамма",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SlateDark
            )
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VisualColorTheme.entries.forEach { theme ->
                    val isSelected = settings.colorTheme == theme
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) TealPrimary.copy(alpha = 0.12f) else SurfaceWhite)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) TealPrimary else SlateExtraLight,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectTheme(theme) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(theme.inhaleColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(theme.titleResId),
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = SlateDark
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Show Cycle Graph Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.visual_show_cycle_graph),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlateDark
                    )
                    Text(
                        text = stringResource(R.string.visual_show_cycle_graph_hint),
                        fontSize = 11.sp,
                        color = SlateMedium
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = settings.showCycleGraph,
                    onCheckedChange = onToggleCycleGraph,
                    colors = SwitchDefaults.colors(checkedTrackColor = TealPrimary)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
