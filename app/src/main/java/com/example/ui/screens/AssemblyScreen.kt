package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.BuildCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AssemblyStatus
import com.example.domain.AssemblyStep
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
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
fun AssemblyScreen(
    uiState: MotoTuneUiState,
    onTogglePart: (String) -> Unit,
    onMarkAll: () -> Unit,
    onClearAll: () -> Unit,
    onGoToDyno: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sim = uiState.simulation
    val steps = sim.assemblySteps
    val assembledCount = steps.count { it.partId in uiState.assembledPartIds }
    val progress = if (steps.isEmpty()) 0f else assembledCount.toFloat() / steps.size

    val fitCount = steps.count { it.status == AssemblyStatus.FIT }
    val modCount = steps.count { it.status == AssemblyStatus.MOD_REQUIRED }
    val conflictCount = steps.count { it.status == AssemblyStatus.CONFLICT }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Summary Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ห้องประกอบอะไหล่",
                                fontFamily = DisplayFontFamily,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "ตรวจระยะเคลียร์แรนซ์และขันปอนด์ทีละชิ้นก่อนขึ้นไดโน",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Surface(
                            color = ChassisSurfaceHigh,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = "$assembledCount/${steps.size}",
                                fontFamily = MonoFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (assembledCount == steps.size) StatusSafe else RacingOrange,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(MaterialTheme.shapes.small),
                        color = if (conflictCount > 0) StatusCritical else if (assembledCount == steps.size) StatusSafe else RacingOrange,
                        trackColor = ChassisSurfaceHigh,
                        strokeCap = StrokeCap.Round
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CountPill("พอดี $fitCount", StatusSafe, StatusSafeBg, Modifier.weight(1f))
                        CountPill("ต้องแปลง $modCount", StatusWarning, StatusWarningBg, Modifier.weight(1f))
                        CountPill("ติดขัด $conflictCount", StatusCritical, StatusCriticalBg, Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onClearAll,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("assembly_clear_button"),
                            border = BorderStroke(1.dp, ChassisOutline)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ล้างเช็ค", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = onMarkAll,
                            colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("assembly_mark_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("เช็คครบทั้งหมด", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Assembly Step Cards
        items(steps, key = { it.partId }) { step ->
            val checked = step.partId in uiState.assembledPartIds
            AssemblyStepCard(
                step = step,
                isChecked = checked,
                onToggle = { onTogglePart(step.partId) }
            )
        }

        // Ready-to-Dyno Action Footer
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = if (assembledCount == steps.size && conflictCount == 0) StatusSafeBg else ChassisSurface,
                border = BorderStroke(
                    1.dp,
                    if (assembledCount == steps.size && conflictCount == 0) StatusSafe else ChassisOutline
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (conflictCount > 0) Icons.Rounded.ErrorOutline else Icons.Rounded.BuildCircle,
                        contentDescription = null,
                        tint = if (conflictCount > 0) StatusCritical else StatusSafe,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                conflictCount > 0 -> "ยังมีจุดติดขัด $conflictCount จุด"
                                assembledCount == steps.size -> "ประกอบครบพร้อมทดสอบไดโน!"
                                else -> "ติ๊กยืนยันทีละชิ้นให้ครบ (${steps.size - assembledCount} ชิ้นที่เหลือ)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = if (conflictCount > 0) "แนะนำไปหน้าความเสี่ยงเพื่อกดแก้อัตโนมัติก่อนเทส"
                            else "ทดสอบรอบเครื่องและแรงม้าจริงได้ทันที",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Button(
                        onClick = onGoToDyno,
                        colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan),
                        modifier = Modifier.testTag("assembly_to_dyno_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("เทสไดโน", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun CountPill(
    text: String,
    fg: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = bg,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.4f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun AssemblyStepCard(
    step: AssemblyStep,
    isChecked: Boolean,
    onToggle: () -> Unit
) {
    val (statusColor, statusBg, statusIcon) = when (step.status) {
        AssemblyStatus.FIT -> Triple(StatusSafe, StatusSafeBg, Icons.Rounded.CheckCircle)
        AssemblyStatus.MOD_REQUIRED -> Triple(StatusWarning, StatusWarningBg, Icons.Rounded.WarningAmber)
        AssemblyStatus.CONFLICT -> Triple(StatusCritical, StatusCriticalBg, Icons.Rounded.ErrorOutline)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onToggle)
            .testTag("assembly_step_${step.partId}"),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(
            1.dp,
            when {
                isChecked -> StatusSafe.copy(alpha = 0.65f)
                step.status == AssemblyStatus.CONFLICT -> StatusCritical.copy(alpha = 0.65f)
                else -> ChassisOutline.copy(alpha = 0.7f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = { onToggle() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = StatusSafe,
                        uncheckedColor = TextMuted
                    )
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = step.partSummary,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = TelemetryCyan
                    )
                }
                Surface(
                    color = statusBg,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = step.status.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor
                        )
                    }
                }
            }

            Surface(
                color = ChassisSurfaceHigh,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "เคลียร์แรนซ์: ${step.clearanceNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "ค่าแรงขัน: ${step.torqueSpec}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "ข้อแนะนำ: ${step.warningTip}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (step.status == AssemblyStatus.CONFLICT) StatusCritical else StatusWarning
                    )
                }
            }
        }
    }
}
