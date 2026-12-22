package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Garage
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SavedBuildEntity
import com.example.data.TuningPreset
import com.example.domain.EnginePhysicsCalculator
import com.example.domain.EnginePlatforms
import com.example.domain.RiskItem
import com.example.domain.RiskSeverity
import com.example.ui.components.BuildCompareCard
import com.example.ui.components.BuildSheetCard
import com.example.ui.components.SafetyScoreRing
import com.example.ui.components.SeverityBadge
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MotoTuneUiState

@Composable
fun GarageScreen(
    uiState: MotoTuneUiState,
    savedBuilds: List<SavedBuildEntity>,
    presets: List<TuningPreset>,
    onApplyAutoFix: (RiskItem) -> Unit,
    onSaveBuild: (name: String, note: String) -> Unit,
    onLoadPreset: (TuningPreset) -> Unit,
    onLoadSavedBuild: (SavedBuildEntity) -> Unit,
    onDeleteSavedBuild: (Int) -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sim = uiState.simulation
    var showSaveDialog by remember { mutableStateOf(false) }

    if (showSaveDialog) {
        SaveBuildDialog(
            defaultName = "${sim.platform.name} ${String.format("%.0f", sim.config.boreMm)}mm ชัก ${String.format("%.0f", sim.config.addedStrokeMm)}",
            onDismiss = { showSaveDialog = false },
            onConfirm = { name, note ->
                onSaveBuild(name, note)
                showSaveDialog = false
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Overall Safety & Compatibility Score Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SafetyScoreRing(score = sim.safetyScore)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = RacingOrange,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "ผลวิเคราะห์ความเข้ากันได้",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = sim.compatibilityRating,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = when {
                                sim.hasCriticalRisk -> StatusCritical
                                sim.warningCount > 0 -> StatusWarning
                                else -> StatusSafe
                            }
                        )
                        Text(
                            text = "วิกฤต ${sim.criticalCount} · ระวัง ${sim.warningCount} · ปกติ ${sim.safeCount}",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { showSaveDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("open_save_dialog_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("บันทึกสเปกนี้ลงอู่", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // 1.5 Budget Estimator & Mechanic Build Sheet Export
        item {
            BuildSheetCard(
                simulation = sim,
                buildTitle = uiState.activeBuildLabel,
                onNotify = onNotify
            )
        }

        // 1.6 Side-by-Side Build Compare (A vs B)
        item {
            BuildCompareCard(
                currentSim = sim,
                savedBuilds = savedBuilds,
                presets = presets
            )
        }

        // 2. Risk & Auto-Fix Audit Header
        item {
            Text(
                text = "รายการตรวจสอบความเสี่ยง (${sim.risks.size} หัวข้อ)",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Risk Cards
        items(sim.risks, key = { it.id }) { risk ->
            RiskAuditCard(
                risk = risk,
                onApplyAutoFix = { onApplyAutoFix(risk) }
            )
        }

        // 3. Popular Thai Presets Section
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = TelemetryCyan,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "สูตรแต่งยอดนิยม (ลองโหลดเทสได้ทันที)",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }
        }

        items(presets, key = { it.id }) { preset ->
            PresetCard(preset = preset, onLoad = { onLoadPreset(preset) })
        }

        // 4. Saved Builds Garage (Room)
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Garage,
                    contentDescription = null,
                    tint = RacingOrange,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "อู่ของฉัน (${savedBuilds.size} สเปกที่บันทึก)",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }
        }

        if (savedBuilds.isEmpty()) {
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
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "ยังไม่มีสเปกที่บันทึกไว้",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = "กด \"บันทึกสเปกนี้ลงอู่\" เพื่อเก็บสูตรเครื่องยนต์ของคุณไว้เปรียบเทียบ",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        } else {
            items(savedBuilds, key = { it.id }) { build ->
                SavedBuildCard(
                    build = build,
                    onLoad = { onLoadSavedBuild(build) },
                    onDelete = { onDeleteSavedBuild(build.id) }
                )
            }
        }
    }
}

@Composable
private fun RiskAuditCard(
    risk: RiskItem,
    onApplyAutoFix: () -> Unit
) {
    val borderColor = when (risk.severity) {
        RiskSeverity.CRITICAL -> StatusCritical.copy(alpha = 0.65f)
        RiskSeverity.WARNING -> StatusWarning.copy(alpha = 0.50f)
        RiskSeverity.INFO -> TelemetryCyan.copy(alpha = 0.35f)
        RiskSeverity.SAFE -> ChassisOutline.copy(alpha = 0.5f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("risk_card_${risk.id}"),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SeverityBadge(severity = risk.severity)
                Text(
                    text = risk.metricValue,
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary
                )
            }
            Text(
                text = risk.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = risk.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Text(
                text = "แนะนำ: ${risk.recommendation}",
                style = MaterialTheme.typography.bodySmall,
                color = TelemetryCyan
            )
            if (risk.autoFix != null) {
                OutlinedButton(
                    onClick = onApplyAutoFix,
                    border = BorderStroke(1.dp, RacingOrange),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .testTag("autofix_${risk.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = stringResource(R.string.cd_apply_autofix),
                        tint = RacingOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = risk.autoFix.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = RacingOrange
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetCard(preset: TuningPreset, onLoad: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preset_${preset.id}"),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Surface(
                    color = ChassisSurfaceHigh,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = preset.tag,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TelemetryCyan,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = preset.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Button(
                onClick = onLoad,
                colors = ButtonDefaults.buttonColors(containerColor = ChassisSurfaceHigh),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = RacingOrange,
                    modifier = Modifier.size(18.dp)
                )
                Text("โหลด", style = MaterialTheme.typography.labelLarge, color = RacingOrange)
            }
        }
    }
}

@Composable
private fun SavedBuildCard(
    build: SavedBuildEntity,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    val platform = EnginePlatforms.resolve(build.platformId, build.modelYearId)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_build_${build.id}"),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = build.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "${platform.name} (${platform.yearLabel}) · ${EnginePhysicsCalculator.format1(build.displacementCc)}cc · ${EnginePhysicsCalculator.format1(build.peakHp)} HP",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = RacingOrange
                )
                if (build.note.isNotBlank()) {
                    Text(
                        text = build.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            IconButton(
                onClick = onLoad,
                modifier = Modifier.testTag("load_saved_${build.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "โหลดสเปก",
                    tint = TelemetryCyan
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_saved_${build.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_build),
                    tint = StatusCritical
                )
            }
        }
    }
}

@Composable
private fun SaveBuildDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, note: String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChassisSurface,
        title = {
            Text(
                text = "บันทึกสเปกเครื่องยนต์",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ชื่อสเปก") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RacingOrange,
                        unfocusedBorderColor = ChassisOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_name_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("หมายเหตุช่าง (ไม่บังคับ)") },
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RacingOrange,
                        unfocusedBorderColor = ChassisOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, note) },
                colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                modifier = Modifier.testTag("confirm_save_button")
            ) {
                Text("บันทึก")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ยกเลิก", color = TextSecondary)
            }
        }
    )
}
