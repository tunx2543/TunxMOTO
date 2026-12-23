package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FuelEconomyCalculator
import com.example.data.FuelLogEntry
import com.example.data.LogStreamState
import com.example.data.MaintenancePresets
import com.example.data.MaintenanceRepository
import com.example.data.ServiceLogEntry
import com.example.firebase.GoogleSignInButton
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.signInWithGoogle
import com.example.firebase.signOutGoogle
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.RacingOrangeContainer
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusCriticalBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun ServiceAndFuelLogSection(
    onNotify: (String) -> Unit,
    forcedTab: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { MaintenanceRepository(context.applicationContext) }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(runCatching { Firebase.auth.currentUser }.getOrNull()) }
    var isSigningIn by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(context)?.let { currentUser = it }
        }
    }

    val user = currentUser
    if (user == null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = TelemetryCyan)
                    Text("สมุดซ่อมบำรุง & คำนวณค่าน้ำมัน (Cloud Sync)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(
                    text = "บันทึกประวัติเปลี่ยนน้ำมันเครื่อง สายพาน เม็ดตุ้ม ผ้าเบรก พร้อมคำนวณ km/L และบาท/กม. จริง เก็บปลอดภัยบนคลาวด์ไม่หายแม้เปลี่ยนเครื่อง",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                GoogleSignInButton(
                    isLoading = isSigningIn,
                    onClick = {
                        scope.launch {
                            isSigningIn = true
                            signInWithGoogle(context)
                                .onSuccess { signedIn ->
                                    currentUser = signedIn
                                    onNotify("เข้าสู่ระบบ ${signedIn.email ?: signedIn.displayName ?: "Google"} สำเร็จ")
                                }
                                .onFailure { err ->
                                    onNotify(err.message ?: "เข้าสู่ระบบไม่สำเร็จ")
                                }
                            isSigningIn = false
                        }
                    }
                )
            }
        }
        return
    }

    var retryKey by remember { mutableStateOf(0) }
    key(user.uid, retryKey) {
        val serviceState by remember(user.uid, retryKey) { repository.observeServiceLogs(user.uid) }
            .collectAsState(initial = LogStreamState(isLoading = true))
        val fuelState by remember(user.uid, retryKey) { repository.observeFuelLogs(user.uid) }
            .collectAsState(initial = LogStreamState(isLoading = true))
        val serviceLogs = serviceState.items
        val fuelLogs = fuelState.items
        val streamError = serviceState.errorMessage ?: fuelState.errorMessage
        val isLoading = serviceState.isLoading || fuelState.isLoading
        val fuelSummary = remember(fuelLogs) { FuelEconomyCalculator.summarize(fuelLogs) }
        val latestOdometer = remember(serviceLogs, fuelLogs) {
            maxOf(
                serviceLogs.maxOfOrNull { it.mileageKm } ?: 0,
                fuelLogs.maxOfOrNull { it.odometerKm } ?: 0
            )
        }

        var internalLogTab by remember { mutableStateOf("service") }
        val logTab = forcedTab ?: internalLogTab

        Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Signed-in Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = ChassisSurface,
                border = BorderStroke(1.dp, StatusSafe.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ซิงก์คลาวด์แล้ว", style = MaterialTheme.typography.labelSmall, color = StatusSafe)
                        Text(user.email ?: user.displayName ?: "Google Account", style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
                        Text("เลขไมล์ล่าสุดที่บันทึก: $latestOdometer กม.", fontFamily = MonoFontFamily, fontSize = 11.sp, color = TextMuted)
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                signOutGoogle(context)
                                currentUser = null
                                onNotify("ออกจากระบบแล้ว")
                            }
                        },
                        modifier = Modifier.height(48.dp).testTag("service_sign_out_btn")
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = "ออกจากระบบ", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ออก")
                    }
                }
            }

            // Tab Switcher (only shown when used standalone)
            if (forcedTab == null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { internalLogTab = "service" },
                        shape = RoundedCornerShape(12.dp),
                        color = if (logTab == "service") RacingOrangeContainer else ChassisSurface,
                        border = BorderStroke(1.dp, if (logTab == "service") RacingOrange else ChassisOutline),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("log_tab_service")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Rounded.Build, contentDescription = null, tint = if (logTab == "service") RacingOrange else TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ซ่อมบำรุง (${serviceLogs.size})", color = if (logTab == "service") RacingOrange else TextSecondary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Surface(
                        onClick = { internalLogTab = "fuel" },
                        shape = RoundedCornerShape(12.dp),
                        color = if (logTab == "fuel") RacingOrangeContainer else ChassisSurface,
                        border = BorderStroke(1.dp, if (logTab == "fuel") RacingOrange else ChassisOutline),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("log_tab_fuel")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Rounded.LocalGasStation, contentDescription = null, tint = if (logTab == "fuel") RacingOrange else TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("เติมน้ำมัน (${fuelLogs.size})", color = if (logTab == "fuel") RacingOrange else TextSecondary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (isLoading && streamError == null) {
                LinearProgressIndicator(
                    color = RacingOrange,
                    trackColor = ChassisSurfaceHigh,
                    modifier = Modifier.fillMaxWidth().height(3.dp)
                )
            }
            if (streamError != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("log_stream_error_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = StatusCriticalBg,
                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("โหลดข้อมูลจากคลาวด์ไม่สำเร็จ", style = MaterialTheme.typography.labelLarge, color = StatusCritical)
                            Text(streamError, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { retryKey++ },
                            modifier = Modifier.height(48.dp).testTag("log_retry_btn")
                        ) {
                            Text("ลองใหม่")
                        }
                    }
                }
            }

            if (logTab == "service") {
                ServiceLogEditorCard(
                    latestOdometer = latestOdometer,
                    onAdd = { name, cat, mileage, interval, cost, note ->
                        scope.launch {
                            repository.addServiceLog(name, cat, mileage, interval, cost, note)
                                .onSuccess { onNotify("บันทึกรายการซ่อม \"$name\" แล้ว") }
                                .onFailure { onNotify("บันทึกไม่สำเร็จ: ${it.message}") }
                        }
                    }
                )
                serviceLogs.forEach { entry ->
                    ServiceLogItemCard(
                        entry = entry,
                        currentOdometer = latestOdometer,
                        onDelete = {
                            scope.launch {
                                repository.deleteServiceLog(entry.id)
                                    .onSuccess { onNotify("ลบรายการแล้ว") }
                                    .onFailure { onNotify("ลบไม่สำเร็จ: ${it.message}") }
                            }
                        }
                    )
                }
                if (serviceLogs.isEmpty()) {
                    Text("ยังไม่มีประวัติซ่อมบำรุง — เพิ่มรายการแรกด้านบนได้เลย", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            } else {
                // Real Fuel Economy Summary Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = ChassisSurface,
                    border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.4f))
                ) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("เฉลี่ยจริง", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(
                                text = fuelSummary.averageKmPerL?.let { String.format("%.1f km/L", it) } ?: "—",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = StatusSafe
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ค่าน้ำมัน/กม.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(
                                text = fuelSummary.averageThbPerKm?.let { String.format("%.2f ฿", it) } ?: "—",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = RacingOrange
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("รวมจ่าย", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(
                                text = String.format("%.0f ฿", fuelSummary.totalSpentThb),
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = TelemetryCyan
                            )
                        }
                    }
                }

                FuelLogEditorCard(
                    latestOdometer = latestOdometer,
                    onAdd = { odo, liters, ppl, total, fuelType, note ->
                        scope.launch {
                            repository.addFuelLog(odo, liters, ppl, total, fuelType, note)
                                .onSuccess { onNotify("บันทึกการเติมน้ำมันแล้ว") }
                                .onFailure { onNotify("บันทึกไม่สำเร็จ: ${it.message}") }
                        }
                    }
                )
                fuelLogs.forEach { entry ->
                    FuelLogItemCard(
                        entry = entry,
                        onDelete = {
                            scope.launch {
                                repository.deleteFuelLog(entry.id)
                                    .onSuccess { onNotify("ลบรายการเติมน้ำมันแล้ว") }
                                    .onFailure { onNotify("ลบไม่สำเร็จ: ${it.message}") }
                            }
                        }
                    )
                }
                if (fuelLogs.isEmpty()) {
                    Text("บันทึกการเติมน้ำมันอย่างน้อย 2 ครั้ง (ใส่เลขไมล์จริง) เพื่อคำนวณ km/L และบาท/กม.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun ServiceLogEditorCard(
    latestOdometer: Int,
    onAdd: (name: String, category: String, mileageKm: Int, intervalKm: Int, costThb: Double, note: String) -> Unit
) {
    var selectedPreset by remember { mutableStateOf(MaintenancePresets.CATEGORIES.first()) }
    var mileageText by remember { mutableStateOf(if (latestOdometer > 0) latestOdometer.toString() else "") }
    LaunchedEffect(latestOdometer) {
        if (mileageText.isBlank() && latestOdometer > 0) {
            mileageText = latestOdometer.toString()
        }
    }
    var intervalText by remember(selectedPreset) { mutableStateOf(selectedPreset.defaultIntervalKm.toString()) }
    var costText by remember(selectedPreset) { mutableStateOf(selectedPreset.typicalCostThb.toString()) }
    var noteText by remember { mutableStateOf("") }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("เพิ่มรายการเปลี่ยน/เช็คอะไหล่", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MaintenancePresets.CATEGORIES.forEach { preset ->
                    FilterChip(
                        selected = preset.key == selectedPreset.key,
                        onClick = { selectedPreset = preset },
                        label = { Text(preset.labelTh, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RacingOrangeContainer,
                            selectedLabelColor = RacingOrange,
                            containerColor = ChassisSurfaceHigh,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = mileageText,
                    onValueChange = { mileageText = it.filter(Char::isDigit) },
                    label = { Text("เลขไมล์ (กม.)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RacingOrange, unfocusedBorderColor = ChassisOutline),
                    modifier = Modifier.weight(1f).testTag("service_mileage_input")
                )
                OutlinedTextField(
                    value = intervalText,
                    onValueChange = { intervalText = it.filter(Char::isDigit) },
                    label = { Text("รอบเปลี่ยน (กม.)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RacingOrange, unfocusedBorderColor = ChassisOutline),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("ราคา (บาท)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RacingOrange, unfocusedBorderColor = ChassisOutline),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("หมายเหตุ/ร้าน") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RacingOrange, unfocusedBorderColor = ChassisOutline),
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = {
                    val m = mileageText.toIntOrNull() ?: return@Button
                    val iv = (intervalText.toIntOrNull() ?: selectedPreset.defaultIntervalKm).coerceAtLeast(500)
                    val c = costText.toDoubleOrNull() ?: 0.0
                    onAdd(selectedPreset.labelTh, selectedPreset.key, m, iv, c, noteText)
                    noteText = ""
                },
                enabled = mileageText.toIntOrNull() != null,
                colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("service_add_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("บันทึกรายการซ่อม")
            }
            if (mileageText.toIntOrNull() == null) {
                Text(
                    text = "กรุณากรอกเลขไมล์ปัจจุบันก่อนกดบันทึก",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun ServiceLogItemCard(
    entry: ServiceLogEntry,
    currentOdometer: Int,
    onDelete: () -> Unit
) {
    val kmUsed = (currentOdometer - entry.mileageKm).coerceAtLeast(0)
    val remaining = entry.nextDueKm - currentOdometer
    val progress = (kmUsed.toFloat() / entry.intervalKm.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        remaining <= 0 -> StatusCritical
        remaining <= (entry.intervalKm * 0.2f) -> StatusWarning
        else -> StatusSafe
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.partName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = "เปลี่ยนที่ ${entry.mileageKm} กม. · ครบกำหนด ${entry.nextDueKm} กม. · ${String.format("%.0f ฿", entry.costThb)}",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_service_${entry.id}")) {
                    Icon(Icons.Rounded.Delete, contentDescription = "ลบรายการซ่อม", tint = TextMuted)
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                color = barColor,
                trackColor = ChassisSurfaceHigh,
                modifier = Modifier.fillMaxWidth().height(6.dp)
            )
            Text(
                text = if (remaining <= 0) "เลยกำหนดแล้ว ${-remaining} กม.!" else "เหลืออีก $remaining กม.",
                style = MaterialTheme.typography.labelSmall,
                color = barColor
            )
            if (entry.note.isNotBlank()) {
                Text(entry.note, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }
    }
}

@Composable
private fun FuelLogEditorCard(
    latestOdometer: Int,
    onAdd: (odo: Int, liters: Double, pricePerLiter: Double, totalThb: Double, fuelType: String, note: String) -> Unit
) {
    var odoText by remember { mutableStateOf(if (latestOdometer > 0) latestOdometer.toString() else "") }
    LaunchedEffect(latestOdometer) {
        if (odoText.isBlank() && latestOdometer > 0) {
            odoText = latestOdometer.toString()
        }
    }
    var litersText by remember { mutableStateOf("") }
    var totalText by remember { mutableStateOf("") }
    var selectedFuel by remember { mutableStateOf(MaintenancePresets.FUEL_TYPES.first()) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("บันทึกเติมน้ำมัน", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MaintenancePresets.FUEL_TYPES.forEach { fuel ->
                    FilterChip(
                        selected = fuel == selectedFuel,
                        onClick = { selectedFuel = fuel },
                        label = { Text(fuel, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RacingOrangeContainer,
                            selectedLabelColor = RacingOrange,
                            containerColor = ChassisSurfaceHigh,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = odoText,
                    onValueChange = { odoText = it.filter(Char::isDigit) },
                    label = { Text("เลขไมล์ (กม.)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RacingOrange, unfocusedBorderColor = ChassisOutline),
                    modifier = Modifier.weight(1f).testTag("fuel_odo_input")
                )
                OutlinedTextField(
                    value = litersText,
                    onValueChange = { litersText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("จำนวนลิตร") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RacingOrange, unfocusedBorderColor = ChassisOutline),
                    modifier = Modifier.weight(1f).testTag("fuel_liters_input")
                )
            }
            OutlinedTextField(
                value = totalText,
                onValueChange = { totalText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("ยอดเงินที่จ่าย (บาท)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RacingOrange, unfocusedBorderColor = ChassisOutline),
                modifier = Modifier.fillMaxWidth().testTag("fuel_total_input")
            )
            val odo = odoText.toIntOrNull()
            val liters = litersText.toDoubleOrNull()
            val total = totalText.toDoubleOrNull()
            Button(
                onClick = {
                    if (odo != null && liters != null && liters > 0.0 && total != null && total >= 0.0) {
                        val ppl = total / liters
                        onAdd(odo, liters, ppl, total, selectedFuel, "")
                        litersText = ""
                        totalText = ""
                    }
                },
                enabled = odo != null && liters != null && liters > 0.0 && total != null,
                colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fuel_add_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("บันทึกการเติมน้ำมัน")
            }
            if (odo == null || liters == null || liters <= 0.0 || total == null) {
                Text(
                    text = "กรุณากรอกเลขไมล์ จำนวนลิตร (มากกว่า 0) และยอดเงินที่จ่ายให้ครบ",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun FuelLogItemCard(
    entry: FuelLogEntry,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${entry.odometerKm} กม. · ${entry.fuelType}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = String.format("%.2f ลิตร · %.0f ฿ (%.2f ฿/ลิตร)", entry.liters, entry.totalThb, entry.pricePerLiter),
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_fuel_${entry.id}")) {
                Icon(Icons.Rounded.Delete, contentDescription = "ลบรายการเติมน้ำมัน", tint = TextMuted)
            }
        }
    }
}
