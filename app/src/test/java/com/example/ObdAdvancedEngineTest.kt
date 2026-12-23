package com.example

import com.example.hardware.AccelTimerPhase
import com.example.hardware.DiagnosticSessionState
import com.example.hardware.ObdAccelTimerState
import com.example.hardware.ObdAdvancedEngine
import com.example.hardware.ObdProtocols
import com.example.hardware.ReadinessInfo
import com.example.hardware.TrimWatchState
import com.example.hardware.VehicleInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdAdvancedEngineTest {

    @Test
    fun parseSupportedPids_decodes0100And0140Bitmasks() {
        // 41 00 BE 1F A8 13 -> includes 0x01, 0x03, 0x04, 0x05, 0x06, 0x07, 0x0C, 0x0D, 0x0E, 0x0F, 0x11, 0x14, 0x1C, 0x1F, 0x20
        val p00 = ObdProtocols.parseSupportedPids("41 00 BE 1F A8 13")
        assertTrue(0x05 in p00) // ECT
        assertTrue(0x0C in p00) // RPM
        assertTrue(0x0D in p00) // Speed
        assertTrue(0x11 in p00) // TPS
        assertTrue(0x06 in p00) // STFT
        assertTrue(0x07 in p00) // LTFT
        assertFalse(0x14 in p00) // 0xA8 = 1010 1000 (bit for 0x14 is 0)
        assertTrue(0x15 in p00)
        assertFalse(0x02 in p00)
        // Byte 2 covers 0x11..0x18: 0xB8 = 1011 1000 includes PID 0x14 (bit 4 = 0x10)
        assertTrue(0x14 in ObdProtocols.parseSupportedPids("41 00 BE 1F B8 13"))

        // 41 40 40 00 00 04 -> 0x42 (battery voltage), 0x5E (fuel rate)
        val p40 = ObdProtocols.parseSupportedPids("41 40 40 00 00 04")
        assertTrue(0x42 in p40)
        assertTrue(0x5E in p40)
    }

    @Test
    fun parseDtcResponseForMode_decodesPending47AndPermanent4A() {
        // Mode 07 response: 47 01 71 01 20 -> P0171, P0120
        val pending = ObdProtocols.parseDtcResponseForMode("47 01 71 01 20", 0x47)
        assertEquals(listOf("P0171", "P0120"), pending.map { it.code })

        // Mode 0A response: 4A 03 01 00 00 -> P0301
        val permanent = ObdProtocols.parseDtcResponseForMode("4A 03 01 00 00", 0x4A)
        assertEquals(listOf("P0301"), permanent.map { it.code })
    }

    @Test
    fun readiness0101AndDistance0131_flagsSuspiciousRecentClear() {
        // Byte A=0x00 (MIL off, 0 DTC), Byte B=0x17 (misfire/fuel/comp supported, misfire incomplete bit4=1), C=0x21 (cat+O2 supported), D=0x20 (O2 incomplete)
        var info = ObdProtocols.parseReadiness0101(ReadinessInfo(), "41 01 00 17 21 20")
        assertFalse(info.milOn)
        assertEquals(false, info.misfireReady)
        assertEquals(true, info.fuelReady)
        assertEquals(true, info.componentsReady)
        assertEquals(true, info.catalystReady)
        assertEquals(false, info.o2Ready)
        assertEquals(2, info.pendingMonitorCount)
        assertTrue(info.isSuspicious)

        // 41 31 00 14 -> 20 km since DTC cleared (< 50 km -> suspicious!)
        info = ObdProtocols.applyDistance0121Or0131(info, "41 31 00 14")
        assertEquals(20, info.distanceSinceClearKm)
        assertTrue(info.verdictTh.contains("เพิ่งลบโค้ดมา"))

        // 41 21 00 64 -> 100 km with MIL on
        info = ObdProtocols.applyDistance0121Or0131(info, "41 21 00 64")
        assertEquals(100, info.distanceWithMilKm)
    }

    @Test
    fun parseMode09Ascii_extractsVinAndCalId() {
        // "MLHKF12" in hex: 4D 4C 48 4B 46 31 32
        val vin = ObdProtocols.parseMode09Ascii("49 02 01 4D 4C 48 4B 46 31 32", 0x02)
        assertEquals("MLHKF12", vin)

        // "K1Z1" in hex: 4B 31 5A 31
        val calId = ObdProtocols.parseMode09Ascii("49 04 01 4B 31 5A 31", 0x04)
        assertEquals("K1Z1", calId)
    }

    @Test
    fun trimWatch_detectsLeanDriftRichDriftAndFlatO2() {
        var lean = TrimWatchState()
        repeat(5) {
            lean = ObdAdvancedEngine.updateTrimWatch(lean, stftPct = 10f, ltftPct = 8f, o2Volts = 0.4f, rpm = 1800)
        }
        assertTrue(lean.hasWarning)
        assertTrue(lean.warningTitleTh?.contains("บาง") == true)

        var rich = TrimWatchState()
        repeat(5) {
            rich = ObdAdvancedEngine.updateTrimWatch(rich, stftPct = -12f, ltftPct = -6f, o2Volts = 0.8f, rpm = 1800)
        }
        assertTrue(rich.hasWarning)
        assertTrue(rich.warningTitleTh?.contains("หนา") == true)

        var flatO2 = TrimWatchState()
        repeat(8) {
            flatO2 = ObdAdvancedEngine.updateTrimWatch(flatO2, stftPct = 1f, ltftPct = 0f, o2Volts = 0.45f, rpm = 1600)
        }
        assertTrue(flatO2.hasWarning)
        assertTrue(flatO2.warningTitleTh?.contains("O2 นิ่ง") == true)
    }

    @Test
    fun accelTimer_tracks0To60To80To100Correctly() {
        var s = ObdAccelTimerState(phase = AccelTimerPhase.ARMED)
        // Still stopped at 1 km/h -> stays ARMED
        s = ObdAdvancedEngine.onAccelSpeedSample(s, speedKmh = 1, nowMs = 1000L)
        assertEquals(AccelTimerPhase.ARMED, s.phase)

        // Launches at 5 km/h -> RUNNING, startMs = 2000L
        s = ObdAdvancedEngine.onAccelSpeedSample(s, speedKmh = 5, nowMs = 2000L)
        assertEquals(AccelTimerPhase.RUNNING, s.phase)
        assertNull(s.time0To60Sec)

        // Hits 60 km/h at +4.2s
        s = ObdAdvancedEngine.onAccelSpeedSample(s, speedKmh = 60, nowMs = 6200L)
        assertEquals(4.2f, s.time0To60Sec ?: 0f, 0.01f)
        assertEquals(AccelTimerPhase.RUNNING, s.phase)

        // Hits 82 km/h at +7.5s
        s = ObdAdvancedEngine.onAccelSpeedSample(s, speedKmh = 82, nowMs = 9500L)
        assertEquals(7.5f, s.time0To80Sec ?: 0f, 0.01f)

        // Hits 100 km/h at +11.8s -> DONE
        s = ObdAdvancedEngine.onAccelSpeedSample(s, speedKmh = 100, nowMs = 13800L)
        assertEquals(11.8f, s.time0To100Sec ?: 0f, 0.01f)
        assertEquals(AccelTimerPhase.DONE, s.phase)
        assertNotNull(s.time0To60Sec)
    }

    @Test
    fun diagnosticReport_includesMode09ReadinessAndExtendedDtcs() {
        val session = DiagnosticSessionState(
            vehicleInfo = VehicleInfo(vin = "MLHKF123456", calibrationId = "K1Z-TH01"),
            readiness = ReadinessInfo(distanceSinceClearKm = 25, misfireReady = false, checkedAtMs = 1000L),
            pendingDtcCodes = listOf(ObdProtocols.lookupDtc("P0171")),
            permanentDtcCodes = listOf(ObdProtocols.lookupDtc("P0301"))
        )
        val report = ObdProtocols.buildDiagnosticReportText("Honda PCX 160", "2021–2024", session)
        assertTrue(report.contains("MLHKF123456"))
        assertTrue(report.contains("K1Z-TH01"))
        assertTrue(report.contains("25 กม."))
        assertTrue(report.contains("Pending Mode 07"))
        assertTrue(report.contains("Permanent Mode 0A"))
    }
}
