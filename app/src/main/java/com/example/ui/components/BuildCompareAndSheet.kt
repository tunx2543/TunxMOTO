package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SavedBuildEntity
import com.example.data.TuningPreset
import com.example.domain.BuildSheetEstimator
import com.example.domain.EnginePhysicsCalculator
import com.example.domain.SimulationResult
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.RacingOrangeContainer
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TelemetryCyanContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

private data class CompareCandidate(
    val id: String,
    val label: String,
    val sim: SimulationResult
)

/**
 * Side-by-Side Build Compare (A vs B) card allowing comparison between the Current Build,
 * any saved Garage build, or any popular preset with dual dyno curves and metric deltas.
 */
@Composable
fun BuildCompareCard(
    currentSim: SimulationResult,
    savedBuilds: List<SavedBuildEntity>,
    presets: List<TuningPreset>,
    modifier: Modifier = Modifier
) {
    val candidates = remember(currentSim, savedBuilds, presets) {
        buildList {
            add(CompareCandidate("current", "สเปกปัจจุบัน", currentSim))
            savedBuilds.forEach { b ->
                add(
                    CompareCandidate(
                        id = "saved_${b.id}",
                        label = b.name,
                        sim = EnginePhysicsCalculator.calculate(b.toEngineConfig())
                    )
                )
            }
            presets.take(6).forEach { p ->
                add(
                    CompareCandidate(
                        id = "preset_${p.id}",
                        label = p.title,
                        sim = EnginePhysicsCalculator.calculate(p.config)
                    )
                )
            }
        }
    }

    var idxA by remember(candidates.size) { mutableIntStateOf(0) }
    var idxB by remember(candidates.size) { mutableIntStateOf(if (candidates.size > 1) 1 else 0) }
    val safeA = candidates.getOrElse(idxA) { candidates.first() }
    val safeB = candidates.getOrElse(idxB) { candidates.first() }

    val budgetA = remember(safeA.sim) { BuildSheetEstimator.estimateBudget(safeA.sim) }
    val budgetB = remember(safeB.sim) { BuildSheetEstimator.estimateBudget(safeB.sim) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("build_compare_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CompareArrows,
                    contentDescription = null,
                    tint = TelemetryCyan,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "เทียบสเปกเครื่อง A vs B",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "เปรียบเทียบกราฟแรงม้า–แรงบิดและค่าทางกลก่อนทำจริง",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Build A selector row
            CandidateSelectorRow(
                badge = "A",
                badgeColor = RacingOrange,
                candidates = candidates,
                selectedIdx = idxA.coerceIn(0, candidates.lastIndex),
                onSelect = { idxA = it },
                tagPrefix = "compare_a"
            )

            // Build B selector row
            CandidateSelectorRow(
                badge = "B",
                badgeColor = TelemetryCyan,
                candidates = candidates,
                selectedIdx = idxB.coerceIn(0, candidates.lastIndex),
                onSelect = { idxB = it },
                tagPrefix = "compare_b"
            )

            // Dual Overlay Dyno Chart Canvas (HP solid, Torque dashed)
            Surface(
                color = Color(0xFF0C1017),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ChassisOutline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "เส้นทึบ = HP · เส้นประ = แรงบิด (Nm)",
                            fontFamily = MonoFontFamily,
                            fontSize = 8.5.sp,
                            color = TextMuted
                        )
                        Text(
                            text = "A ส้ม · B ฟ้า",
                            fontFamily = MonoFontFamily,
                            fontSize = 8.5.sp,
                            color = TextSecondary
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                    ) {
                        val ptsA = safeA.sim.dynoCurve
                        val ptsB = safeB.sim.dynoCurve
                        val minRpm = minOf(ptsA.firstOrNull()?.rpm ?: 2500, ptsB.firstOrNull()?.rpm ?: 2500).toFloat()
                        val maxRpm = maxOf(ptsA.lastOrNull()?.rpm ?: 10000, ptsB.lastOrNull()?.rpm ?: 10000).toFloat()
                        val maxVal = maxOf(
                            ptsA.maxOfOrNull { maxOf(it.tunedHp, it.tunedTorqueNm) } ?: 20f,
                            ptsB.maxOfOrNull { maxOf(it.tunedHp, it.tunedTorqueNm) } ?: 20f
                        ) * 1.12f
                        val pad = 8f
                        val w = (size.width - pad * 2f).coerceAtLeast(20f)
                        val h = (size.height - pad * 2f).coerceAtLeast(20f)

                        // Grid
                        val gridColor = Color.White.copy(alpha = 0.08f)
                        for (i in 0..3) {
                            val gy = pad + h * i / 3f
                            drawLine(gridColor, Offset(pad, gy), Offset(pad + w, gy), strokeWidth = 0.8f)
                        }

                        fun map(rpm: Int, v: Float): Offset {
                            val x = pad + ((rpm - minRpm) / (maxRpm - minRpm).coerceAtLeast(1f)).coerceIn(0f, 1f) * w
                            val y = pad + (1f - (v / maxVal).coerceIn(0f, 1f)) * h
                            return Offset(x, y)
                        }

                        fun drawCurve(points: List<com.example.domain.DynoPoint>, color: Color, isHp: Boolean) {
                            if (points.size < 2) return
                            val path = Path().apply {
                                val p0 = map(points.first().rpm, if (isHp) points.first().tunedHp else points.first().tunedTorqueNm)
                                moveTo(p0.x, p0.y)
                                for (k in 1 until points.size) {
                                    val pk = map(points[k].rpm, if (isHp) points[k].tunedHp else points[k].tunedTorqueNm)
                                    lineTo(pk.x, pk.y)
                                }
                            }
                            drawPath(
                                path = path,
                                color = color,
                                style = Stroke(
                                    width = if (isHp) 2.6f else 1.8f,
                                    cap = StrokeCap.Round,
                                    pathEffect = if (isHp) null else PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                                )
                            )
                        }

                        drawCurve(ptsB, TelemetryCyan.copy(alpha = 0.65f), isHp = false)
                        drawCurve(ptsA, RacingOrange.copy(alpha = 0.65f), isHp = false)
                        drawCurve(ptsB, TelemetryCyan, isHp = true)
                        drawCurve(ptsA, RacingOrange, isHp = true)
                    }
                }
            }

            // Compact Delta Comparison Table
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                CompareMetricRow(
                    label = "ความจุ (CC)",
                    valA = EnginePhysicsCalculator.format1(safeA.sim.displacementCc),
                    valB = EnginePhysicsCalculator.format1(safeB.sim.displacementCc),
                    delta = safeA.sim.displacementCc - safeB.sim.displacementCc,
                    unit = "cc",
                    higherIsBetter = true
                )
                CompareMetricRow(
                    label = "แรงม้าสูงสุด",
                    valA = EnginePhysicsCalculator.format1(safeA.sim.peakHp),
                    valB = EnginePhysicsCalculator.format1(safeB.sim.peakHp),
                    delta = safeA.sim.peakHp - safeB.sim.peakHp,
                    unit = "HP",
                    higherIsBetter = true
                )
                CompareMetricRow(
                    label = "แรงบิดสูงสุด",
                    valA = EnginePhysicsCalculator.format1(safeA.sim.peakTorqueNm),
                    valB = EnginePhysicsCalculator.format1(safeB.sim.peakTorqueNm),
                    delta = safeA.sim.peakTorqueNm - safeB.sim.peakTorqueNm,
                    unit = "Nm",
                    higherIsBetter = true
                )
                CompareMetricRow(
                    label = "0–100 km/h",
                    valA = "${EnginePhysicsCalculator.format1(safeA.sim.zeroToHundredSec)}s",
                    valB = "${EnginePhysicsCalculator.format1(safeB.sim.zeroToHundredSec)}s",
                    delta = safeA.sim.zeroToHundredSec - safeB.sim.zeroToHundredSec,
                    unit = "s",
                    higherIsBetter = false
                )
                CompareMetricRow(
                    label = "ท็อปสปีด",
                    valA = "${safeA.sim.estimatedTopSpeedKmh.toInt()}",
                    valB = "${safeB.sim.estimatedTopSpeedKmh.toInt()}",
                    delta = safeA.sim.estimatedTopSpeedKmh - safeB.sim.estimatedTopSpeedKmh,
                    unit = "km/h",
                    higherIsBetter = true
                )
                CompareMetricRow(
                    label = "กำลังอัด (CR)",
                    valA = "${EnginePhysicsCalculator.format1(safeA.sim.staticCompressionRatio)}:1",
                    valB = "${EnginePhysicsCalculator.format1(safeB.sim.staticCompressionRatio)}:1",
                    delta = safeA.sim.staticCompressionRatio - safeB.sim.staticCompressionRatio,
                    unit = "",
                    higherIsBetter = true
                )
                CompareMetricRow(
                    label = "คะแนนปลอดภัย",
                    valA = "${safeA.sim.safetyScore}",
                    valB = "${safeB.sim.safetyScore}",
                    delta = (safeA.sim.safetyScore - safeB.sim.safetyScore).toFloat(),
                    unit = "",
                    higherIsBetter = true
                )
                CompareMetricRow(
                    label = "งบประมาณกลาง",
                    valA = BuildSheetEstimator.formatThb(budgetA.midpointThb),
                    valB = BuildSheetEstimator.formatThb(budgetB.midpointThb),
                    delta = (budgetA.midpointThb - budgetB.midpointThb).toFloat(),
                    unit = "฿",
                    higherIsBetter = false
                )
            }
        }
    }
}

@Composable
private fun CandidateSelectorRow(
    badge: String,
    badgeColor: Color,
    candidates: List<CompareCandidate>,
    selectedIdx: Int,
    onSelect: (Int) -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = badgeColor.copy(alpha = 0.22f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, badgeColor),
            modifier = Modifier.size(26.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = badge,
                    fontFamily = DisplayFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            candidates.forEachIndexed { idx, c ->
                val selected = idx == selectedIdx
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (selected) {
                                if (badgeColor == RacingOrange) RacingOrangeContainer else TelemetryCyanContainer
                            } else ChassisSurfaceHigh
                        )
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("${tagPrefix}_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = c.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) badgeColor else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareMetricRow(
    label: String,
    valA: String,
    valB: String,
    delta: Float,
    unit: String,
    higherIsBetter: Boolean
) {
    val diffText = when {
        abs(delta) < 0.05f -> "="
        unit == "฿" -> "${if (delta > 0) "+" else ""}${delta.toInt()}"
        else -> "${if (delta > 0) "+" else ""}${String.format("%.1f", delta)}"
    }
    val isGood = if (higherIsBetter) delta > 0.05f else delta < -0.05f
    val isBad = if (higherIsBetter) delta < -0.05f else delta > 0.05f
    val diffColor = when {
        isGood -> StatusSafe
        isBad -> StatusWarning
        else -> TextMuted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChassisSurfaceHigh.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.weight(1.25f),
            maxLines = 1
        )
        Text(
            text = valA,
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = RacingOrange,
            modifier = Modifier.weight(0.9f),
            maxLines = 1
        )
        Text(
            text = valB,
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = TelemetryCyan,
            modifier = Modifier.weight(0.9f),
            maxLines = 1
        )
        Text(
            text = diffText,
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = diffColor,
            modifier = Modifier.width(52.dp),
            maxLines = 1
        )
    }
}

/**
 * Budget Estimator & Shareable Mechanic Build Sheet Card.
 */
@Composable
fun BuildSheetCard(
    simulation: SimulationResult,
    buildTitle: String,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val budget = remember(simulation) { BuildSheetEstimator.estimateBudget(simulation) }
    val sheetText = remember(simulation, budget, buildTitle) {
        BuildSheetEstimator.formatBuildSheetText(simulation, budget, buildTitle)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("build_sheet_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = RacingOrange,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ประเมินงบ & ใบสรุปส่งช่าง",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "คำนวณค่าอะไหล่/กลึง/ประกอบเบื้องต้น พร้อมแชร์ให้โรงกลึงหรือช่าง",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            if (budget.items.isEmpty()) {
                Surface(
                    color = ChassisSurfaceHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "สเปกเดิมโรงงานทั้งหมด (ยังไม่มีรายการแต่งเพิ่มงบ) สามารถแชร์ค่าเดิมอ้างอิงให้ช่างได้ทันที",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    budget.items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ChassisSurfaceHigh.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.category,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${BuildSheetEstimator.formatThb(item.minThb)}–${BuildSheetEstimator.formatThb(item.maxThb)}",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = RacingOrange
                            )
                        }
                    }

                    // Total highlight bar
                    Surface(
                        color = RacingOrangeContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, RacingOrange.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "งบประมาณรวมโดยประมาณ",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "${BuildSheetEstimator.formatThb(budget.totalMinThb)} – ${BuildSheetEstimator.formatThb(budget.totalMaxThb)}",
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = RacingOrange
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("MotoTune Build Sheet", sheetText))
                        onNotify("คัดลอกใบสรุปสเปกเรียบร้อยแล้ว")
                    },
                    border = BorderStroke(1.dp, ChassisOutline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_build_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("คัดลอกข้อความ", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "MotoTune Build Sheet: $buildTitle")
                            putExtra(Intent.EXTRA_TEXT, sheetText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "แชร์ใบสรุปสเปกให้ช่าง"))
                        }.onFailure {
                            onNotify("ไม่พบแอพที่รองรับการแชร์ข้อความบนเครื่องนี้")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_build_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ส่งให้ช่าง", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
