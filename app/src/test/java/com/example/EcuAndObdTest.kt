package com.example

import com.example.domain.EcuMapEngine
import com.example.domain.EcuMapType
import com.example.domain.EnginePhysicsCalculator
import com.example.domain.EnginePlatforms
import com.example.domain.FuelType
import com.example.hardware.LiveTelemetry
import com.example.hardware.ObdProtocols
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EcuAndObdTest {

    @Test
    fun hondaKLineChecksum_matchesStandardFormula() {
        val header = listOf(0x72, 0x05, 0x71, 0x13)
        val cs = EcuMapEngine.calculateKLineChecksum(header)
        assertEquals(0x05, cs)

        val packet = ObdProtocols.buildHondaTableQuery(0x13)
        assertEquals("72 05 71 13 05", EcuMapEngine.formatHexPacket(packet))
    }

    @Test
    fun obdMode01AndDtcParsers_decodeRealHexResponsesAccurately() {
        var tel = LiveTelemetry()
        tel = ObdProtocols.applyMode01Response(tel, "41 0C 1A F8\r>")
        tel = ObdProtocols.applyMode01Response(tel, "41 05 7B")
        tel = ObdProtocols.applyMode01Response(tel, "41 42 33 90")
        tel = ObdProtocols.applyMode01Response(tel, "41 11 80")

        assertEquals(1726, tel.rpm)
        assertEquals(83f, tel.ectC!!, 0.1f)
        assertEquals(13.20f, tel.batteryVolts!!, 0.01f)
        assertEquals(50.2f, tel.tpsPct!!, 0.2f)

        val dtcs = ObdProtocols.parseDtcResponse("43 01 15 01 20 00 00")
        assertEquals(2, dtcs.size)
        assertEquals("P0115", dtcs[0].code)
        assertEquals("P0120", dtcs[1].code)
    }

    @Test
    fun ecuStudio_autoTuneSmoothCsvAndKnockRiskWorkCorrectly() {
        val platform = EnginePlatforms.resolve(EnginePlatforms.PCX_160.id, "pcx160_2021_2023")
        val cfg = EnginePlatforms.stockConfigFor(platform).copy(fuelType = FuelType.GAS_91)
        val cal = EcuMapEngine.defaultCalibration(platform, cfg, enabled = true)

        val autoTuned = EcuMapEngine.autoTuneFuelMap(cal, platform, cfg)
        assertEquals(1, autoTuned.autoTuneIterations)
        assertTrue(autoTuned.enabled)

        // Smoothing removes an artificial spike
        val spiked = EcuMapEngine.updateCell(cal.fuelVeMap, 3, 4, 140f, 45f, 145f)
        val smoothed = EcuMapEngine.smoothMap(spiked, 45f, 145f)
        assertTrue(smoothed[3][4] < spiked[3][4])

        // Excessive ignition advance on 91 octane triggers knock risk in EnginePhysicsCalculator
        val hotIgn = cal.ignitionMap.map { row -> row.map { 38.0f } }
        val knockResult = EnginePhysicsCalculator.calculate(cfg, cal.copy(ignitionMap = hotIgn))
        assertTrue(knockResult.ecuImpact!!.isKnockRisk)
        assertTrue(knockResult.risks.any { it.id == "ecu_knock_risk" })

        // CSV export contains header, platform name, and matrix values
        val csv = EcuMapEngine.toCsv(cal, EcuMapType.FUEL_VE, platform)
        assertTrue(csv.contains("MotoTune ECU Studio Export"))
        assertTrue(csv.contains("PCX 160"))
        assertFalse(csv.lines().size < 12)
    }
}
