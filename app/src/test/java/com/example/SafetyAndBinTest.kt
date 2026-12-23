package com.example

import com.example.domain.EcuMapEngine
import com.example.domain.EcuMapType
import com.example.domain.EnginePlatforms
import com.example.hardware.DataLogFrame
import com.example.hardware.DataloggerEngine
import com.example.hardware.LiveTelemetry
import com.example.hardware.ObdProtocols
import com.example.hardware.SafetyGateLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyAndBinTest {

    @Test
    fun obdFuelAndTrimPids_decodeAndEnrichFuelEconomyAccurately() {
        var tel = LiveTelemetry()
        tel = ObdProtocols.applyMode01Response(tel, "41 06 88") // (136-128)*100/128 = +6.25%
        tel = ObdProtocols.applyMode01Response(tel, "41 07 7C") // (124-128)*100/128 = -3.125%
        tel = ObdProtocols.applyMode01Response(tel, "41 44 80 00", stoichAfr = 14.2f) // lambda 1.0 -> AFR 14.2
        tel = ObdProtocols.applyMode01Response(tel, "41 5E 00 1E") // 30/20 = 1.5 L/h
        tel = ObdProtocols.applyMode01Response(tel, "41 0D 3C") // 60 km/h

        assertEquals(6.25f, tel.stftPct!!, 0.05f)
        assertEquals(-3.125f, tel.ltftPct!!, 0.05f)
        assertEquals(1.0f, tel.lambdaRatio!!, 0.01f)
        assertEquals(14.2f, tel.commandedAfr!!, 0.05f)
        assertEquals(1.5f, tel.fuelRateLh!!, 0.01f)

        val enrichedDirect = DataloggerEngine.enrichFuelMetrics(tel, displacementCc = 156.9f, stoichAfr = 14.2f)
        assertEquals(1.5f, enrichedDirect.estimatedFuelRateLh!!, 0.01f)
        assertEquals(40.0f, enrichedDirect.estimatedKmPerL!!, 0.1f)

        // Fallback Speed-Density estimate when PID 015E is absent
        val sdInput = LiveTelemetry(rpm = 6000, mapKpa = 80, iatC = 32f, tpsPct = 50f, speedKmh = 60)
        val enrichedSd = DataloggerEngine.enrichFuelMetrics(sdInput, displacementCc = 124.9f, stoichAfr = 14.2f)
        assertTrue((enrichedSd.estimatedFuelRateLh ?: 0f) > 0.3f)
        assertTrue((enrichedSd.estimatedKmPerL ?: 0f) > 10f)

        // Offline stays null (never invents fake data)
        val offline = DataloggerEngine.enrichFuelMetrics(LiveTelemetry(), displacementCc = 124.9f)
        assertEquals(null, offline.estimatedFuelRateLh)
        assertEquals(null, offline.estimatedKmPerL)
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
            DataLogFrame(0.0f, 1650, 0.0f, 82.0f, 34.0f, 41, 0, 14.5f, 13.4f, 0.45f, stftPct = 1.6f, ltftPct = -0.8f, afr = 14.2f, fuelRateLh = 0.25f, kmPerL = null),
            DataLogFrame(1.2f, 6400, 75.5f, 84.5f, 35.0f, 92, 68, 26.0f, 13.8f, 0.82f, stftPct = 4.7f, ltftPct = -1.6f, afr = 13.5f, fuelRateLh = 1.65f, kmPerL = 41.2f)
        )
        val csv = DataloggerEngine.exportLogCsv(input)
        val parsed = DataloggerEngine.parseLogCsv(csv)
        assertEquals(2, parsed.size)
        assertEquals(1650, parsed[0].rpm)
        assertEquals(6400, parsed[1].rpm)
        assertEquals(75.5f, parsed[1].tpsPct!!, 0.1f)
        assertEquals(13.8f, parsed[1].batteryVolts!!, 0.01f)
        assertEquals(4.7f, parsed[1].stftPct!!, 0.1f)
        assertEquals(-1.6f, parsed[1].ltftPct!!, 0.1f)
        assertEquals(13.5f, parsed[1].afr!!, 0.05f)
        assertEquals(1.65f, parsed[1].fuelRateLh!!, 0.02f)
        assertEquals(41.2f, parsed[1].kmPerL!!, 0.1f)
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
