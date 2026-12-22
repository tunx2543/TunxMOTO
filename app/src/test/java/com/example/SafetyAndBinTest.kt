package com.example

import com.example.domain.EcuMapEngine
import com.example.domain.EcuMapType
import com.example.domain.EnginePlatforms
import com.example.hardware.BinFileInspector
import com.example.hardware.DataLogFrame
import com.example.hardware.DataloggerEngine
import com.example.hardware.LiveTelemetry
import com.example.hardware.SafetyGateLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyAndBinTest {

    @Test
    fun binFileInspector_detectsSizesChecksumsIdentifiersAndCorruptDump() {
        val rom128k = ByteArray(131_072) { (it * 37 + 13).toByte() }
        val tag = "KEIHIN 38770-K73-T61".toByteArray(Charsets.US_ASCII)
        System.arraycopy(tag, 0, rom128k, 256, tag.size)

        val result = BinFileInspector.inspect("wave125i_stock.bin", rom128k)
        assertEquals(131_072, result.sizeBytes)
        assertTrue(result.sizeCategory.contains("128 KB"))
        assertEquals(16, result.sha256Short.length)
        assertEquals(8, result.crc32Hex.length)
        assertEquals(4, result.additiveSum16Hex.length)
        assertEquals(2, result.complement8Hex.length)
        assertTrue(result.detectedIdentifiers.contains("38770-K73-T61"))
        assertTrue(result.detectedIdentifiers.contains("KEIHIN"))
        assertFalse(result.isSuspiciousDump)

        val blank64k = ByteArray(65_536) { 0xFF.toByte() }
        val blankResult = BinFileInspector.inspect("blank.bin", blank64k)
        assertTrue(blankResult.sizeCategory.contains("64 KB"))
        assertTrue(blankResult.isSuspiciousDump)
        assertEquals(100f, blankResult.ffBytePct, 0.01f)
    }

    @Test
    fun safetyGate_evaluatesBatteryAndTemperatureThresholdsAccurately() {
        val idle = DataloggerEngine.evaluateSafetyGate(LiveTelemetry(), isConnected = false)
        assertEquals(SafetyGateLevel.IDLE, idle.level)
        assertFalse(idle.blockWriteActions)

        val safe = DataloggerEngine.evaluateSafetyGate(
            LiveTelemetry(batteryVolts = 12.8f, ectC = 86f),
            isConnected = true
        )
        assertEquals(SafetyGateLevel.SAFE, safe.level)
        assertFalse(safe.blockWriteActions)

        val lowBattWarn = DataloggerEngine.evaluateSafetyGate(
            LiveTelemetry(batteryVolts = 12.1f, ectC = 86f),
            isConnected = true
        )
        assertEquals(SafetyGateLevel.WARNING, lowBattWarn.level)
        assertFalse(lowBattWarn.blockWriteActions)

        val hotWarn = DataloggerEngine.evaluateSafetyGate(
            LiveTelemetry(batteryVolts = 12.7f, ectC = 100f),
            isConnected = true
        )
        assertEquals(SafetyGateLevel.WARNING, hotWarn.level)
        assertFalse(hotWarn.blockWriteActions)

        val battLock = DataloggerEngine.evaluateSafetyGate(
            LiveTelemetry(batteryVolts = 11.5f, ectC = 84f),
            isConnected = true
        )
        assertEquals(SafetyGateLevel.CRITICAL_LOCK, battLock.level)
        assertTrue(battLock.blockWriteActions)

        val tempLock = DataloggerEngine.evaluateSafetyGate(
            LiveTelemetry(batteryVolts = 13.1f, ectC = 106f),
            isConnected = true
        )
        assertEquals(SafetyGateLevel.CRITICAL_LOCK, tempLock.level)
        assertTrue(tempLock.blockWriteActions)
    }

    @Test
    fun dataloggerCsv_roundTripsFramesCorrectly() {
        val input = listOf(
            DataLogFrame(0.0f, 1650, 0.0f, 82.0f, 34.0f, 41, 0, 14.5f, 13.4f, 0.45f),
            DataLogFrame(1.2f, 6400, 75.5f, 84.5f, 35.0f, 92, 68, 26.0f, 13.8f, 0.82f)
        )
        val csv = DataloggerEngine.exportLogCsv(input)
        val parsed = DataloggerEngine.parseLogCsv(csv)
        assertEquals(2, parsed.size)
        assertEquals(1650, parsed[0].rpm)
        assertEquals(6400, parsed[1].rpm)
        assertEquals(75.5f, parsed[1].tpsPct!!, 0.1f)
        assertEquals(13.8f, parsed[1].batteryVolts!!, 0.01f)
    }

    @Test
    fun cellLockAndDiffGrid_protectLockedCellsAcrossOperations() {
        val platform = EnginePlatforms.WAVE_125
        val cfg = EnginePlatforms.stockConfigFor(platform)
        val base = EcuMapEngine.defaultCalibration(platform, cfg, enabled = true)
        val lockedKey = EcuMapEngine.cellLockKey(EcuMapType.FUEL_VE, 2, 3)
        val lockedSet = setOf(lockedKey)
        val originalVal = base.fuelVeMap[2][3]

        // offsetGrid respects lock
        val trimmed = EcuMapEngine.offsetGrid(base.fuelVeMap, 5.0f, 45f, 145f, EcuMapType.FUEL_VE, lockedSet)
        assertEquals(originalVal, trimmed[2][3], 0.001f)
        assertEquals(base.fuelVeMap[0][0] + 5.0f, trimmed[0][0], 0.11f)

        // smoothMap respects lock
        val smoothed = EcuMapEngine.smoothMap(trimmed, 45f, 145f, EcuMapType.FUEL_VE, lockedSet)
        assertEquals(originalVal, smoothed[2][3], 0.001f)

        // autoTuneFuelMap respects lock
        val autoTuned = EcuMapEngine.autoTuneFuelMap(base, platform, cfg, lockedSet)
        assertEquals(originalVal, autoTuned.fuelVeMap[2][3], 0.001f)

        // diffGrid returns signed delta
        val diff = EcuMapEngine.diffGrid(trimmed, base.fuelVeMap)
        assertEquals(0.0f, diff[2][3], 0.001f)
        assertEquals(5.0f, diff[0][0], 0.11f)

        // importMapFromCsv respects lock
        val csv = EcuMapEngine.toCsv(base.copy(fuelVeMap = trimmed), EcuMapType.FUEL_VE, platform)
        val imported = DataloggerEngine.importMapFromCsv(csv, EcuMapType.FUEL_VE, base, lockedSet)
        assertTrue(imported.isSuccess)
        val merged = imported.getOrThrow()
        assertEquals(originalVal, merged[2][3], 0.001f)
        assertEquals(base.fuelVeMap[0][0] + 5.0f, merged[0][0], 0.11f)
    }
}
