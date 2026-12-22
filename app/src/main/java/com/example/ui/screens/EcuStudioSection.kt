package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.EcuCalibration
import com.example.domain.EcuLoadStrategy
import com.example.domain.EcuMapEngine
import com.example.domain.EcuMapType
import com.example.domain.RevLimitCutMode
import com.example.ui.components.EcuHeatmapGrid
import com.example.ui.components.OptionChipRow
import com.example.ui.components.TuningSliderRow
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.RacingOrangeContainer
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusCriticalBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MotoTuneUiState

@Composable
fun EcuStudioSection(
    uiState: MotoTuneUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectLoadStrategy: (EcuLoadStrategy) -> Unit,
    onUpdateCell: (EcuMapType, Int, Int, Float) -> Unit,
    onToggleCellLock: (EcuMapType, Int, Int) -> Unit,
    onClearAllLocks: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAutoTune: () -> Unit,
    onSmoothMap: (EcuMapType) -> Unit,
    onTrimMap: (EcuMapType, Float) -> Unit,
    onResetMap: () -> Unit,
    onUpdateCalibration: ((EcuCalibration) -> EcuCalibration) -> Unit,
    onSaveCsv: (EcuMapType) -> Unit,
    onImportCsv: (EcuMapType) -> Unit,
    onShareCsv: (EcuMapType) -> Unit,
    onGoToDyno: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ecu = uiState.ecuCalibration
    val baseEcu = uiState.ecuBaseline
    val sim = uiState.simulation
    val impact = sim.ecuImpact

    var activeMapType by remember { mutableStateOf(EcuMapType.FUEL_VE) }
    var showDiff by remember { mutableStateOf(false) }
    var selectedRow by remember { mutableIntStateOf(ecu.loadAxis.lastIndex.coerceAtLeast(0)) }
    var selectedCol by remember { mutableIntStateOf((ecu.rpmAxis.size * 2 / 3).coerceAtMost(ecu.rpmAxis.lastIndex)) }

    val safeRow = selectedRow.coerceIn(0, ecu.loadAxis.lastIndex.coerceAtLeast(0))
    val safeCol = selectedCol.coerceIn(0, ecu.rpmAxis.lastIndex.coerceAtLeast(0))

    val currentGrid = when (activeMapType) {
        EcuMapType.FUEL_VE -> ecu.fuelVeMap
        EcuMapType.IGNITION_BTDC -> ecu.ignitionMap
        EcuMapType.TARGET_AFR -> ecu.targetAfrMap
    }
    val baselineGrid = when (activeMapType) {
        EcuMapType.FUEL_VE -> baseEcu.fuelVeMap
        EcuMapType.IGNITION_BTDC -> baseEcu.ignitionMap
        EcuMapType.TARGET_AFR -> baseEcu.targetAfrMap
    }
    val diffGrid = remember(currentGrid, baselineGrid) {
        EcuMapEngine.diffGrid(currentGrid, baselineGrid)
    }
    val selectedLocked = EcuMapEngine.cellLockKey(activeMapType, safeRow, safeCol) in uiState.ecuLockedCells
    val selectedValue = currentGrid.getOrNull(safeRow)?.getOrNull(safeCol) ?: 0f
    val replayRpm = uiState.liveDiagnostic.replayFrames.getOrNull(uiState.liveDiagnostic.replayIndex)?.rpm
    val traceRpm = replayRpm
        ?: uiState.liveDiagnostic.telemetry.rpm
        ?: uiState.dynoState.sweepRpm
        ?: sim.peakHpRpm
    val activeTraceCol = EcuMapEngine.findCellForRpm(ecu.rpmAxis, traceRpm)

    val statusColor = when {
        impact == null || !impact.active -> TextMuted
        impact.isKnockRisk -> StatusCritical
        impact.isLeanRisk -> StatusWarning
        impact.isOverRich -> TelemetryCyan
        else -> StatusSafe
    }
    val statusBg = when {
        impact == null || !impact.active -> ChassisSurfaceHigh
        impact.isKnockRisk -> StatusCriticalBg
        impact.isLeanRisk -> StatusWarningBg
        impact.isOverRich -> ChassisSurfaceHigh
        else -> StatusSafeBg
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. ECU Studio Master Switch & Status Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, if (ecu.enabled) RacingOrange.copy(alpha = 0.7f) else ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RacingOrangeContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = RacingOrange
                            )
                        }
                        Column {
                            Text(
                                text = "ECU Studio (กล่องจูนจำลองระดับโปร)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "${sim.platform.name} · ${sim.platform.yearLabel} · รอบตัด ${uiState.config.rpmLimiter} RPM",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = ecu.enabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.testTag("ecu_master_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = RacingOrange
                        )
                    )
                }

                // Impact summary banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = statusBg,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = impact?.statusLabel ?: "ปิดใช้งานตารางจูน",
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColor
                        )
                        Text(
                            text = impact?.summaryNote ?: "เปิดสวิตช์เพื่อเชื่อมตารางเข้ากับกราฟไดโนและความเสี่ยง",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (impact != null && impact.active) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MiniEcuStat("WOT VE", "${String.format("%.1f", impact.avgWotVePct)}%", TelemetryCyan)
                                MiniEcuStat("ไฟ BTDC", "${String.format("%.1f", impact.avgWotTimingDeg)}°", RacingOrange)
                                MiniEcuStat("AFR เป้า", "${String.format("%.1f", impact.avgWotTargetAfr)}:1", StatusSafe)
                                MiniEcuStat(
                                    "เผื่อเขก",
                                    "${if (impact.knockMarginDeg >= 0) "+" else ""}${String.format("%.1f", impact.knockMarginDeg)}°",
                                    if (impact.knockMarginDeg < 0) StatusCritical else StatusSafe
                                )
                            }
                        }
                    }
                }

                OptionChipRow(
                    label = "รูปแบบคำนวณโหลด (Load Strategy)",
                    options = EcuLoadStrategy.entries,
                    selected = ecu.loadStrategy,
                    labelOf = { it.shortLabel },
                    onSelect = onSelectLoadStrategy,
                    testTagPrefix = "ecu_load_"
                )
                Text(
                    text = ecu.loadStrategy.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        // 2. Map Selector Tabs (Fuel VE / Ignition BTDC / Target AFR)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EcuMapType.entries.forEach { type ->
                val selected = activeMapType == type
                Surface(
                    onClick = { activeMapType = type },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ecu_map_tab_${type.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) RacingOrangeContainer else ChassisSurface,
                    border = BorderStroke(1.dp, if (selected) RacingOrange else ChassisOutline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = type.shortLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) RacingOrange else TextSecondary
                        )
                    }
                }
            }
        }

        // 2.5 Quick Safety Bar: Undo / Redo / Diff View / Locked count
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onUndo,
                enabled = uiState.ecuUndoCount > 0,
                modifier = Modifier.height(48.dp).testTag("ecu_undo_btn")
            ) {
                Icon(Icons.Rounded.Undo, contentDescription = "ย้อนกลับ", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("ย้อน (${uiState.ecuUndoCount})")
            }
            OutlinedButton(
                onClick = onRedo,
                enabled = uiState.ecuRedoCount > 0,
                modifier = Modifier.height(48.dp).testTag("ecu_redo_btn")
            ) {
                Icon(Icons.Rounded.Redo, contentDescription = "ทำซ้ำ", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("ทำซ้ำ (${uiState.ecuRedoCount})")
            }
            Surface(
                onClick = { showDiff = !showDiff },
                modifier = Modifier.height(48.dp).testTag("ecu_diff_toggle"),
                shape = RoundedCornerShape(12.dp),
                color = if (showDiff) TelemetryCyan.copy(alpha = 0.2f) else ChassisSurface,
                border = BorderStroke(1.dp, if (showDiff) TelemetryCyan else ChassisOutline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.CompareArrows,
                        contentDescription = null,
                        tint = if (showDiff) TelemetryCyan else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (showDiff) "Diff เปิดอยู่" else "เทียบเดิม (±)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (showDiff) TelemetryCyan else TextSecondary
                    )
                }
            }
            if (uiState.ecuLockedCells.isNotEmpty()) {
                OutlinedButton(
                    onClick = onClearAllLocks,
                    modifier = Modifier.height(48.dp).testTag("ecu_unlock_all_btn")
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusWarning)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ปลดล็อก (${uiState.ecuLockedCells.size})")
                }
            }
        }

        // 3. Interactive 10x8 Heatmap Grid
        EcuHeatmapGrid(
            mapType = activeMapType,
            axisUnit = ecu.loadStrategy.axisUnit,
            loadAxis = ecu.loadAxis,
            rpmAxis = ecu.rpmAxis,
            grid = currentGrid,
            diffGrid = diffGrid,
            showDiff = showDiff,
            lockedCells = uiState.ecuLockedCells,
            selectedRow = safeRow,
            selectedCol = safeCol,
            activeTraceCol = activeTraceCol,
            onSelectCell = { r, c ->
                selectedRow = r
                selectedCol = c
            }
        )

        // 4. Selected Cell Precision Editor + Cell Lock
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, if (selectedLocked) StatusWarning else ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ช่องที่เลือก: ${ecu.loadAxis[safeRow]}${ecu.loadStrategy.axisUnit} · ${ecu.rpmAxis[safeCol]} RPM",
                            style = MaterialTheme.typography.labelLarge,
                            color = TelemetryCyan
                        )
                        Text(
                            text = when {
                                replayRpm != null -> "เส้นสีฟ้า = รอบจากไฟล์ Log Replay ($replayRpm RPM)"
                                uiState.liveDiagnostic.telemetry.rpm != null -> "เส้นสีฟ้า = รอบเครื่องจริง ($traceRpm RPM)"
                                else -> "เส้นสีฟ้า = รอบพีคแรงม้า ($traceRpm RPM)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { onToggleCellLock(activeMapType, safeRow, safeCol) },
                            modifier = Modifier
                                .background(if (selectedLocked) StatusWarningBg else ChassisSurfaceHigh, RoundedCornerShape(10.dp))
                                .testTag("ecu_cell_lock_btn")
                        ) {
                            Icon(
                                imageVector = if (selectedLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (selectedLocked) "ปลดล็อกช่องนี้" else "ล็อกช่องนี้กันโดนแก้ทับ",
                                tint = if (selectedLocked) StatusWarning else TextSecondary
                            )
                        }
                        Text(
                            text = "${String.format("%.1f", selectedValue)}${activeMapType.unit}",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = if (selectedLocked) StatusWarning else RacingOrange
                        )
                    }
                }

                if (selectedLocked) {
                    Text(
                        text = "ช่องนี้ถูกล็อกไว้ — ป้องกัน Auto-Tune / เกลี่ยเนียน / ปรับทั้งตาราง และสไลเดอร์",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            onUpdateCell(
                                activeMapType,
                                safeRow,
                                safeCol,
                                selectedValue - activeMapType.stepFine
                            )
                        },
                        enabled = !selectedLocked,
                        modifier = Modifier
                            .background(ChassisSurfaceHigh, RoundedCornerShape(10.dp))
                            .testTag("ecu_cell_minus")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "ลดค่าช่องที่เลือก", tint = if (selectedLocked) TextMuted else TextPrimary)
                    }

                    Slider(
                        value = selectedValue.coerceIn(activeMapType.minValue, activeMapType.maxValue),
                        onValueChange = { onUpdateCell(activeMapType, safeRow, safeCol, it) },
                        enabled = !selectedLocked,
                        valueRange = activeMapType.minValue..activeMapType.maxValue,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ecu_cell_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = RacingOrange,
                            activeTrackColor = RacingOrange,
                            inactiveTrackColor = ChassisOutline
                        )
                    )

                    IconButton(
                        onClick = {
                            onUpdateCell(
                                activeMapType,
                                safeRow,
                                safeCol,
                                selectedValue + activeMapType.stepFine
                            )
                        },
                        enabled = !selectedLocked,
                        modifier = Modifier
                            .background(ChassisSurfaceHigh, RoundedCornerShape(10.dp))
                            .testTag("ecu_cell_plus")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "เพิ่มค่าช่องที่เลือก", tint = if (selectedLocked) TextMuted else TextPrimary)
                    }
                }
            }
        }

        // 5. Pro Toolbar: Auto-Tune / Smooth / Trim / Reset / CSV Export
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "เครื่องมือจูนอัตโนมัติ & ส่งออกไฟล์",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAutoTune,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ecu_autotune_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = RacingOrange)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (ecu.autoTuneIterations > 0) "Auto-Tune (${ecu.autoTuneIterations})" else "Auto-Tune AFR",
                            maxLines = 1
                        )
                    }
                    FilledTonalButton(
                        onClick = { onSmoothMap(activeMapType) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ecu_smooth_btn")
                    ) {
                        Icon(Icons.Rounded.BlurOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("เกลี่ยเนียน 3×3", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val trimLabel = if (activeMapType == EcuMapType.FUEL_VE) "2%" else if (activeMapType == EcuMapType.IGNITION_BTDC) "1°" else "0.2"
                    val trimDelta = if (activeMapType == EcuMapType.FUEL_VE) 2f else if (activeMapType == EcuMapType.IGNITION_BTDC) 1f else 0.2f
                    OutlinedButton(
                        onClick = { onTrimMap(activeMapType, -trimDelta) },
                        modifier = Modifier.height(48.dp).testTag("ecu_trim_down")
                    ) { Text("ลดทั้งตาราง -$trimLabel") }
                    OutlinedButton(
                        onClick = { onTrimMap(activeMapType, trimDelta) },
                        modifier = Modifier.height(48.dp).testTag("ecu_trim_up")
                    ) { Text("เพิ่มทั้งตาราง +$trimLabel") }
                    OutlinedButton(
                        onClick = onResetMap,
                        modifier = Modifier.height(48.dp).testTag("ecu_reset_btn")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("รีเซ็ตแมป")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onImportCsv(activeMapType) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ecu_import_csv_btn")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("นำเข้า CSV", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onSaveCsv(activeMapType) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ecu_save_csv_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("บันทึก", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onShareCsv(activeMapType) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ecu_share_csv_btn")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("แชร์ CSV", maxLines = 1)
                    }
                    Button(
                        onClick = onGoToDyno,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ecu_goto_dyno_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan, contentColor = ObsidianBg)
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("เทสไดโน", maxLines = 1)
                    }
                }
            }
        }

        // 6. Injector Dead Time & Racing Features Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ตั้งค่าหัวฉีด & โหมดเรซซิ่ง",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )

                OptionChipRow(
                    label = "โหมดตัดรอบ (Rev Cut Mode)",
                    options = RevLimitCutMode.entries,
                    selected = ecu.cutMode,
                    labelOf = { it.shortLabel },
                    onSelect = { mode -> onUpdateCalibration { it.copy(enabled = true, cutMode = mode) } },
                    testTagPrefix = "ecu_cut_"
                )
                Text(
                    text = ecu.cutMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )

                TuningSliderRow(
                    label = "Injector Dead Time (@14.0V)",
                    valueText = "${String.format("%.2f", ecu.injectorDeadTimeMs)} ms",
                    value = ecu.injectorDeadTimeMs,
                    range = 0.45f..1.65f,
                    step = 0.05f,
                    helperText = "ชดเชยเวลาหน่วงหัวฉีดตามแรงดันแบตเตอรี่ กันน้ำมันบางตอนไฟตก",
                    onValueChange = { v -> onUpdateCalibration { it.copy(injectorDeadTimeMs = v) } },
                    testTag = "ecu_deadtime_slider"
                )

                // Dead-time vs voltage curve badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val curve = EcuMapEngine.voltageDeadTimeCurve(ecu.injectorDeadTimeMs)
                    curve.forEach { pt ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ChassisSurfaceHigh)
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${pt.voltage.toInt()}V",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = TelemetryCyan
                            )
                            Text(
                                text = String.format("%.2f", pt.deadTimeMs),
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    }
                }

                TuningSliderRow(
                    label = "ชดเชยน้ำ/เครื่องเย็น (ECT Warm-up)",
                    valueText = "+${String.format("%.1f", ecu.ectEnrichPct)}%",
                    value = ecu.ectEnrichPct,
                    range = 0f..25f,
                    step = 0.5f,
                    onValueChange = { v -> onUpdateCalibration { it.copy(ectEnrichPct = v) } },
                    testTag = "ecu_ect_slider"
                )

                TuningSliderRow(
                    label = "ชดเชยอุณหภูมิอากาศไอดี (IAT Trim)",
                    valueText = "${if (ecu.iatTrimPct >= 0) "+" else ""}${String.format("%.1f", ecu.iatTrimPct)}%",
                    value = ecu.iatTrimPct,
                    range = -10f..10f,
                    step = 0.5f,
                    onValueChange = { v -> onUpdateCalibration { it.copy(iatTrimPct = v) } },
                    testTag = "ecu_iat_slider"
                )

                // Launch control toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Launch Control (ล็อกรอบออกตัว)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text("ตัดรอบต่ำไว้สำหรับออกตัวแดร็ก", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    Switch(
                        checked = ecu.launchControlEnabled,
                        onCheckedChange = { on -> onUpdateCalibration { it.copy(launchControlEnabled = on) } },
                        modifier = Modifier.testTag("ecu_launch_switch")
                    )
                }
                if (ecu.launchControlEnabled) {
                    TuningSliderRow(
                        label = "รอบออกตัว (Launch RPM)",
                        valueText = "${ecu.launchControlRpm} RPM",
                        value = ecu.launchControlRpm.toFloat(),
                        range = 3500f..9000f,
                        step = 100f,
                        onValueChange = { v -> onUpdateCalibration { it.copy(launchControlRpm = ((v / 100f).toInt() * 100)) } },
                        testTag = "ecu_launch_rpm_slider"
                    )
                }

                // Quick shift toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Quick Shift (ตัดไฟเปลี่ยนเกียร์)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text("ตัดจังหวะสั้นๆ ไม่ต้องกำคลัตช์ตอนสับเกียร์", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    Switch(
                        checked = ecu.quickShiftEnabled,
                        onCheckedChange = { on -> onUpdateCalibration { it.copy(quickShiftEnabled = on) } },
                        modifier = Modifier.testTag("ecu_qs_switch")
                    )
                }
                if (ecu.quickShiftEnabled) {
                    TuningSliderRow(
                        label = "เวลาตัดไฟ (Cut Time)",
                        valueText = "${ecu.quickShiftCutMs} ms",
                        value = ecu.quickShiftCutMs.toFloat(),
                        range = 35f..120f,
                        step = 5f,
                        onValueChange = { v -> onUpdateCalibration { it.copy(quickShiftCutMs = v.toInt()) } },
                        testTag = "ecu_qs_ms_slider"
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniEcuStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = color
        )
    }
}
