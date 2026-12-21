package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.EnginePlatforms
import com.example.domain.FitmentType
import com.example.domain.ModelYearVariant
import com.example.domain.PartCatalogItem
import com.example.domain.PartCategory
import com.example.domain.PartsCatalog
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.RacingOrangeContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MotoTuneUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartsScreen(
    uiState: MotoTuneUiState,
    onSelectPlatformId: (String) -> Unit,
    onSelectModelYear: (ModelYearVariant) -> Unit,
    onApplyPart: (PartCatalogItem) -> Unit,
    onCopyPartCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val platform = uiState.simulation.platform
    val clipboard = LocalClipboardManager.current

    var selectedCategory by remember { mutableStateOf(PartCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val matchingParts = remember(platform.modelYearId, selectedCategory, searchQuery) {
        val base = PartsCatalog.partsForVariant(platform.modelYearId)
        val byCat = if (selectedCategory == PartCategory.ALL) base else base.filter { it.category == selectedCategory }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) byCat else byCat.filter { item ->
            item.name.lowercase().contains(q) ||
                item.partCode.lowercase().contains(q) ||
                item.specDetail.lowercase().contains(q) ||
                item.crossCompatibleModels.any { it.lowercase().contains(q) } ||
                item.mechanicNote.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Active Model + Year + OEM Prefix Header
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = RacingOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "เช็คอะไหล่และรหัสตรงรุ่น",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                            Text(
                                text = "${platform.name} · ${platform.yearLabel} (${platform.generationLabel})",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Surface(
                            color = RacingOrangeContainer,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, RacingOrange.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = platform.partPrefix,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = RacingOrange,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Quick Model Picker strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EnginePlatforms.ALL.forEach { p ->
                            val selected = p.id == platform.id
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectPlatformId(p.id) },
                                label = { Text(p.name, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RacingOrangeContainer,
                                    selectedLabelColor = RacingOrange,
                                    containerColor = ChassisSurfaceHigh,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ChassisOutline,
                                    selectedBorderColor = RacingOrange
                                ),
                                modifier = Modifier.testTag("parts_model_${p.id}")
                            )
                        }
                    }

                    // Inline Year Variant Selector
                    if (platform.variants.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            platform.variants.forEach { variant ->
                                val isYearSelected = variant.id == platform.modelYearId
                                FilterChip(
                                    selected = isYearSelected,
                                    onClick = { onSelectModelYear(variant) },
                                    label = {
                                        Text(
                                            text = "ปี ${variant.yearRange} · ${variant.partPrefix}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = StatusInfoBg,
                                        selectedLabelColor = TelemetryCyan,
                                        containerColor = ChassisSurfaceHigh,
                                        labelColor = TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isYearSelected,
                                        borderColor = ChassisOutline,
                                        selectedBorderColor = TelemetryCyan
                                    ),
                                    modifier = Modifier.testTag("parts_year_${variant.id}")
                                )
                            }
                        }
                    }

                    // Year Highlight Note
                    Surface(
                        color = ChassisSurfaceHigh,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = TelemetryCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "สลักลูกสูบ ${platform.pinDiameterMm}mm · ${platform.valvesCount} วาล์ว · ${platform.highlightNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // 2. Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ค้นหาชื่ออะไหล่, รหัสเช่น K1Z / K97, หรือรุ่นที่ใส่แทน...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = TextMuted
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "ล้างคำค้นหา",
                                tint = TextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RacingOrange,
                    unfocusedBorderColor = ChassisOutline,
                    focusedContainerColor = ChassisSurface,
                    unfocusedContainerColor = ChassisSurface
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("parts_search_input")
            )
        }

        // 3. Category Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PartCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RacingOrangeContainer,
                            selectedLabelColor = RacingOrange,
                            containerColor = ChassisSurface,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = ChassisOutline,
                            selectedBorderColor = RacingOrange
                        ),
                        modifier = Modifier.testTag("parts_cat_${cat.name}")
                    )
                }
            }
        }

        // Results Count
        item {
            Text(
                text = "พบอะไหล่ที่ใช้ได้ ${matchingParts.size} รายการสำหรับ ${platform.name} (${platform.yearLabel})",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
        }

        // 4. Compatible Part Cards
        if (matchingParts.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = ChassisSurface,
                    border = BorderStroke(1.dp, ChassisOutline.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "ไม่พบอะไหล่ในหมวดหรือคำค้นหานี้",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = "ลองกด \"ทั้งหมด\" หรือเปลี่ยนคำค้นหาใหม่",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        } else {
            items(matchingParts, key = { it.id }) { part ->
                PartItemCard(
                    part = part,
                    onCopyCode = {
                        clipboard.setText(AnnotatedString(part.partCode))
                        onCopyPartCode(part.partCode)
                    },
                    onApply = { onApplyPart(part) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartItemCard(
    part: PartCatalogItem,
    onCopyCode: () -> Unit,
    onApply: () -> Unit
) {
    val (fitFg, fitBg, fitIcon) = when (part.fitmentType) {
        FitmentType.DIRECT_FIT -> Triple(StatusSafe, StatusSafeBg, Icons.Rounded.CheckCircle)
        FitmentType.CROSS_MODEL -> Triple(StatusInfo, StatusInfoBg, Icons.Rounded.SwapHoriz)
        FitmentType.MINOR_MOD -> Triple(StatusWarning, StatusWarningBg, Icons.Rounded.WarningAmber)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("part_card_${part.id}"),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline.copy(alpha = 0.8f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Fitment Badge + Category
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = fitBg,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, fitFg.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = fitIcon,
                            contentDescription = null,
                            tint = fitFg,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = part.fitmentType.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = fitFg
                        )
                    }
                }
                Text(
                    text = part.brandOrType,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            // Part Name
            Text(
                text = part.name,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )

            // OEM Part Code Strip with Copy Button
            Surface(
                color = ChassisSurfaceHigh,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ChassisOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "รหัสอะไหล่ (Part Code)",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Text(
                            text = part.partCode,
                            fontFamily = MonoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = RacingOrange
                        )
                    }
                    IconButton(
                        onClick = onCopyCode,
                        modifier = Modifier.testTag("copy_part_${part.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_part_code),
                            tint = TelemetryCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Spec Detail
            Text(
                text = "สเปก: ${part.specDetail}",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )

            // Cross-compatible Models Chips
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "รุ่นที่ใช้ร่วม/ใส่แทนได้:",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    part.crossCompatibleModels.forEach { modelName ->
                        Surface(
                            color = ChassisSurfaceHigh,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, ChassisOutline.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = modelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetryCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Mechanic Warning / Note
            Text(
                text = part.mechanicNote,
                style = MaterialTheme.typography.bodySmall,
                color = if (part.mechanicNote.contains("⚠️")) StatusWarning else TextSecondary
            )

            // Optional One-Tap Apply to Tune Config
            if (part.applyToConfig != null) {
                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("apply_part_${part.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ลองใส่ในสเปกและทดสอบทันที", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
