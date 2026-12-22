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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.CamProfile
import com.example.domain.ClutchType
import com.example.domain.CoolingType
import com.example.domain.EcuType
import com.example.domain.EngineConfig
import com.example.domain.EnginePhysicsCalculator
import com.example.domain.EnginePlatform
import com.example.domain.EnginePlatforms
import com.example.domain.ExhaustType
import com.example.domain.FuelType
import com.example.domain.PistonType
import com.example.domain.PortingLevel
import com.example.domain.RodType
import com.example.domain.ValveSpringType
import com.example.ui.components.CollapsibleTuningCard
import com.example.ui.components.EngineCutawayCanvas
import com.example.ui.components.OptionChipRow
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
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.domain.EcuCalibration
import com.example.domain.EcuLoadStrategy
import com.example.domain.EcuMapType
import com.example.hardware.BinFileInspector
import com.example.hardware.ConnectionTransport
import com.example.hardware.HardwareDeviceItem
import com.example.ui.viewmodel.MotoTuneUiState
import com.example.ui.viewmodel.TuneSubTab
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

@Composable
fun TuneScreen(
    uiState: MotoTuneUiState,
    onSelectSubTab: (TuneSubTab) -> Unit,
    onSelectPlatform: (EnginePlatform) -> Unit,
    onSelectModelYear: (com.example.domain.ModelYearVariant) -> Unit,
    onUpdateConfig: ((EngineConfig) -> EngineConfig) -> Unit,
    onResetStock: () -> Unit,
    onToggleEcuEnabled: (Boolean) -> Unit,
    onSelectEcuLoadStrategy: (EcuLoadStrategy) -> Unit,
    onUpdateEcuCell: (EcuMapType, Int, Int, Float) -> Unit,
    onToggleEcuCellLock: (EcuMapType, Int, Int) -> Unit,
    onClearAllEcuLocks: () -> Unit,
    onUndoEcu: () -> Unit,
    onRedoEcu: () -> Unit,
    onAutoTuneEcu: () -> Unit,
    onSmoothEcuMap: (EcuMapType) -> Unit,
    onTrimEcuMap: (EcuMapType, Float) -> Unit,
    onResetEcuMap: () -> Unit,
    onUpdateEcuCalibration: ((EcuCalibration) -> EcuCalibration) -> Unit,
    onBuildEcuCsv: (EcuMapType) -> String,
    onImportEcuCsv: (EcuMapType, String) -> Unit,
    onSelectDiagnosticTransport: (ConnectionTransport) -> Unit,
    onScanDiagnosticDevices: () -> Unit,
    onConnectDiagnosticDevice: (HardwareDeviceItem) -> Unit,
    onDisconnectDiagnostic: () -> Unit,
    onToggleObdPolling: () -> Unit,
    onReadDtcCodes: () -> Unit,
    onClearDtcCodes: () -> Unit,
    onSendHondaKlineInit: () -> Unit,
    onToggleLogRecording: () -> Unit,
    onClearRecordedLog: () -> Unit,
    onBuildDatalogCsv: () -> String,
    onLoadReplayCsv: (String, String) -> Unit,
    onSeekReplayIndex: (Int) -> Unit,
    onToggleReplayPlayback: () -> Unit,
    onInspectBinFile: (String, ByteArray) -> Unit,
    onNotify: (String) -> Unit,
    onGoToParts: () -> Unit,
    onGoToDyno: () -> Unit,
    onGoToRisks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sim = uiState.simulation
    val cfg = uiState.config
    val platform = sim.platform
    val context = LocalContext.current

    var expandedSection by remember { mutableStateOf("piston") }
    var pendingCsvContent by remember { mutableStateOf("") }
    var pendingImportMapType by remember { mutableStateOf(EcuMapType.FUEL_VE) }
    var pendingLogCsvContent by remember { mutableStateOf("") }

    fun readDisplayName(uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun readBoundedBytes(uri: Uri, maxBytes: Int): ByteArray? {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    out.write(buf, 0, read - (total - maxBytes))
                    return@use ByteArray(maxBytes + 1)
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null && pendingCsvContent.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingCsvContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onNotify("บันทึกไฟล์ตารางจูน CSV เรียบร้อยแล้ว")
            }.onFailure {
                onNotify("บันทึกไฟล์ CSV ไม่สำเร็จ")
            }
        }
    }

    val importMapCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                readBoundedBytes(uri, 512 * 1024)
            }.onSuccess { bytes ->
                if (bytes == null) {
                    onNotify("ไม่สามารถเปิดไฟล์ CSV ได้")
                } else if (bytes.size > 512 * 1024) {
                    onNotify("ไฟล์ CSV ใหญ่เกิน 512KB กรุณาเลือกไฟล์ตารางจูนที่ถูกต้อง")
                } else {
                    onImportEcuCsv(pendingImportMapType, bytes.toString(Charsets.UTF_8))
                }
            }.onFailure {
                onNotify("อ่านไฟล์ตาราง CSV ไม่สำเร็จ")
            }
        }
    }

    val saveLogCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null && pendingLogCsvContent.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingLogCsvContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onNotify("ส่งออกไฟล์ Datalog CSV เรียบร้อยแล้ว")
            }.onFailure {
                onNotify("ส่งออกไฟล์ Datalog CSV ไม่สำเร็จ")
            }
        }
    }

    val openReplayCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val name = readDisplayName(uri, "datalog.csv")
                val bytes = readBoundedBytes(uri, BinFileInspector.MAX_INSPECT_BYTES)
                name to bytes
            }.onSuccess { (name, bytes) ->
                if (bytes == null) {
                    onNotify("ไม่สามารถเปิดไฟล์ Log CSV ได้")
                } else if (bytes.size > BinFileInspector.MAX_INSPECT_BYTES) {
                    onNotify("ไฟล์ Log ใหญ่เกิน 2MB กรุณาแบ่งไฟล์ก่อนเปิด")
                } else {
                    onLoadReplayCsv(name, bytes.toString(Charsets.UTF_8))
                }
            }.onFailure {
                onNotify("อ่านไฟล์ Log CSV ไม่สำเร็จ")
            }
        }
    }

    fun handleBinUri(uri: Uri) {
        runCatching {
            val name = readDisplayName(uri, "ecu_dump.bin")
            val bytes = readBoundedBytes(uri, BinFileInspector.MAX_INSPECT_BYTES)
            name to bytes
        }.onSuccess { (name, bytes) ->
            when {
                bytes == null -> onNotify("ไม่สามารถเปิดไฟล์ .BIN ได้ กรุณาลองย้ายไฟล์ไว้ในโฟลเดอร์ Download")
                bytes.isEmpty() -> onNotify("ไฟล์ว่างเปล่า (0 bytes) ไม่สามารถตรวจสอบได้")
                else -> onInspectBinFile(name, bytes)
            }
        }.onFailure {
            onNotify("อ่านไฟล์ .BIN ไม่สำเร็จ")
        }
    }

    val pickBinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) handleBinUri(uri)
    }

    val pickBinFileManagerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            result.data?.data?.let { uri -> handleBinUri(uri) }
        }
    }

    val shareCsv: (EcuMapType) -> Unit = { type ->
        val csv = onBuildEcuCsv(type)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            this.type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "MotoTune ${platform.name} - ${type.label}")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        context.startActivity(Intent.createChooser(shareIntent, "แชร์ตารางจูน CSV"))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Banner Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                ) {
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
                                    0.0f to ObsidianBg.copy(alpha = 0.92f),
                                    0.46f to ObsidianBg.copy(alpha = 0.65f),
                                    0.78f to ObsidianBg.copy(alpha = 0.08f),
                                    1.0f to Color.Transparent
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = "MOTOTUNE LAB · ${platform.partPrefix}",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RacingOrange,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = platform.name,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "ปี ${platform.yearLabel} · ${platform.generationLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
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

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = RacingOrangeContainer,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, RacingOrange.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "${EnginePhysicsCalculator.format1(sim.displacementCc)} cc",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RacingOrange,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            val gainSign = if (sim.hpGainPct >= 0f) "+" else ""
                            Surface(
                                color = ChassisSurfaceHigh.copy(alpha = 0.9f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "${EnginePhysicsCalculator.format1(sim.peakHp)} HP ($gainSign${sim.hpGainPct.roundToInt()}%)",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TelemetryCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1.5 Sub-Tab Switcher: Engine Hardware | ECU Studio | Live OBD2 & K-Line
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(TuneSubTab.ENGINE, "เครื่องยนต์", "subtab_engine"),
                    Triple(TuneSubTab.ECU_STUDIO, "ECU Studio", "subtab_ecu"),
                    Triple(TuneSubTab.LIVE_OBD, "ต่อรถจริง", "subtab_obd")
                ).forEach { (tab, label, tag) ->
                    val selected = uiState.tuneSubTab == tab
                    Surface(
                        onClick = { onSelectSubTab(tab) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(tag),
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) RacingOrangeContainer else ChassisSurface,
                        border = BorderStroke(1.dp, if (selected) RacingOrange else ChassisOutline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) RacingOrange else TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (uiState.tuneSubTab == TuneSubTab.ECU_STUDIO) {
            item {
                EcuStudioSection(
                    uiState = uiState,
                    onToggleEnabled = onToggleEcuEnabled,
                    onSelectLoadStrategy = onSelectEcuLoadStrategy,
                    onUpdateCell = onUpdateEcuCell,
                    onToggleCellLock = onToggleEcuCellLock,
                    onClearAllLocks = onClearAllEcuLocks,
                    onUndo = onUndoEcu,
                    onRedo = onRedoEcu,
                    onAutoTune = onAutoTuneEcu,
                    onSmoothMap = onSmoothEcuMap,
                    onTrimMap = onTrimEcuMap,
                    onResetMap = onResetEcuMap,
                    onUpdateCalibration = onUpdateEcuCalibration,
                    onSaveCsv = { mapType ->
                        pendingCsvContent = onBuildEcuCsv(mapType)
                        val fileName = "mototune_${platform.id}_${mapType.name.lowercase()}.csv"
                        saveCsvLauncher.launch(fileName)
                    },
                    onImportCsv = { mapType ->
                        pendingImportMapType = mapType
                        importMapCsvLauncher.launch(arrayOf("text/*", "text/csv", "application/octet-stream"))
                    },
                    onShareCsv = shareCsv,
                    onGoToDyno = onGoToDyno
                )
            }
        }

        if (uiState.tuneSubTab == TuneSubTab.LIVE_OBD) {
            item {
                LiveObdSection(
                    session = uiState.liveDiagnostic,
                    onSelectTransport = onSelectDiagnosticTransport,
                    onScanDevices = onScanDiagnosticDevices,
                    onConnectDevice = onConnectDiagnosticDevice,
                    onDisconnect = onDisconnectDiagnostic,
                    onTogglePolling = onToggleObdPolling,
                    onReadDtc = onReadDtcCodes,
                    onClearDtc = onClearDtcCodes,
                    onSendHondaInit = onSendHondaKlineInit,
                    onToggleLogRecording = onToggleLogRecording,
                    onClearRecordedLog = onClearRecordedLog,
                    onExportLogCsv = {
                        pendingLogCsvContent = onBuildDatalogCsv()
                        saveLogCsvLauncher.launch("mototune_log_${platform.id}.csv")
                    },
                    onOpenReplayCsv = {
                        openReplayCsvLauncher.launch(arrayOf("text/*", "text/csv", "application/octet-stream"))
                    },
                    onSeekReplay = onSeekReplayIndex,
                    onToggleReplayPlay = onToggleReplayPlayback,
                    onPickBinFile = {
                        pickBinLauncher.launch(arrayOf("*/*"))
                    },
                    onPickBinViaFileManager = {
                        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                            putExtra(
                                Intent.EXTRA_MIME_TYPES,
                                arrayOf(
                                    "application/octet-stream",
                                    "application/x-binary",
                                    "application/macbinary",
                                    "application/x-bin",
                                    "*/*"
                                )
                            )
                            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                        }
                        runCatching {
                            pickBinFileManagerLauncher.launch(
                                Intent.createChooser(intent, "เลือกแอปจัดการไฟล์เพื่อเปิด .BIN")
                            )
                        }.onFailure {
                            pickBinLauncher.launch(arrayOf("*/*"))
                        }
                    },
                    onNotify = onNotify
                )
            }
        }

        if (uiState.tuneSubTab == TuneSubTab.ENGINE) {
        // 2. Engine Platform & Model Year Selector Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. เลือกรุ่นรถ (แยก PCX 150 / 160 ชัดเจน)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnginePlatforms.ALL.forEach { p ->
                        val selected = p.id == platform.id
                        Surface(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onSelectPlatform(p) }
                                .testTag("platform_${p.id}"),
                            color = if (selected) RacingOrangeContainer else ChassisSurface,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                1.dp,
                                if (selected) RacingOrange else ChassisOutline.copy(alpha = 0.7f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) RacingOrange else TextPrimary
                                )
                                Text(
                                    text = "${p.variants.size} โฉมปี · ${p.valvesCount}V",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }

                // Year / Generation Selector
                if (platform.variants.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "2. เลือกปีรถ / โฉมเครื่อง (${platform.name})",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Text(
                            text = "เช็คอะไหล่ตรงรุ่น →",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TelemetryCyan,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClick = onGoToParts)
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                                .testTag("tune_goto_parts_link")
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        platform.variants.forEach { variant ->
                            val yearSelected = variant.id == platform.modelYearId
                            Surface(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onSelectModelYear(variant) }
                                    .testTag("year_${variant.id}"),
                                color = if (yearSelected) com.example.ui.theme.StatusInfoBg else ChassisSurface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(
                                    1.dp,
                                    if (yearSelected) TelemetryCyan else ChassisOutline.copy(alpha = 0.7f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "ปี ${variant.yearRange}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (yearSelected) TelemetryCyan else TextPrimary
                                    )
                                    Text(
                                        text = "${variant.partPrefix} · ${String.format("%.1f", variant.stockBoreMm)}×${String.format("%.1f", variant.stockStrokeMm)}",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                    if (platform.highlightNote.isNotBlank()) {
                        Text(
                            text = "💡 ${platform.highlightNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // 3. Live Animated Engine Cutaway Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ChassisSurface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Engineering,
                                contentDescription = null,
                                tint = TelemetryCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "จำลองการทำงาน 4 จังหวะแบบสด",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "${cfg.rpmLimiter} RPM max",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = TextMuted
                        )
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

        // 4. Instant Telemetry Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryStatChip(
                    label = "ความจุ (CC)",
                    value = "${EnginePhysicsCalculator.format1(sim.displacementCc)}",
                    accent = RacingOrange,
                    subText = "เดิม ${EnginePhysicsCalculator.format1(sim.stockDisplacementCc)}",
                    modifier = Modifier.weight(1f)
                )
                TelemetryStatChip(
                    label = "แรงม้าสูงสุด",
                    value = "${EnginePhysicsCalculator.format1(sim.peakHp)} HP",
                    accent = TelemetryCyan,
                    subText = "@ ${sim.peakHpRpm}",
                    modifier = Modifier.weight(1f)
                )
                TelemetryStatChip(
                    label = "แรงบิด",
                    value = "${EnginePhysicsCalculator.format1(sim.peakTorqueNm)} Nm",
                    accent = TextPrimary,
                    subText = "0-100: ${EnginePhysicsCalculator.format1(sim.zeroToHundredSec)}s",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. Instant Risk Banner + Quick Dyno Button
        item {
            val (bg, fg, icon) = when {
                sim.hasCriticalRisk -> Triple(StatusCriticalBg, StatusCritical, Icons.Rounded.Warning)
                sim.warningCount > 0 -> Triple(StatusWarningBg, StatusWarning, Icons.Rounded.Warning)
                else -> Triple(StatusSafeBg, StatusSafe, Icons.Rounded.CheckCircle)
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable(onClick = onGoToRisks)
                    .testTag("risk_summary_banner"),
                color = bg,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, fg.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ความปลอดภัย ${sim.safetyScore}/100 · ${sim.compatibilityRating}",
                            style = MaterialTheme.typography.titleMedium,
                            color = fg
                        )
                        Text(
                            text = "วิกฤต ${sim.criticalCount} · ควรระวัง ${sim.warningCount} · แตะเพื่อดูวิธีแก้ไขอัตโนมัติ",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = RacingOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "ปรับแต่งสเปกและเลือกอะไหล่",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                Button(
                    onClick = onGoToDyno,
                    colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("quick_dyno_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "ไปไดโนเทส", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Tuning Module 1: Piston & Bore (with direct numeric input!)
        item {
            CollapsibleTuningCard(
                title = "ลูกสูบและขนาดเสื้อสูบ",
                subtitle = "พิมพ์เลขลูกสูบเองได้ · มีทรงหัวเรียบเดิม · ปะเก็น",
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = boreInputText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            boreInputText = clean
                        },
                        label = { Text("ใส่ขนาดลูกสูบเอง (mm)") },
                        singleLine = true,
                        isError = isInputError,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                        ),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RacingOrange,
                            unfocusedBorderColor = ChassisOutline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_bore_exact")
                    )
                    Button(
                        onClick = {
                            val parsed = boreInputText.toFloatOrNull()
                            if (parsed != null && parsed in 38f..95f) {
                                onUpdateConfig { it.copy(boreMm = parsed) }
                            }
                        },
                        enabled = !isInputError && boreInputText.toFloatOrNull() != null,
                        colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("apply_bore_exact_button")
                    ) {
                        Text("ใช้ค่านี้", style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Quick Offset Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0f to "เดิม", 1f to "+1 mm", 2f to "+2 mm", 3f to "+3 mm", 5f to "+5 mm", 7f to "+7 mm").forEach { (offset, label) ->
                        val targetBore = platform.stockBoreMm + offset
                        val active = kotlin.math.abs(cfg.boreMm - targetBore) < 0.05f
                        androidx.compose.material3.FilterChip(
                            selected = active,
                            onClick = { onUpdateConfig { it.copy(boreMm = targetBore) } },
                            label = { Text("$label (${String.format("%.1f", targetBore)})", style = MaterialTheme.typography.labelSmall) },
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RacingOrangeContainer,
                                selectedLabelColor = RacingOrange,
                                containerColor = ChassisSurfaceHigh,
                                labelColor = TextSecondary
                            ),
                            border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = ChassisOutline,
                                selectedBorderColor = RacingOrange
                            ),
                            modifier = Modifier.testTag("quick_bore_${offset.toInt()}")
                        )
                    }
                }

                TuningSliderRow(
                    label = "ปรับละเอียดด้วยสไลเดอร์",
                    valueText = "${EnginePhysicsCalculator.format1(cfg.boreMm)} mm",
                    value = cfg.boreMm.coerceIn(platform.stockBoreMm, platform.maxBoreMm + 3.0f),
                    range = platform.stockBoreMm..(platform.maxBoreMm + 3.0f),
                    step = 0.5f,
                    helperText = "เดิมโรงงาน ${EnginePhysicsCalculator.format1(platform.stockBoreMm)} mm · แคร้งรับสูงสุด ~${EnginePhysicsCalculator.format1(platform.maxBoreMm)} mm",
                    onValueChange = { v -> onUpdateConfig { it.copy(boreMm = v) } },
                    testTag = "slider_bore"
                )
                OptionChipRow(
                    label = "ทรงหัวลูกสูบและวัสดุ",
                    options = PistonType.entries,
                    selected = cfg.pistonType,
                    labelOf = { it.shortLabel },
                    onSelect = { p -> onUpdateConfig { it.copy(pistonType = p) } },
                    testTagPrefix = "piston_type"
                )
                Text(
                    text = cfg.pistonType.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                TuningSliderRow(
                    label = "รองปะเก็นตีนเสื้อ / ฝาสูบ",
                    valueText = "+${EnginePhysicsCalculator.format1(cfg.headSpacerMm)} mm",
                    value = cfg.headSpacerMm,
                    range = 0f..4.0f,
                    step = 0.5f,
                    helperText = "ช่วยลดกำลังอัดและเพิ่มระยะหลบวาล์วเมื่อยืดชักหรือใช้ลูกหัวนูน",
                    onValueChange = { v -> onUpdateConfig { it.copy(headSpacerMm = v) } },
                    testTag = "slider_spacer"
                )
            }
        }

        // Tuning Module 2: Crankshaft & Connecting Rod
        item {
            CollapsibleTuningCard(
                title = "ข้อเหวี่ยง ชัก และก้านสูบ",
                subtitle = "Stroke Extension · ความยาวและความเหนียวก้าน",
                summaryBadge = "ชัก +${EnginePhysicsCalculator.format1(cfg.addedStrokeMm)}",
                icon = Icons.Rounded.Settings,
                accent = TelemetryCyan,
                expanded = expandedSection == "crank",
                onToggle = { expandedSection = if (expandedSection == "crank") "" else "crank" },
                testTag = "section_crank"
            ) {
                OptionChipRow(
                    label = "ยืดชักข้อเหวี่ยง (Stroke)",
                    options = listOf(0f, 2f, 3f, 5f, 7f, 9f),
                    selected = cfg.addedStrokeMm,
                    labelOf = { if (it == 0f) "ชักเดิม" else "ชัก +${it.toInt()}" },
                    onSelect = { s -> onUpdateConfig { it.copy(addedStrokeMm = s) } },
                    testTagPrefix = "stroke_opt"
                )
                Text(
                    text = "ระยะชักรวม ${EnginePhysicsCalculator.format1(sim.totalStrokeMm)} mm · อัตราส่วน Rod/Stroke ${EnginePhysicsCalculator.format2(sim.rodToStrokeRatio)}",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = if (sim.rodToStrokeRatio < 1.54f) StatusWarning else TelemetryCyan
                )
                OptionChipRow(
                    label = "ก้านสูบ (Con-Rod)",
                    options = RodType.entries,
                    selected = cfg.rodType,
                    labelOf = { it.shortLabel },
                    onSelect = { r -> onUpdateConfig { it.copy(rodType = r) } },
                    testTagPrefix = "rod_type"
                )
                Text(
                    text = cfg.rodType.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Tuning Module 3: Head, Valves & Camshaft
        item {
            CollapsibleTuningCard(
                title = "ฝาสูบ วาล์ว และแคมชาร์ฟ",
                subtitle = "Valve Size · Porting · Cam Lift · Valve Spring",
                summaryBadge = cfg.camProfile.shortLabel,
                icon = Icons.Rounded.Bolt,
                accent = RacingOrange,
                expanded = expandedSection == "head",
                onToggle = { expandedSection = if (expandedSection == "head") "" else "head" },
                testTag = "section_head"
            ) {
                OptionChipRow(
                    label = "โปรไฟล์แคมชาร์ฟ",
                    options = CamProfile.entries,
                    selected = cfg.camProfile,
                    labelOf = { it.shortLabel },
                    onSelect = { c -> onUpdateConfig { it.copy(camProfile = c) } },
                    testTagPrefix = "cam_profile"
                )
                Text(
                    text = "Lift ${EnginePhysicsCalculator.format1(cfg.camProfile.liftMm)} mm · ${cfg.camProfile.durationDeg}° — ${cfg.camProfile.description}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                TuningSliderRow(
                    label = "ขยายขนาดวาล์วโต",
                    valueText = "+${EnginePhysicsCalculator.format1(cfg.addedValveMm)} mm",
                    value = cfg.addedValveMm,
                    range = 0f..4.0f,
                    step = 0.5f,
                    helperText = "วาล์วไอดีเดิม ${EnginePhysicsCalculator.format1(platform.stockIntakeValveMm)} mm (${platform.valvesCount} วาล์ว)",
                    onValueChange = { v -> onUpdateConfig { it.copy(addedValveMm = v) } },
                    testTag = "slider_valve"
                )
                OptionChipRow(
                    label = "งานขัดพอร์ตไอดี/ไอเสีย",
                    options = PortingLevel.entries,
                    selected = cfg.portingLevel,
                    labelOf = { it.shortLabel },
                    onSelect = { p -> onUpdateConfig { it.copy(portingLevel = p) } },
                    testTagPrefix = "porting_level"
                )
                OptionChipRow(
                    label = "สปริงวาล์ว",
                    options = ValveSpringType.entries,
                    selected = cfg.valveSpringType,
                    labelOf = { it.shortLabel },
                    onSelect = { s -> onUpdateConfig { it.copy(valveSpringType = s) } },
                    testTagPrefix = "spring_type"
                )
            }
        }

        // Tuning Module 4: Fuel, Throttle Body & Injector
        item {
            CollapsibleTuningCard(
                title = "ลิ้นเร่ง หัวฉีด และน้ำมัน",
                subtitle = "Throttle Body · Injector Flow · Fuel Octane",
                summaryBadge = "${cfg.injectorCc.roundToInt()} cc",
                icon = Icons.Rounded.LocalFireDepartment,
                accent = TelemetryCyan,
                expanded = expandedSection == "fuel",
                onToggle = { expandedSection = if (expandedSection == "fuel") "" else "fuel" },
                testTag = "section_fuel"
            ) {
                TuningSliderRow(
                    label = "ขนาดลิ้นเร่ง (Throttle Body)",
                    valueText = "${EnginePhysicsCalculator.format1(cfg.throttleBodyMm)} mm",
                    value = cfg.throttleBodyMm,
                    range = 22f..44f,
                    step = 1f,
                    helperText = "เดิมโรงงาน ${EnginePhysicsCalculator.format1(platform.stockThrottleBodyMm)} mm",
                    onValueChange = { v -> onUpdateConfig { it.copy(throttleBodyMm = v) } },
                    testTag = "slider_tb"
                )
                TuningSliderRow(
                    label = "อัตราจ่ายหัวฉีด (Injector)",
                    valueText = "${cfg.injectorCc.roundToInt()} cc/min",
                    value = cfg.injectorCc,
                    range = 100f..500f,
                    step = 10f,
                    helperText = "Duty Cycle ปัจจุบัน: ${sim.injectorDutyCyclePct.roundToInt()}% · AFR WOT ~${EnginePhysicsCalculator.format1(sim.estimatedAfrWot)}",
                    onValueChange = { v -> onUpdateConfig { it.copy(injectorCc = v) } },
                    testTag = "slider_injector"
                )
                OptionChipRow(
                    label = "ประเภทน้ำมันเชื้อเพลิง",
                    options = FuelType.entries,
                    selected = cfg.fuelType,
                    labelOf = { it.shortLabel },
                    onSelect = { f -> onUpdateConfig { it.copy(fuelType = f) } },
                    testTagPrefix = "fuel_type"
                )
            }
        }

        // Tuning Module 5: ECU & RPM Limiter
        item {
            CollapsibleTuningCard(
                title = "กล่อง ECU และรอบตัด",
                subtitle = "Ignition Map · AFR Tune · RPM Limiter",
                summaryBadge = "${cfg.rpmLimiter} RPM",
                icon = Icons.Rounded.Memory,
                accent = RacingOrange,
                expanded = expandedSection == "ecu",
                onToggle = { expandedSection = if (expandedSection == "ecu") "" else "ecu" },
                testTag = "section_ecu"
            ) {
                OptionChipRow(
                    label = "ระบบกล่อง ECU",
                    options = EcuType.entries,
                    selected = cfg.ecuType,
                    labelOf = { it.shortLabel },
                    onSelect = { e -> onUpdateConfig { it.copy(ecuType = e) } },
                    testTagPrefix = "ecu_type"
                )
                TuningSliderRow(
                    label = "รอบตัด (RPM Limiter)",
                    valueText = "${cfg.rpmLimiter} RPM",
                    value = cfg.rpmLimiter.toFloat(),
                    range = 8000f..14500f,
                    step = 200f,
                    helperText = "เรดไลน์เดิม ${platform.stockRedlineRpm} RPM · ความเร็วลูกสูบปัจจุบัน ${EnginePhysicsCalculator.format1(sim.meanPistonSpeedMs)} m/s",
                    onValueChange = { v -> onUpdateConfig { it.copy(rpmLimiter = v.roundToInt()) } },
                    testTag = "slider_rpm"
                )
            }
        }

        // Tuning Module 6: Exhaust, Cooling & Clutch
        item {
            CollapsibleTuningCard(
                title = "ท่อไอเสีย ระบบระบาย และคลัตช์",
                subtitle = "Exhaust Flow · Cooling · Torque Transfer",
                summaryBadge = cfg.exhaustType.shortLabel,
                icon = Icons.Rounded.Thermostat,
                accent = TelemetryCyan,
                expanded = expandedSection == "support",
                onToggle = { expandedSection = if (expandedSection == "support") "" else "support" },
                testTag = "section_support"
            ) {
                OptionChipRow(
                    label = "ท่อไอเสีย",
                    options = ExhaustType.entries,
                    selected = cfg.exhaustType,
                    labelOf = { it.shortLabel },
                    onSelect = { ex -> onUpdateConfig { it.copy(exhaustType = ex) } },
                    testTagPrefix = "exhaust_type"
                )
                OptionChipRow(
                    label = "ระบบระบายความร้อน",
                    options = CoolingType.entries,
                    selected = cfg.coolingType,
                    labelOf = { it.shortLabel },
                    onSelect = { c -> onUpdateConfig { it.copy(coolingType = c) } },
                    testTagPrefix = "cooling_type"
                )
                Text(
                    text = "อุณหภูมิพีคประเมิน: ~${sim.estimatedPeakTempC.roundToInt()} °C",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = if (sim.estimatedPeakTempC > 138f) StatusWarning else StatusSafe
                )
                OptionChipRow(
                    label = "ชุดคลัตช์ / ส่งกำลัง",
                    options = ClutchType.entries,
                    selected = cfg.clutchType,
                    labelOf = { it.shortLabel },
                    onSelect = { cl -> onUpdateConfig { it.copy(clutchType = cl) } },
                    testTagPrefix = "clutch_type"
                )
            }
        }
        } // end if TuneSubTab.ENGINE
    }
}
