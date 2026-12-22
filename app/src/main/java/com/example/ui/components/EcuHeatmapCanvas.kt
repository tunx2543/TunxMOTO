package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.EcuMapEngine
import com.example.domain.EcuMapType
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

/**
 * Interactive 2D ECU Calibration Heatmap Grid supporting live RPM trace, Cell Lock indicators,
 * and Diff View (±delta vs stock-derived baseline map).
 */
@Composable
fun EcuHeatmapGrid(
    mapType: EcuMapType,
    axisUnit: String,
    loadAxis: List<Int>,
    rpmAxis: List<Int>,
    grid: List<List<Float>>,
    diffGrid: List<List<Float>>? = null,
    showDiff: Boolean = false,
    lockedCells: Set<String> = emptySet(),
    selectedRow: Int,
    selectedCol: Int,
    activeTraceCol: Int?,
    onSelectCell: (row: Int, col: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val flatValues = grid.flatten()
    val minV = flatValues.minOrNull() ?: mapType.minValue
    val maxV = (flatValues.maxOrNull() ?: mapType.maxValue).coerceAtLeast(minV + 0.5f)
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showDiff) "${mapType.label} — เทียบเดิม (±${mapType.unit})" else "${mapType.label} (${mapType.unit})",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (showDiff) TelemetryCyan else TextPrimary
                )
                Text(
                    text = "แตะช่องเพื่อปรับ · เลื่อนซ้าย-ขวา",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                // Fixed Load axis labels
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.width(46.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(26.dp)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = axisUnit,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TelemetryCyan
                        )
                    }
                    for (rIdx in loadAxis.indices.reversed()) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(ChassisSurfaceHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${loadAxis[rIdx]}",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (rIdx == loadAxis.lastIndex) RacingOrange else TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    // RPM Header row
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        rpmAxis.forEachIndexed { cIdx, rpm ->
                            val isTraced = activeTraceCol == cIdx
                            Box(
                                modifier = Modifier
                                    .width(52.dp)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isTraced) TelemetryCyan.copy(alpha = 0.25f) else ChassisSurfaceHigh)
                                    .border(
                                        width = if (isTraced) 1.dp else 0.dp,
                                        color = if (isTraced) TelemetryCyan else Color.Transparent,
                                        shape = RoundedCornerShape(6.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${rpm / 1000.0}".removeSuffix(".0") + "k",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTraced) TelemetryCyan else TextMuted
                                )
                            }
                        }
                    }

                    // Matrix rows (WOT top -> Idle bottom)
                    for (rIdx in loadAxis.indices.reversed()) {
                        val rowValues = grid.getOrNull(rIdx) ?: emptyList()
                        val diffRow = diffGrid?.getOrNull(rIdx)
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            rpmAxis.indices.forEach { cIdx ->
                                val value = rowValues.getOrElse(cIdx) { 0f }
                                val diffVal = diffRow?.getOrElse(cIdx) { 0f } ?: 0f
                                val fraction = ((value - minV) / (maxV - minV)).coerceIn(0f, 1f)
                                val cellColor = if (showDiff) {
                                    diffColor(diffVal)
                                } else {
                                    heatmapColor(fraction)
                                }
                                val isLocked = EcuMapEngine.cellLockKey(mapType, rIdx, cIdx) in lockedCells
                                val isSelected = rIdx == selectedRow && cIdx == selectedCol
                                val isTraced = activeTraceCol == cIdx

                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .width(52.dp)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(cellColor)
                                        .border(
                                            width = when {
                                                isSelected -> 2.dp
                                                isLocked -> 1.5.dp
                                                isTraced -> 1.dp
                                                else -> 0.dp
                                            },
                                            color = when {
                                                isSelected -> Color.White
                                                isLocked -> StatusWarning
                                                isTraced -> TelemetryCyan
                                                else -> Color.Transparent
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable { onSelectCell(rIdx, cIdx) }
                                        .testTag("ecu_cell_${rIdx}_${cIdx}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLocked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "ช่องนี้ถูกล็อก",
                                            tint = StatusWarning,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .size(10.dp)
                                        )
                                    }
                                    val label = if (showDiff) {
                                        val sign = if (diffVal > 0.05f) "+" else ""
                                        if (kotlin.math.abs(diffVal) < 0.05f) "0"
                                        else "$sign${String.format("%.1f", diffVal)}"
                                    } else {
                                        if (mapType == EcuMapType.FUEL_VE) {
                                            String.format("%.0f", value)
                                        } else {
                                            String.format("%.1f", value)
                                        }
                                    }
                                    val textColor = when {
                                        showDiff && kotlin.math.abs(diffVal) < 0.05f -> TextMuted
                                        !showDiff && fraction > 0.78f && mapType != EcuMapType.TARGET_AFR -> Color(0xFF140800)
                                        else -> Color.White
                                    }
                                    Text(
                                        text = label,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected || showDiff) FontWeight.Bold else FontWeight.Medium,
                                        color = textColor,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDiff) {
                    Text("ลดค่า (-)", fontFamily = MonoFontFamily, fontSize = 10.sp, color = TelemetryCyan)
                    Text("เท่าเดิม (0)", fontFamily = MonoFontFamily, fontSize = 10.sp, color = TextMuted)
                    Text("เพิ่มค่า (+)", fontFamily = MonoFontFamily, fontSize = 10.sp, color = RacingOrange)
                } else {
                    Text(
                        text = "ต่ำ ${String.format("%.1f", minV)}${mapType.unit}",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(heatmapColor(frac))
                            )
                        }
                    }
                    Text(
                        text = "สูง ${String.format("%.1f", maxV)}${mapType.unit}",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                }
            }
        }
    }
}

private fun heatmapColor(fraction: Float): Color {
    val c0 = Color(0xFF0E2A47)
    val c1 = Color(0xFF086972)
    val c2 = StatusSafe.copy(alpha = 0.72f)
    val c3 = StatusWarning.copy(alpha = 0.85f)
    val c4 = RacingOrange
    return when {
        fraction < 0.25f -> lerp(c0, c1, fraction / 0.25f)
        fraction < 0.50f -> lerp(c1, c2, (fraction - 0.25f) / 0.25f)
        fraction < 0.75f -> lerp(c2, c3, (fraction - 0.50f) / 0.25f)
        else -> lerp(c3, c4, (fraction - 0.75f) / 0.25f)
    }
}

private fun diffColor(delta: Float): Color = when {
    delta > 5f -> StatusCritical.copy(alpha = 0.88f)
    delta > 1.5f -> RacingOrange.copy(alpha = 0.80f)
    delta > 0.05f -> StatusWarning.copy(alpha = 0.55f)
    delta < -5f -> Color(0xFF1D4ED8).copy(alpha = 0.85f)
    delta < -1.5f -> Color(0xFF0284C7).copy(alpha = 0.75f)
    delta < -0.05f -> Color(0xFF0891B2).copy(alpha = 0.45f)
    else -> ChassisSurfaceHigh
}
