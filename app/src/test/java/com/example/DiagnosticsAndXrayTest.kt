package com.example

import com.example.ai.XrayHotspots
import com.example.data.FuelEconomyCalculator
import com.example.data.FuelLogEntry
import com.example.hardware.BatteryAndCoolingEngine
import com.example.hardware.BatteryTestState
import com.example.hardware.BatteryVerdict
import com.example.hardware.CoolingFanTrackerState
import com.example.hardware.DiagnosticSessionState
import com.example.hardware.FreezeFrameSnapshot
import com.example.hardware.ObdProtocols
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsAndXrayTest {

    @Test
    fun batteryTest_healthyCrankAndCharge_passes() {
        var state = BatteryTestState(isRecording = true)
        listOf(12.6f, 12.6f, 10.6f, 10.8f, 13.9f, 14.2f, 14.1f).forEach { v ->
            state = BatteryAndCoolingEngine.recordBatterySample(state, v)
        }
        val finalized = BatteryAndCoolingEngine.finalizeBatteryTest(state)
        assertEquals(BatteryVerdict.PASS, finalized.verdict)
        assertEquals(12.6f, finalized.preStartVolts ?: 0f, 0.01f)
        assertEquals(10.6f, finalized.crankMinVolts ?: 0f, 0.01f)
        assertEquals(14.2f, finalized.peakChargeVolts ?: 0f, 0.01f)
    }

    @Test
    fun batteryTest_overcharge_fails() {
        var state = BatteryTestState(isRecording = true)
        listOf(12.5f, 12.5f, 14.5f, 15.6f, 15.4f).forEach { v ->
            state = BatteryAndCoolingEngine.recordBatterySample(state, v)
        }
        val finalized = BatteryAndCoolingEngine.finalizeBatteryTest(state)
        assertEquals(BatteryVerdict.FAIL, finalized.verdict)
    }

    @Test
    fun batteryTest_severeCrankDip_fails() {
        var state = BatteryTestState(isRecording = true)
        listOf(12.4f, 8.7f, 9.1f, 13.8f, 14.0f).forEach { v ->
            state = BatteryAndCoolingEngine.recordBatterySample(state, v)
        }
        val finalized = BatteryAndCoolingEngine.finalizeBatteryTest(state)
        assertEquals(BatteryVerdict.FAIL, finalized.verdict)
    }

    @Test
    fun coolingTracker_detectsOverheatAndFanCutIn() {
        var tracker = CoolingFanTrackerState()
        tracker = BatteryAndCoolingEngine.updateCoolingTracker(tracker, 92f)
        assertFalse(tracker.isOverheating)
        tracker = BatteryAndCoolingEngine.updateCoolingTracker(tracker, 103f)
        assertTrue(tracker.isOverheating)
        assertEquals(103f, tracker.peakEctC ?: 0f, 0.01f)
        tracker = BatteryAndCoolingEngine.updateCoolingTracker(tracker, 100f)
        assertFalse(tracker.isOverheating)
        assertEquals(103f, tracker.estimatedFanCutInC ?: 0f, 0.01f)
    }

    @Test
    fun mode02FreezeFrame_decodesStandardPids() {
        var ff = FreezeFrameSnapshot()
        // 42 0C 00 1F 40 -> (0x1F40) / 4 = 8000 / 4 = 2000 RPM
        ff = ObdProtocols.applyMode02Response(ff, "42 0C 00 1F 40")
        // 42 05 00 82 -> 130 - 40 = 90 C
        ff = ObdProtocols.applyMode02Response(ff, "42 05 00 82")
        // 42 11 00 80 -> 128 * 100 / 255 = 50.2%
        ff = ObdProtocols.applyMode02Response(ff, "42 11 00 80")
        // 42 0B 00 28 -> 40 kPa
        ff = ObdProtocols.applyMode02Response(ff, "42 0B 00 28")
        // 42 06 00 88 -> (136-128)*100/128 = +6.25%
        ff = ObdProtocols.applyMode02Response(ff, "42 06 00 88")
        // 42 0D 00 32 -> 50 km/h
        ff = ObdProtocols.applyMode02Response(ff, "42 0D 00 32")

        assertTrue(ff.hasAnyData)
        assertEquals(2000, ff.rpm)
        assertEquals(90f, ff.ectC ?: 0f, 0.01f)
        assertEquals(50.2f, ff.tpsPct ?: 0f, 0.2f)
        assertEquals(40, ff.mapKpa)
        assertEquals(6.25f, ff.stftPct ?: 0f, 0.05f)
        assertEquals(50, ff.speedKmh)
    }

    @Test
    fun expandedDtcDictionaryAndReport_includeMilAndHint() {
        val dtc = ObdProtocols.lookupDtc("P0121")
        assertEquals("MIL 8", dtc.milBlink)
        assertTrue(ObdProtocols.DTC_DICTIONARY.size >= 25)
        val report = ObdProtocols.buildDiagnosticReportText(
            bikeName = "Honda PCX 160",
            yearLabel = "2021–2024",
            session = DiagnosticSessionState(dtcCodes = listOf(dtc))
        )
        assertTrue(report.contains("Honda PCX 160"))
        assertTrue(report.contains("P0121"))
    }

    @Test
    fun xrayHotspots_coordinatesInBoundsAndMapDtcs() {
        assertTrue(XrayHotspots.ALL.size >= 10)
        XrayHotspots.ALL.forEach { spot ->
            assertTrue("${spot.id} x out of bounds", spot.x in 0.05f..0.95f)
            assertTrue("${spot.id} y out of bounds", spot.y in 0.05f..0.95f)
        }
        assertTrue("tps_injector" in XrayHotspots.hotspotIdsForDtc("P0120"))
        assertTrue("radiator_ect" in XrayHotspots.hotspotIdsForDtc("P0115"))
        assertTrue("exhaust_o2" in XrayHotspots.hotspotIdsForDtc("P0171"))
        assertTrue("battery_ecu" in XrayHotspots.hotspotIdsForDtc("P0560"))
    }

    @Test
    fun fuelEconomyCalculator_computesRealKmPerLAndThbPerKm() {
        val logs = listOf(
            FuelLogEntry(id = "1", odometerKm = 10000, liters = 5.0, pricePerLiter = 36.0, totalThb = 180.0),
            FuelLogEntry(id = "2", odometerKm = 10200, liters = 4.0, pricePerLiter = 36.0, totalThb = 144.0),
            FuelLogEntry(id = "3", odometerKm = 10420, liters = 4.4, pricePerLiter = 35.0, totalThb = 154.0)
        )
        val summary = FuelEconomyCalculator.summarize(logs)
        assertNotNull(summary.averageKmPerL)
        // Interval km = 420, interval liters = 4.0 + 4.4 = 8.4 -> 50.0 km/L
        assertEquals(50.0, summary.averageKmPerL ?: 0.0, 0.01)
        // Latest interval = 220 / 4.4 = 50.0 km/L
        assertEquals(50.0, summary.latestKmPerL ?: 0.0, 0.01)
        // Interval cost = 144 + 154 = 298 / 420 ≈ 0.71 THB/km
        assertEquals(298.0 / 420.0, summary.averageThbPerKm ?: 0.0, 0.01)
        assertEquals(478.0, summary.totalSpentThb, 0.01)
    }
}
