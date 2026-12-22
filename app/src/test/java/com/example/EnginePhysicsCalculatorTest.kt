package com.example

import com.example.domain.CamProfile
import com.example.domain.EngineConfig
import com.example.domain.EnginePhysicsCalculator
import com.example.domain.EnginePlatforms
import com.example.domain.EcuType
import com.example.domain.FuelType
import com.example.domain.PartsCatalog
import com.example.domain.PistonType
import com.example.domain.RidingStance
import com.example.domain.RodType
import com.example.domain.SpeedTestSimulator
import com.example.domain.ValveSpringType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnginePhysicsCalculatorTest {

    @Test
    fun stockWave125_displacementAndSafetyAreAccurate() {
        val stock = EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125)
        val result = EnginePhysicsCalculator.calculate(stock)

        assertEquals(124.8f, result.displacementCc, 0.5f)
        assertFalse(result.hasCriticalRisk)
        assertTrue("Safety score should be high for stock build", result.safetyScore >= 88)
        assertEquals(7, result.assemblySteps.size)
        assertTrue(result.dynoCurve.isNotEmpty())
    }

    @Test
    fun flatTopOemPiston_raisesCompressionSlightlyOverStockCast() {
        val base = EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125)
        val stockRes = EnginePhysicsCalculator.calculate(base.copy(pistonType = PistonType.STOCK_CAST))
        val flatRes = EnginePhysicsCalculator.calculate(base.copy(pistonType = PistonType.FLAT_TOP_OEM))

        assertTrue(flatRes.staticCompressionRatio > stockRes.staticCompressionRatio)
        assertFalse(flatRes.hasCriticalRisk)
    }

    @Test
    fun speedTestSimulator_obeysDragAndWeightAndDistancePhysics() {
        val stockCfg = EnginePlatforms.stockConfigFor(EnginePlatforms.CBR_150)
        val sim = EnginePhysicsCalculator.calculate(stockCfg)
        val baseCond = SpeedTestSimulator.defaultConditionsFor(sim.platform)

        val upright = SpeedTestSimulator.simulate(sim, baseCond.copy(ridingStance = RidingStance.UPRIGHT))
        val tucked = SpeedTestSimulator.simulate(sim, baseCond.copy(ridingStance = RidingStance.FULL_TUCK))
        val heavyRider = SpeedTestSimulator.simulate(sim, baseCond.copy(riderWeightKg = 105f))

        assertTrue("Distances must be ordered", tucked.time200mSec < tucked.time400mSec && tucked.time400mSec < tucked.time1000mSec)
        assertTrue("Aero tuck should beat upright top speed", tucked.topSpeedKmh > upright.topSpeedKmh)
        assertTrue("Heavier rider should accelerate slower", heavyRider.time400mSec > upright.time400mSec)
        assertTrue("Should generate realistic telemetry samples", tucked.samples.size >= 15)
        assertEquals(tucked.topSpeedKmh * SpeedTestSimulator.SPEEDO_OVERREAD_FACTOR, tucked.topSpeedSpeedoKmh, 0.05f)

        val w125Sim = EnginePhysicsCalculator.calculate(EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125))
        val w125Speed = SpeedTestSimulator.simulate(w125Sim, SpeedTestSimulator.defaultConditionsFor(w125Sim.platform))
        assertTrue("Calibrated Wave 125i half-tuck should reach >= 100 km/h GPS (was ${w125Speed.topSpeedKmh})", w125Speed.topSpeedKmh >= 100f)
        assertTrue("Wave 125i 0-100 time should be populated", w125Speed.time0To100Sec != null)
        assertTrue("Speedometer readout should exceed GPS speed", w125Speed.topSpeedSpeedoKmh > w125Speed.topSpeedKmh)
    }

    @Test
    fun wave110Year2021_switchesToLongStrokeEngineAndDifferentParts() {
        val gen1 = EnginePlatforms.resolve(EnginePlatforms.WAVE_110.id, "w110_2011_2018")
        val smart = EnginePlatforms.resolve(EnginePlatforms.WAVE_110.id, "w110_2021_2025")

        assertEquals(50.0f, gen1.stockBoreMm, 0.01f)
        assertEquals(55.6f, gen1.stockStrokeMm, 0.01f)
        assertEquals(47.0f, smart.stockBoreMm, 0.01f)
        assertEquals(63.1f, smart.stockStrokeMm, 0.01f)

        val gen1Parts = PartsCatalog.partsForVariant("w110_2011_2018")
        val smartParts = PartsCatalog.partsForVariant("w110_2021_2025")
        assertTrue(gen1Parts.any { it.partCode.contains("K03") })
        assertFalse(smartParts.any { it.partCode == "13101-K03-H10" })
        assertTrue(smartParts.any { it.partCode == "13101-K1M-T00" })
    }

    @Test
    fun pcx150AndPcx160_haveSeparateSpecsAndNonConflictingOemParts() {
        val pcx150 = EnginePlatforms.resolve(EnginePlatforms.PCX_150.id, "pcx150_2018_2020")
        val pcx160 = EnginePlatforms.resolve(EnginePlatforms.PCX_160.id, "pcx160_2021_2023")

        assertEquals(2, pcx150.valvesCount)
        assertEquals(57.3f, pcx150.stockBoreMm, 0.01f)
        assertEquals(4, pcx160.valvesCount)
        assertEquals(60.0f, pcx160.stockBoreMm, 0.01f)

        val pcx150Parts = PartsCatalog.partsForVariant("pcx150_2018_2020")
        val pcx160Parts = PartsCatalog.partsForVariant("pcx160_2021_2023")
        assertTrue(pcx150Parts.any { it.partCode == "23100-K97-T01" })
        assertFalse(pcx150Parts.any { it.partCode == "13101-K1Z-T00" })
        assertTrue(pcx160Parts.any { it.partCode == "13101-K1Z-T00" })
    }

    @Test
    fun extremeBoreAndUndersizedFuel_triggersCriticalRisksAndAutoFixWorks() {
        val risky = EngineConfig(
            platformId = EnginePlatforms.WAVE_125.id,
            modelYearId = "w125_2012_2017",
            boreMm = 68.0f,
            addedStrokeMm = 5.0f,
            pistonType = PistonType.HI_COMP_CAST,
            rodType = RodType.STOCK,
            camProfile = CamProfile.RACE,
            valveSpringType = ValveSpringType.STOCK,
            injectorCc = 110f,
            fuelType = FuelType.GAS_91,
            ecuType = EcuType.STANDALONE,
            rpmLimiter = 12000
        )

        val before = EnginePhysicsCalculator.calculate(risky)
        assertTrue(before.hasCriticalRisk)
        assertTrue(before.risks.any { it.id == "bore_limit" })
        assertTrue(before.risks.any { it.id == "valve_float" })

        val boreRisk = before.risks.first { it.id == "bore_limit" }
        val fixedConfig = boreRisk.autoFix!!.apply(risky)
        val after = EnginePhysicsCalculator.calculate(fixedConfig)
        assertEquals(EnginePlatforms.WAVE_125.maxBoreMm, fixedConfig.boreMm, 0.01f)
        assertFalse(after.risks.any { it.id == "bore_limit" })
    }

    @Test
    fun meanPistonSpeed_matchesEngineeringFormula() {
        val cfg = EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125).copy(
            addedStrokeMm = 3.0f,
            rpmLimiter = 10000
        )
        val res = EnginePhysicsCalculator.calculate(cfg)
        val expected = (2f * (57.9f + 3.0f) * 10000f) / 60000f
        assertEquals(expected, res.meanPistonSpeedMs, 0.05f)
    }
}
