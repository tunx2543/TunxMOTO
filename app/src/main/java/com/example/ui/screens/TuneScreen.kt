package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.CamProfile
import com.example.domain.ClutchType
import com.example.domain.CoolingType
import com.example.domain.EcuType
import com.example.domain.EngineConfig
import com.example.domain.EnginePhysicsCalculator
import com.example.domain.ExhaustType
import com.example.domain.FuelType
import com.example.domain.ModelYearVariant
import com.example.domain.PartCatalogItem
import com.example.domain.PistonType
import com.example.domain.PortingLevel
import com.example.domain.RodType
import com.example.domain.ValveSpringType
import com.example.ui.components.CollapsibleTuningCard
import com.example.ui.components.EngineCutawayCanvas
import com.example.ui.components.OptionChipRow
import com.example.ui.components.SegmentedSubTabBar
import com.example.ui.components.TelemetryStatChip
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
import com.example.ui.viewmodel.TuneSubTab
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Clean unified Tune / Build screen organized into 3 sharp sub-tabs:
 * - ENGINE (เครื่องยนต์): Compact hero + animated cutaway + 6 tuning cards
 * - PARTS (อะไหล่): Reuses PartsScreen catalog
 * - ASSEMBLY (ประกอบ): Reuses AssemblyScreen checklist
 * Bike/year selection lives in the persistent top bar across all screens.
 */
@Composable
fun TuneScreen(
    uiState: MotoTuneUiState,
    onSelectSubTab: (TuneSubTab) -> Unit,
    onSelectPlatformId: (String) -> Unit,
    onSelectModelYear: (ModelYearVariant) -> Unit,
    onUpdateConfig: ((EngineConfig) -> EngineConfig) -> Unit,
    onResetStock: () -> Unit,
    onApplyPart: (PartCatalogItem) -> Unit,
    onCopyPartCode: (String) -> Unit,
    onToggleAssemblyPart: (String) -> Unit,
    onMarkAllAssembled: () -> Unit,
    onClearAssembly: () -> Unit,
    onGoToDyno: () -> Unit,
    onGoToRisks: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        SegmentedSubTabBar(
            items = listOf(
                Triple(TuneSubTab.ENGINE, "เครื่องยนต์", "subtab_engine"),
                Triple(TuneSubTab.PARTS, "อะไหล่", "subtab_parts"),
                Triple(TuneSubTab.ASSEMBLY, "ประกอบ", "subtab_assembly")
            ),
            selected = uiState.tuneSubTab,
            onSelect = onSelectSubTab
        )

        when (uiState.tuneSubTab) {
            TuneSubTab.ENGINE -> EngineTuneContent(
                uiState = uiState,
                onUpdateConfig = onUpdateConfig,
                onResetStock = onResetStock,
                onGoToDyno = onGoToDyno,
                onGoToRisks = onGoToRisks
            )
            TuneSubTab.PARTS -> PartsScreen(
                uiState = uiState,
                onSelectPlatformId = onSelectPlatformId,
                onSelectModelYear = onSelectModelYear,
                onApplyPart = onApplyPart,
                onCopyPartCode = onCopyPartCode
            )
            TuneSubTab.ASSEMBLY -> AssemblyScreen(
                uiState = uiState,
                onTogglePart = onToggleAssemblyPart,
                onMarkAll = onMarkAllAssembled,
                onClearAll = onClearAssembly,
                onGoToDyno = onGoToDyno
            )
        }
    }
}

@Composable
private fun EngineTuneContent(
    uiState: MotoTuneUiState,
    onUpdateConfig: ((EngineConfig) -> EngineConfig) -> Unit,
    onResetStock: () -> Unit,
    onGoToDyno: () -> Unit,
    onGoToRisks: () -> Unit
) {
    val sim = uiState.simulation
    val cfg = uiState.config
    val platform = sim.platform
    var expandedSection by remember { mutableStateOf("piston") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Slim Engine Hero Banner (only on ENGINE sub-tab)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(112.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.tunxmoto_cover),
                        contentDescription = stringResource(R.string.cd_engine_hero),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.CenterEnd,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to ObsidianBg.copy(alpha = 0.94f),
                                    0.55f to ObsidianBg.copy(alpha = 0.65f),
                                    1.0f to Color.Transparent
                                )
                            )
                    )
                    Row(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${platform.partPrefix} · ปี ${platform.yearLabel}",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = RacingOrange
                            )
                            Text(
                                text = platform.name,
                                fontFamily = DisplayFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val gainSign = if (sim.hpGainPct >= 0f) "+" else ""
                                Text(
                                    text = "${EnginePhysicsCalculator.format1(sim.displacementCc)} cc",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RacingOrange
                                )
                                Text("·", color = TextMuted)
                                Text(
                                    text = "${EnginePhysicsCalculator.format1(sim.peakHp)} HP ($gainSign${sim.hpGainPct.roundToInt()}%)",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TelemetryCyan
                                )
                            }
                        }
                        IconButton(
                            onClick = onResetStock,
                            modifier = Modifier.testTag("reset_stock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = stringResource(R.string.cd_reset_stock),
                                tint = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Animated 4-Stroke Engine Cutaway
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ChassisSurface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Engineering, contentDescription = null, tint = TelemetryCyan, modifier = Modifier.size(16.dp))
                            Text("จำลอง 4 จังหวะสด", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text("${cfg.rpmLimiter} RPM max", fontFamily = MonoFontFamily, fontSize = 10.sp, color = TextMuted)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    EngineCutawayCanvas(
                        simulation = sim,
                        previewRpm = (cfg.rpmLimiter * 0.65f).roundToInt(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Compact Telemetry Chips
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryStatChip("ความจุ (CC)", EnginePhysicsCalculator.format1(sim.displacementCc), RacingOrange, "เดิม ${EnginePhysicsCalculator.format1(sim.stockDisplacementCc)}", Modifier.weight(1f))
                TelemetryStatChip("แรงม้า", "${EnginePhysicsCalculator.format1(sim.peakHp)} HP", TelemetryCyan, "@ ${sim.peakHpRpm}", Modifier.weight(1f))
                TelemetryStatChip("แรงบิด", "${EnginePhysicsCalculator.format1(sim.peakTorqueNm)} Nm", TextPrimary, "0-100: ${EnginePhysicsCalculator.format1(sim.zeroToHundredSec)}s", Modifier.weight(1f))
            }
        }

        // Quiet 1-line Risk Status Strip + Quick Dyno CTA
        item {
            val (bg, fg, icon) = when {
                sim.hasCriticalRisk -> Triple(StatusCriticalBg, StatusCritical, Icons.Rounded.Warning)
                sim.warningCount > 0 -> Triple(StatusWarningBg, StatusWarning, Icons.Rounded.Warning)
                else -> Triple(StatusSafeBg, StatusSafe, Icons.Rounded.CheckCircle)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable(onClick = onGoToRisks).testTag("risk_summary_banner"),
                    color = bg,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.5f))
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                        Text("ความปลอดภัย ${sim.safetyScore}/100", style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
                    }
                }
                Button(
                    onClick = onGoToDyno,
                    colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                    modifier = Modifier.height(48.dp).testTag("quick_dyno_button")
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ไดโนเทส", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // 1. Piston & Bore
        item {
            CollapsibleTuningCard(
                title = "ลูกสูบและขนาดเสื้อสูบ",
                subtitle = "พิมพ์เลขลูกสูบเองได้ · ปะเก็น",
                summaryBadge = "${EnginePhysicsCalculator.format1(cfg.boreMm)} mm",
                icon = Icons.Rounded.Build,
                accent = RacingOrange,
                expanded = expandedSection == "piston",
                onToggle = { expandedSection = if (expandedSection == "piston") "" else "piston" },
                testTag = "section_piston"
            ) {
                var boreInputText by remember(cfg.boreMm) {
                    val formatted = if (cfg.boreMm % 1f == 0f) cfg.boreMm.toInt().toString()
                    else String.format("%.2f", cfg.boreMm).trimEnd('0').trimEnd('.')
                    mutableStateOf(formatted)
                }
                val isInputError = remember(boreInputText) {
                    val parsed = boreInputText.toFloatOrNull()
                    boreInputText.isNotBlank() && (parsed == null || parsed < 38f || parsed > 95f)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = boreInputText,
                        onValueChange = { boreInputText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("ขนาดลูกสูบ (mm)") },
                        singleLine = true,
                        isError = isInputError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RacingOrange, unfocusedBorderColor = ChassisOutline),
                        modifier = Modifier.weight(1f).testTag("input_bore_exact")
                    )
                    Button(
                        onClick = {
                            val parsed = boreInputText.toFloatOrNull()
                            if (parsed != null && parsed in 38f..95f) onUpdateConfig { it.copy(boreMm = parsed) }
                        },
                        enabled = !isInputError && boreInputText.toFloatOrNull() != null,
                        colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                        modifier = Modifier.height(48.dp).testTag("apply_bore_exact_button")
                    ) { Text("ใช้ค่านี้") }
                }
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0f to "เดิม", 1f to "+1", 2f to "+2", 3f to "+3", 5f to "+5", 7f to "+7").forEach { (offset, label) ->
                        val targetBore = platform.stockBoreMm + offset
                        val active = abs(cfg.boreMm - targetBore) < 0.05f
                        FilterChip(
                            selected = active,
                            onClick = { onUpdateConfig { it.copy(boreMm = targetBore) } },
                            label = { Text("$label (${String.format("%.1f", targetBore)})", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RacingOrangeContainer, selectedLabelColor = RacingOrange, containerColor = ChassisSurfaceHigh, labelColor = TextSecondary),
                            modifier = Modifier.height(48.dp).testTag("quick_bore_${offset.toInt()}")
                        )
                    }
                }
                TuningSliderRow(
                    label = "ปรับละเอียด",
                    valueText = "${EnginePhysicsCalculator.format1(cfg.boreMm)} mm",
                    value = cfg.boreMm.coerceIn(platform.stockBoreMm, platform.maxBoreMm + 3.0f),
                    range = platform.stockBoreMm..(platform.maxBoreMm + 3.0f),
                    step = 0.5f,
                    helperText = "เดิม ${EnginePhysicsCalculator.format1(platform.stockBoreMm)} mm · แคร้งรับ ~${EnginePhysicsCalculator.format1(platform.maxBoreMm)} mm",
                    onValueChange = { v -> onUpdateConfig { it.copy(boreMm = v) } },
                    testTag = "slider_bore"
                )
                OptionChipRow("ทรงหัวลูกสูบ", PistonType.entries, cfg.pistonType, { it.shortLabel }, { p -> onUpdateConfig { it.copy(pistonType = p) } }, "piston_type")
                TuningSliderRow(
                    label = "รองปะเก็น",
                    valueText = "+${EnginePhysicsCalculator.format1(cfg.headSpacerMm)} mm",
                    value = cfg.headSpacerMm,
                    range = 0f..4.0f,
                    step = 0.5f,
                    helperText = "ลดกำลังอัด/เพิ่มระยะหลบวาล์ว",
                    onValueChange = { v -> onUpdateConfig { it.copy(headSpacerMm = v) } },
                    testTag = "slider_spacer"
                )
            }
        }

        // 2. Crank & Rod
        item {
            CollapsibleTuningCard(
                title = "ข้อเหวี่ยง ชัก และก้านสูบ",
                subtitle = "Stroke · Rod/Stroke Ratio",
                summaryBadge = "ชัก +${EnginePhysicsCalculator.format1(cfg.addedStrokeMm)}",
                icon = Icons.Rounded.Settings,
                accent = TelemetryCyan,
                expanded = expandedSection == "crank",
                onToggle = { expandedSection = if (expandedSection == "crank") "" else "crank" },
                testTag = "section_crank"
            ) {
                OptionChipRow("ยืดชัก", listOf(0f, 2f, 3f, 5f, 7f, 9f), cfg.addedStrokeMm, { if (it == 0f) "เดิม" else "+${it.toInt()}" }, { s -> onUpdateConfig { it.copy(addedStrokeMm = s) } }, "stroke_opt")
                Text("ชักรวม ${EnginePhysicsCalculator.format1(sim.totalStrokeMm)} mm · R/S ${EnginePhysicsCalculator.format2(sim.rodToStrokeRatio)}", fontFamily = MonoFontFamily, fontSize = 11.sp, color = if (sim.rodToStrokeRatio < 1.54f) StatusWarning else TelemetryCyan)
                OptionChipRow("ก้านสูบ", RodType.entries, cfg.rodType, { it.shortLabel }, { r -> onUpdateConfig { it.copy(rodType = r) } }, "rod_type")
            }
        }

        // 3. Head, Valves & Cam
        item {
            CollapsibleTuningCard(
                title = "ฝาสูบ วาล์ว และแคมชาร์ฟ",
                subtitle = "Valve · Porting · Cam · Spring",
                summaryBadge = cfg.camProfile.shortLabel,
                icon = Icons.Rounded.Bolt,
                accent = RacingOrange,
                expanded = expandedSection == "head",
                onToggle = { expandedSection = if (expandedSection == "head") "" else "head" },
                testTag = "section_head"
            ) {
                OptionChipRow("แคมชาร์ฟ", CamProfile.entries, cfg.camProfile, { it.shortLabel }, { c -> onUpdateConfig { it.copy(camProfile = c) } }, "cam_profile")
                TuningSliderRow("ขยายวาล์ว", "+${EnginePhysicsCalculator.format1(cfg.addedValveMm)} mm", cfg.addedValveMm, 0f..4.0f, 0.5f, "ไอดีเดิม ${EnginePhysicsCalculator.format1(platform.stockIntakeValveMm)} mm", { v -> onUpdateConfig { it.copy(addedValveMm = v) } }, "slider_valve")
                OptionChipRow("ขัดพอร์ต", PortingLevel.entries, cfg.portingLevel, { it.shortLabel }, { p -> onUpdateConfig { it.copy(portingLevel = p) } }, "porting_level")
                OptionChipRow("สปริงวาล์ว", ValveSpringType.entries, cfg.valveSpringType, { it.shortLabel }, { s -> onUpdateConfig { it.copy(valveSpringType = s) } }, "spring_type")
            }
        }

        // 4. Fuel & Throttle Body
        item {
            CollapsibleTuningCard(
                title = "ลิ้นเร่ง หัวฉีด และน้ำมัน",
                subtitle = "Throttle Body · Injector · Octane",
                summaryBadge = "${cfg.injectorCc.roundToInt()} cc",
                icon = Icons.Rounded.LocalFireDepartment,
                accent = TelemetryCyan,
                expanded = expandedSection == "fuel",
                onToggle = { expandedSection = if (expandedSection == "fuel") "" else "fuel" },
                testTag = "section_fuel"
            ) {
                TuningSliderRow("ลิ้นเร่ง", "${EnginePhysicsCalculator.format1(cfg.throttleBodyMm)} mm", cfg.throttleBodyMm, 22f..44f, 1f, "เดิม ${EnginePhysicsCalculator.format1(platform.stockThrottleBodyMm)} mm", { v -> onUpdateConfig { it.copy(throttleBodyMm = v) } }, "slider_tb")
                TuningSliderRow("หัวฉีด", "${cfg.injectorCc.roundToInt()} cc/min", cfg.injectorCc, 100f..500f, 10f, "Duty ${sim.injectorDutyCyclePct.roundToInt()}% · AFR ~${EnginePhysicsCalculator.format1(sim.estimatedAfrWot)}", { v -> onUpdateConfig { it.copy(injectorCc = v) } }, "slider_injector")
                OptionChipRow("น้ำมัน", FuelType.entries, cfg.fuelType, { it.shortLabel }, { f -> onUpdateConfig { it.copy(fuelType = f) } }, "fuel_type")
            }
        }

        // 5. ECU & Limiter
        item {
            CollapsibleTuningCard(
                title = "กล่อง ECU และรอบตัด",
                subtitle = "ECU Type · RPM Limiter",
                summaryBadge = "${cfg.rpmLimiter} RPM",
                icon = Icons.Rounded.Memory,
                accent = RacingOrange,
                expanded = expandedSection == "ecu",
                onToggle = { expandedSection = if (expandedSection == "ecu") "" else "ecu" },
                testTag = "section_ecu"
            ) {
                OptionChipRow("ระบบกล่อง", EcuType.entries, cfg.ecuType, { it.shortLabel }, { e -> onUpdateConfig { it.copy(ecuType = e) } }, "ecu_type")
                TuningSliderRow("รอบตัด", "${cfg.rpmLimiter} RPM", cfg.rpmLimiter.toFloat(), 8000f..14500f, 200f, "เรดไลน์เดิม ${platform.stockRedlineRpm} RPM", { v -> onUpdateConfig { it.copy(rpmLimiter = v.roundToInt()) } }, "slider_rpm")
            }
        }

        // 6. Exhaust, Cooling & Clutch
        item {
            CollapsibleTuningCard(
                title = "ท่อไอเสีย ระบบระบาย และคลัตช์",
                subtitle = "Exhaust · Cooling · Clutch",
                summaryBadge = cfg.exhaustType.shortLabel,
                icon = Icons.Rounded.Thermostat,
                accent = TelemetryCyan,
                expanded = expandedSection == "support",
                onToggle = { expandedSection = if (expandedSection == "support") "" else "support" },
                testTag = "section_support"
            ) {
                OptionChipRow("ท่อไอเสีย", ExhaustType.entries, cfg.exhaustType, { it.shortLabel }, { ex -> onUpdateConfig { it.copy(exhaustType = ex) } }, "exhaust_type")
                OptionChipRow("ระบายความร้อน", CoolingType.entries, cfg.coolingType, { it.shortLabel }, { c -> onUpdateConfig { it.copy(coolingType = c) } }, "cooling_type")
                OptionChipRow("ชุดคลัตช์", ClutchType.entries, cfg.clutchType, { it.shortLabel }, { cl -> onUpdateConfig { it.copy(clutchType = cl) } }, "clutch_type")
            }
        }
    }
}
