package com.example

import com.example.hardware.DtcCode
import com.example.hardware.LiveTelemetry
import com.example.hardware.SensorHealthEngine
import com.example.hardware.SensorHealthStatus
import com.example.hardware.TpsSweepState
import com.example.hardware.TpsVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SensorHealthEngineTest {

    @Test
    fun tpsSweep_smoothFullRange_passesWithZeroAnomalies() {
        var state = TpsSweepState(isRecording = true)
        val ramp = listOf(0f, 8f, 18f, 30f, 44f, 58f, 72f, 85f, 97f, 100f, 88f, 70f, 52f, 34f, 16f, 2f, 0f)
        ramp.forEach { state = SensorHealthEngine.recordTpsSample(state, it) }

        val result = SensorHealthEngine.finalizeTpsSweep(state)
        assertEquals(TpsVerdict.PASS, result.verdict)
        assertEquals(0, result.dropoutCount)
        assertEquals(0, result.jumpCount)
        assertEquals(0f, result.minPct!!, 0.01f)
        assertEquals(100f, result.maxPct!!, 0.01f)
    }

    @Test
    fun tpsSweep_dropoutDetected_marksFail() {
        var state = TpsSweepState(isRecording = true)
        listOf(0f, 15f, 32f, 48f, 62f, 0f, 65f, 82f, 95f).forEach {
            state = SensorHealthEngine.recordTpsSample(state, it)
        }
        val result = SensorHealthEngine.finalizeTpsSweep(state)
        assertEquals(TpsVerdict.FAIL, result.verdict)
        assertEquals(1, result.dropoutCount)
        assertTrue(result.samples[5].isDropoutAnomaly)
    }

    @Test
    fun tpsSweep_incompleteRangeOrHighIdle_marksWarn() {
        var state = TpsSweepState(isRecording = true)
        listOf(6f, 20f, 35f, 50f, 68f, 55f, 32f, 12f, 6f).forEach {
            state = SensorHealthEngine.recordTpsSample(state, it)
        }
        val result = SensorHealthEngine.finalizeTpsSweep(state)
        assertEquals(TpsVerdict.WARN, result.verdict)
    }

    @Test
    fun evaluateSensors_flagsFaultsFromLiveDataAndDtcCodes() {
        val tel = LiveTelemetry(
            rpm = 0,
            tpsPct = 1.2f,
            mapKpa = 100,
            ectC = 108f, // Overheat -> FAULT
            iatC = 34f,
            batteryVolts = 15.4f, // Overcharging -> FAULT
            o2Volts = 0.45f,
            stftPct = 12.5f // >10% -> FAULT
        )
        val dtcs = listOf(
            DtcCode("P0120", "MIL 8", "TPS fault", "Check TPS connector")
        )
        val summary = SensorHealthEngine.evaluateSensors(tel, dtcs, TpsSweepState())
        val byId = summary.items.associateBy { it.id }

        assertEquals(SensorHealthStatus.FAULT, byId["tps"]!!.status)
        assertEquals(SensorHealthStatus.OK, byId["map"]!!.status)
        assertEquals(SensorHealthStatus.FAULT, byId["ect"]!!.status)
        assertEquals(SensorHealthStatus.OK, byId["iat"]!!.status)
        assertEquals(SensorHealthStatus.FAULT, byId["battery"]!!.status)
        assertEquals(SensorHealthStatus.OK, byId["o2"]!!.status)
        assertEquals(SensorHealthStatus.FAULT, byId["trim"]!!.status)
        assertEquals(4, summary.faultCount)
    }
}
