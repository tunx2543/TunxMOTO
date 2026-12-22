package com.example

import com.example.hardware.GpsDragEngine
import com.example.hardware.GpsFixInput
import com.example.hardware.GpsRunPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsDragEngineTest {

    @Test
    fun gpsDragEngine_autoLaunchesAndRecordsDragMilestonesAndCsv() {
        val engine = GpsDragEngine()
        engine.startTracking()
        assertEquals(GpsRunPhase.SEARCHING, engine.state.phase)

        // First accurate fix transitions SEARCHING -> ARMED
        val baseLat = 13.7563
        val baseLon = 100.5018
        engine.onFix(GpsFixInput(1000L, baseLat, baseLon, speedMs = 0f, accuracyM = 4.5f, hasSpeed = true, altitudeM = 5.0))
        assertEquals(GpsRunPhase.ARMED, engine.state.phase)

        // Noisy fix (> 25m) is rejected without corrupting phase or distance
        engine.onFix(GpsFixInput(1500L, baseLat + 0.01, baseLon, speedMs = 50f, accuracyM = 42f, hasSpeed = true))
        assertEquals(GpsRunPhase.ARMED, engine.state.phase)
        assertEquals(0f, engine.state.distanceM, 0.01f)

        // Implausible teleport speed spike (> 95 m/s) is dropped
        engine.onFix(GpsFixInput(2000L, baseLat + 0.05, baseLon, speedMs = 130f, accuracyM = 5f, hasSpeed = true))
        assertEquals(GpsRunPhase.ARMED, engine.state.phase)

        // Launch trigger: speed >= 2.5 km/h starts RUNNING
        engine.onFix(GpsFixInput(3000L, baseLat, baseLon, speedMs = 1.2f, accuracyM = 4f, hasSpeed = true, altitudeM = 5.0))
        assertEquals(GpsRunPhase.RUNNING, engine.state.phase)

        // Simulate realistic accelerating run northwards (~0.000009 deg lat ≈ 1 meter)
        var tMs = 3000L
        var lat = baseLat
        val degPerMeter = 1.0 / 111_111.0
        for (sec in 1..20) {
            tMs += 1000L
            val speedMs = (sec * 2.2f).coerceAtMost(31.0f) // peaks ~111.6 km/h
            lat += speedMs * degPerMeter
            engine.onFix(GpsFixInput(tMs, lat, baseLon, speedMs = speedMs, accuracyM = 4f, hasSpeed = true, altitudeM = 5.0))
        }

        val st = engine.state
        assertNotNull("Should record 0-60 km/h", st.time0To60Sec)
        assertNotNull("Should record 0-100 km/h", st.time0To100Sec)
        assertNotNull("Should record 60-100 km/h", st.time60To100Sec)
        assertNotNull("Should record 0-200m", st.time200mSec)
        assertNotNull("Should record 0-400m", st.time400mSec)
        assertTrue("Peak speed should exceed 100 km/h (was ${st.peakSpeedKmh})", st.peakSpeedKmh >= 100f)
        assertTrue("Should collect telemetry samples", st.samples.size >= 5)

        val csv = GpsDragEngine.exportCsv(st, "Wave 125i")
        assertTrue(csv.contains("MotoTune Real GPS Road Run Export"))
        assertTrue(csv.contains("time_s,speed_kmh,distance_m"))
    }
}
