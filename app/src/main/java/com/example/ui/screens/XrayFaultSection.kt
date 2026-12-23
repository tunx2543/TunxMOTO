package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.AiFaultUiState
import com.example.ai.PredictedFault
import com.example.ai.XrayHotspot
import com.example.ai.XrayHotspots
import com.example.hardware.DiagnosticSessionState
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
import com.example.ui.theme.TelemetryCyanContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun XrayFaultSection(
    bikeName: String,
    yearLabel: String,
    session: DiagnosticSessionState,
    aiState: AiFaultUiState,
    onRunDiagnosis: (selectedSymptoms: List<String>, customNote: String) -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var xrayAlpha by remember { mutableFloatStateOf(0.85f) }
    var selectedHotspotId by remember { mutableStateOf("tps_injector") }
    var selectedSymptoms by remember { mutableStateOf(setOf<String>()) }
    var customSymptomText by remember { mutableStateOf("") }

    val aiResult = (aiState as? AiFaultUiState.Success)?.result
    LaunchedEffect(aiResult?.generatedAtMs) {
        val topHotspot = aiResult?.predictions?.firstOrNull()?.hotspotId
        if (!topHotspot.isNullOrBlank()) {
            selectedHotspotId = topHotspot
            xrayAlpha = 0.92f
        }
    }
    val predictedBySpot = remember(aiResult) {
        aiResult?.predictions?.associateBy { it.hotspotId }.orEmpty()
    }
    val dtcHotspotIds = remember(session.dtcCodes) {
        session.dtcCodes.flatMap { XrayHotspots.hotspotIdsForDtc(it.code) }.toSet()
    }

    val activeHotspot: XrayHotspot = remember(selectedHotspotId, aiResult) {
        XrayHotspots.byId(selectedHotspotId) ?: XrayHotspots.ALL.first()
    }
    val activePrediction: PredictedFault? = predictedBySpot[activeHotspot.id]

    val openWebSearch: (String) -> Unit = { query ->
        val encoded = Uri.encode("$bikeName $query วิธีแก้ อาการเสีย")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded"))
        runCatching { context.startActivity(intent) }
            .onFailure { onNotify("ไม่พบเว็บเบราว์เซอร์สำหรับเปิดค้นหาบนเครื่องนี้") }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Interactive Full-Motorcycle X-Ray Cutaway Viewer
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = TelemetryCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "X-Ray จำลองตำแหน่งจุดเสีย",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = TelemetryCyanContainer
                    ) {
                        Text(
                            text = "${(xrayAlpha * 100).roundToInt()}% X-Ray",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = TelemetryCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Pixel-aligned Exterior + X-Ray Overlay with Interactive Pulsing Hotspot Pins
                val pulseTransition = rememberInfiniteTransition(label = "xray_pulse")
                val pulseScale by pulseTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.48f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(950, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "pulse_scale"
                )
                val pulseAlpha by pulseTransition.animateFloat(
                    initialValue = 0.65f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(950, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "pulse_alpha"
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBg)
                        .border(1.dp, ChassisOutline, RoundedCornerShape(14.dp))
                ) {
                    val widthPx = constraints.maxWidth.toFloat()
                    val heightPx = constraints.maxHeight.toFloat()

                    Image(
                        painter = painterResource(id = R.drawable.img_scooter_exterior_1798003444838),
                        contentDescription = "ภาพภายนอกรถมอเตอร์ไซค์",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Image(
                        painter = painterResource(id = R.drawable.img_scooter_xray_1798003462481),
                        contentDescription = "ภาพเอกซเรย์ภายในเครื่องยนต์มอเตอร์ไซค์",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(xrayAlpha)
                    )

                    XrayHotspots.ALL.forEach { spot ->
                        val pred = predictedBySpot[spot.id]
                        val isDtcFlag = spot.id in dtcHotspotIds
                        val isSelected = spot.id == selectedHotspotId
                        val isHighlighted = pred != null || isDtcFlag || isSelected
                        val pinColor = when {
                            pred != null && (pred.severity == "CRITICAL" || pred.probabilityPct >= 65) -> StatusCritical
                            pred != null || isDtcFlag -> RacingOrange
                            isSelected -> TelemetryCyan
                            else -> TelemetryCyan.copy(alpha = 0.6f)
                        }
                        val pinSizePx = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.toPx() }
                        val offsetX = ((spot.x * widthPx) - pinSizePx / 2f).roundToInt()
                        val offsetY = ((spot.y * heightPx) - pinSizePx / 2f).roundToInt()

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(offsetX, offsetY) }
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clickable { selectedHotspotId = spot.id }
                                .testTag("xray_pin_${spot.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isHighlighted) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .scale(pulseScale)
                                        .alpha(pulseAlpha)
                                        .clip(CircleShape)
                                        .background(pinColor)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 16.dp else if (pred != null || isDtcFlag) 14.dp else 10.dp)
                                    .clip(CircleShape)
                                    .background(if (isHighlighted) pinColor else ObsidianBg.copy(alpha = 0.7f))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.5.dp,
                                        color = if (isSelected) Color.White else pinColor,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }

                // Cross-fade X-Ray Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ภายนอกรถ", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text("เลื่อนเพื่อเอกซเรย์ภายในเครื่อง", style = MaterialTheme.typography.labelSmall, color = TelemetryCyan)
                        Text("X-Ray เต็ม", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Slider(
                        value = xrayAlpha,
                        onValueChange = { xrayAlpha = it },
                        colors = SliderDefaults.colors(
                            thumbColor = TelemetryCyan,
                            activeTrackColor = TelemetryCyan,
                            inactiveTrackColor = ChassisSurfaceHigh
                        ),
                        modifier = Modifier.testTag("xray_fade_slider")
                    )
                }

                // Quick Hotspot Selector Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    XrayHotspots.ALL.forEach { spot ->
                        val hasPred = predictedBySpot.containsKey(spot.id)
                        val selected = spot.id == selectedHotspotId
                        FilterChip(
                            selected = selected,
                            onClick = { selectedHotspotId = spot.id },
                            label = {
                                val pctSuffix = predictedBySpot[spot.id]?.let { " ${it.probabilityPct}%" } ?: ""
                                Text(spot.shortLabel + pctSuffix, style = MaterialTheme.typography.labelSmall)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (hasPred) RacingOrangeContainer else TelemetryCyanContainer,
                                selectedLabelColor = if (hasPred) RacingOrange else TelemetryCyan,
                                containerColor = ChassisSurfaceHigh,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier.testTag("xray_chip_${spot.id}")
                        )
                    }
                }

                // Active Hotspot Inspector Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = ChassisSurfaceHigh,
                    border = BorderStroke(
                        1.dp,
                        if (activePrediction != null) RacingOrange.copy(alpha = 0.65f) else TelemetryCyan.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activePrediction?.partName ?: activeHotspot.labelTh,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (activePrediction != null) RacingOrange else TelemetryCyan,
                                modifier = Modifier.weight(1f)
                            )
                            activePrediction?.let { pred ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (pred.probabilityPct >= 65) StatusCriticalBg else StatusWarningBg
                                ) {
                                    Text(
                                        text = "โอกาส ${pred.probabilityPct}%",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (pred.probabilityPct >= 65) StatusCritical else StatusWarning,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = activePrediction?.reasoningTh?.takeIf { it.isNotBlank() } ?: activeHotspot.inspectSummaryTh,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        activePrediction?.let { pred ->
                            if (pred.checkStepsTh.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    pred.checkStepsTh.forEachIndexed { idx, step ->
                                        Text(
                                            text = "${idx + 1}. $step",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "งบซ่อมประมาณ: ${pred.estimatedCostThb}",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = StatusSafe
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                openWebSearch(activePrediction?.searchQuery ?: activeHotspot.labelTh)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("xray_search_part_btn")
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ค้นหาข้อมูลเชิงลึกบนเว็บ (Google)")
                        }
                    }
                }
            }
        }

        // 2. AI Pinpoint Fault Predictor Input Panel
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, RacingOrange.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = RacingOrange)
                    Text(
                        text = "AI คาดการณ์จุดเสียตรงจุด ($bikeName)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Text(
                    text = "เลือกอาการที่เจอ ระบบจะรวมข้อมูลจริงจาก OBD2, DTC (${session.dtcCodes.size}), เทส TPS และเทสแบตไปวิเคราะห์พร้อมปักหมุดบนภาพ X-Ray",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                // Symptom Quick Chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    XrayHotspots.SYMPTOM_CHIPS.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { symptom ->
                                val selected = symptom in selectedSymptoms
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedSymptoms = if (selected) selectedSymptoms - symptom
                                        else selectedSymptoms + symptom
                                    },
                                    label = { Text(symptom, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RacingOrangeContainer,
                                        selectedLabelColor = RacingOrange,
                                        containerColor = ChassisSurfaceHigh,
                                        labelColor = TextSecondary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("symptom_chip_$symptom")
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customSymptomText,
                    onValueChange = { customSymptomText = it },
                    label = { Text("เล่าอาการเพิ่ม (เช่น บิดช่วง 40-60 สะดุด, วิ่งทางไกลดับ)") },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RacingOrange,
                        unfocusedBorderColor = ChassisOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_symptom_input")
                )

                val canRun = aiState !is AiFaultUiState.Loading &&
                    (selectedSymptoms.isNotEmpty() || customSymptomText.isNotBlank() || session.dtcCodes.isNotEmpty())
                Button(
                    onClick = { onRunDiagnosis(selectedSymptoms.toList(), customSymptomText.trim()) },
                    enabled = canRun,
                    colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ai_diagnose_btn")
                ) {
                    if (aiState is AiFaultUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("กำลังวิเคราะห์...")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("วิเคราะห์อาการด้วย AI เชิงลึก", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (aiState !is AiFaultUiState.Loading && !canRun) {
                    Text(
                        text = "กรุณาเลือกอาการอย่างน้อย 1 ข้อ หรือพิมพ์อาการที่พบก่อนกดวิเคราะห์",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }

                when (aiState) {
                    is AiFaultUiState.Idle -> Unit
                    is AiFaultUiState.Loading -> {
                        Text(aiState.statusTh, style = MaterialTheme.typography.bodySmall, color = TelemetryCyan)
                    }
                    is AiFaultUiState.Error -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = StatusCriticalBg,
                            border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusCritical, modifier = Modifier.size(18.dp))
                                Text(aiState.messageTh, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                    }
                    is AiFaultUiState.Success -> {
                        val res = aiState.result
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = StatusSafeBg,
                            border = BorderStroke(1.dp, StatusSafe.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("สรุปผลการวิเคราะห์", style = MaterialTheme.typography.labelLarge, color = StatusSafe)
                                    Text(res.modelUsed, fontFamily = MonoFontFamily, fontSize = 10.sp, color = TextMuted)
                                }
                                Text(res.summaryTh, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                if (res.immediateSafetyNoteTh.isNotBlank()) {
                                    Text(
                                        text = "ความปลอดภัย: ${res.immediateSafetyNoteTh}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusWarning
                                    )
                                }
                            }
                        }

                        res.predictions.forEachIndexed { idx, pred ->
                            val isSelected = selectedHotspotId == pred.hotspotId
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedHotspotId = pred.hotspotId
                                        xrayAlpha = 0.92f
                                    }
                                    .testTag("ai_prediction_$idx"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) RacingOrangeContainer else ChassisSurfaceHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) RacingOrange else ChassisOutline
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}. ${pred.partName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${pred.probabilityPct}%",
                                            fontFamily = DisplayFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            color = if (pred.probabilityPct >= 65) StatusCritical else RacingOrange
                                        )
                                    }
                                    Text(pred.reasoningTh, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "งบประมาณ: ${pred.estimatedCostThb}",
                                            fontFamily = MonoFontFamily,
                                            fontSize = 11.sp,
                                            color = StatusSafe
                                        )
                                        Surface(
                                            onClick = { openWebSearch(pred.searchQuery) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = ChassisSurface,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = "ค้นหาวิธีซ่อม", tint = TelemetryCyan, modifier = Modifier.size(16.dp))
                                                Text("ค้นหา", style = MaterialTheme.typography.labelSmall, color = TelemetryCyan)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
