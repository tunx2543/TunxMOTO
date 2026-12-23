package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.EnginePlatform
import com.example.domain.EnginePlatforms
import com.example.domain.ModelYearVariant
import com.example.hardware.ConnectionState
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.RacingOrangeContainer
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Slim persistent top header across all screens:
 * - Current section title on the left
 * - Live OBD2 status dot pill + Bike/Year bottom-sheet trigger on the right
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BikeSelectorTopBar(
    title: String,
    platform: EnginePlatform,
    connectionState: ConnectionState,
    onObdStatusClick: () -> Unit,
    onSelectPlatform: (EnginePlatform) -> Unit,
    onSelectModelYear: (ModelYearVariant) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSheet by remember { mutableStateOf(false) }
    val obdDotColor = when (connectionState) {
        ConnectionState.CONNECTED -> StatusSafe
        ConnectionState.CONNECTING -> TelemetryCyan
        ConnectionState.ERROR -> StatusCritical
        ConnectionState.DISCONNECTED -> TextMuted
    }
    val obdLabel = when (connectionState) {
        ConnectionState.CONNECTED -> "OBD"
        ConnectionState.CONNECTING -> "..."
        ConnectionState.ERROR -> "ERR"
        ConnectionState.DISCONNECTED -> "OFF"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // Compact OBD2 status indicator pill
            Surface(
                onClick = onObdStatusClick,
                shape = RoundedCornerShape(999.dp),
                color = ChassisSurface,
                border = BorderStroke(1.dp, if (connectionState == ConnectionState.CONNECTED) StatusSafe.copy(alpha = 0.6f) else ChassisOutline),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("topbar_obd_status")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(obdDotColor)
                    )
                    Text(
                        text = obdLabel,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (connectionState == ConnectionState.CONNECTED) StatusSafe else TextSecondary
                    )
                }
            }

            // Compact Bike / Year picker pill
            Surface(
                onClick = { showSheet = true },
                shape = RoundedCornerShape(999.dp),
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("topbar_bike_picker")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TwoWheeler,
                        contentDescription = "เลือกรุ่นรถ",
                        tint = RacingOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = platform.name.removePrefix("Honda ").removePrefix("Yamaha "),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = ChassisOutline.copy(alpha = 0.5f), thickness = 1.dp)
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
            containerColor = ChassisSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "เลือกรุ่นรถและปีโฉม",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "เลือกครั้งเดียว ใช้ร่วมกันได้ทุกหน้า (ตรวจรถ · X-Ray AI · จูน · อะไหล่)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(EnginePlatforms.ALL) { p ->
                        val isSelectedPlatform = p.id == platform.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelectedPlatform) ChassisSurfaceHigh else ObsidianBg,
                            border = BorderStroke(
                                1.dp,
                                if (isSelectedPlatform) RacingOrange else ChassisOutline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectPlatform(p)
                                            if (p.variants.size <= 1) showSheet = false
                                        }
                                        .testTag("sheet_platform_${p.id}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = p.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isSelectedPlatform) RacingOrange else TextPrimary
                                        )
                                        Text(
                                            text = "${p.valvesCount}V · เดิม ${String.format("%.1f×%.1f mm", p.stockBoreMm, p.stockStrokeMm)}",
                                            fontFamily = MonoFontFamily,
                                            fontSize = 11.sp,
                                            color = TextMuted
                                        )
                                    }
                                    if (isSelectedPlatform) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = "รุ่นที่เลือกอยู่",
                                            tint = RacingOrange
                                        )
                                    }
                                }

                                if (p.variants.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        p.variants.forEach { variant ->
                                            val yearSelected = isSelectedPlatform && variant.id == platform.modelYearId
                                            Surface(
                                                onClick = {
                                                    if (!isSelectedPlatform) {
                                                        onSelectPlatform(p)
                                                    }
                                                    onSelectModelYear(variant)
                                                    showSheet = false
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (yearSelected) StatusInfoBg else ChassisSurface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (yearSelected) TelemetryCyan else ChassisOutline
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("sheet_year_${variant.id}")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = variant.yearRange,
                                                        fontFamily = MonoFontFamily,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (yearSelected) TelemetryCyan else TextSecondary,
                                                        maxLines = 1
                                                    )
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
}

/**
 * Clean 2–4 option segmented sub-tab pill bar placed directly under the top header.
 */
@Composable
fun <T> SegmentedSubTabBar(
    items: List<Triple<T, String, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEach { (value, label, tag) ->
                val isSelected = value == selected
                Surface(
                    onClick = { onSelect(value) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) RacingOrangeContainer else Color.Transparent,
                    border = if (isSelected) BorderStroke(1.dp, RacingOrange.copy(alpha = 0.7f)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag(tag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) RacingOrange else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Quiet collapsible card that displays only 1-line title + status pill when collapsed,
 * keeping diagnostic screens calm and uncluttered.
 */
@Composable
fun CompactExpandCard(
    title: String,
    badgeText: String,
    badgeColor: Color,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ChassisSurface,
        border = BorderStroke(1.dp, if (expanded) badgeColor.copy(alpha = 0.55f) else ChassisOutline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag(testTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "ย่อ" else "ขยาย",
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = ChassisOutline.copy(alpha = 0.5f))
                    content()
                }
            }
        }
    }
}
