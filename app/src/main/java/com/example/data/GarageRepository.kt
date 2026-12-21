package com.example.data

import com.example.domain.CamProfile
import com.example.domain.ClutchType
import com.example.domain.CoolingType
import com.example.domain.EcuType
import com.example.domain.EngineConfig
import com.example.domain.EnginePlatforms
import com.example.domain.ExhaustType
import com.example.domain.FuelType
import com.example.domain.PistonType
import com.example.domain.PortingLevel
import com.example.domain.RodType
import com.example.domain.ValveSpringType
import kotlinx.coroutines.flow.Flow

data class TuningPreset(
    val id: String,
    val title: String,
    val tag: String,
    val description: String,
    val config: EngineConfig
)

class GarageRepository(private val dao: SavedBuildDao) {
    val savedBuilds: Flow<List<SavedBuildEntity>> = dao.getAllBuilds()

    suspend fun saveBuild(build: SavedBuildEntity) {
        dao.insertBuild(build)
    }

    suspend fun deleteBuild(id: Int) {
        dao.deleteBuildById(id)
    }

    val presets: List<TuningPreset> = listOf(
        TuningPreset(
            id = "wave125_53_daily",
            title = "Wave 125i ปลาวาฬ (12–17) ลูก 53",
            tag = "ใช้งานทน",
            description = "สเต็ปยอดฮิตขี่ทำงาน รหัส K73 แซงง่าย ไม่ต้องคว้านแคร้ง",
            config = EngineConfig(
                platformId = EnginePlatforms.WAVE_125.id,
                modelYearId = "w125_2012_2017",
                boreMm = 53.0f,
                addedStrokeMm = 0f,
                pistonType = PistonType.HI_COMP_CAST,
                rodType = RodType.STOCK,
                addedValveMm = 0f,
                portingLevel = PortingLevel.STREET_MATCH,
                valveSpringType = ValveSpringType.STOCK,
                camProfile = CamProfile.STREET,
                throttleBodyMm = 26f,
                injectorCc = 140f,
                fuelType = FuelType.GAS_95,
                ecuType = EcuType.REMAP,
                rpmLimiter = 9800,
                exhaustType = ExhaustType.MUFFLER_MOD,
                coolingType = CoolingType.STOCK,
                clutchType = ClutchType.HEAVY_SPRING,
                headSpacerMm = 0f
            )
        ),
        TuningPreset(
            id = "wave125_56_s3",
            title = "Wave 125i LED (18–22) ลูก 56 ชัก 3",
            tag = "ขี่สนุก",
            description = "แรงบิดมาไว ขึ้นเขาสบาย เติม E20 ได้ ปลอดภัย",
            config = EngineConfig(
                platformId = EnginePlatforms.WAVE_125.id,
                modelYearId = "w125_2018_2022",
                boreMm = 56.0f,
                addedStrokeMm = 3.0f,
                pistonType = PistonType.FORGED_FLAT,
                rodType = RodType.FORGED_LONG_3,
                addedValveMm = 1.5f,
                portingLevel = PortingLevel.STREET_MATCH,
                valveSpringType = ValveSpringType.STIFF,
                camProfile = CamProfile.TOURING,
                throttleBodyMm = 28f,
                injectorCc = 180f,
                fuelType = FuelType.E20,
                ecuType = EcuType.REMAP,
                rpmLimiter = 10400,
                exhaustType = ExhaustType.MUFFLER_MOD,
                coolingType = CoolingType.OIL_COOLER,
                clutchType = ClutchType.HEAVY_SPRING,
                headSpacerMm = 1.0f
            )
        ),
        TuningPreset(
            id = "pcx150_k97_60",
            title = "PCX 150 (18–20 · K97) ลูก 60 มิล",
            tag = "สกู๊ตเตอร์ 2V",
            description = "eSP 2 วาล์ว รหัส K97 ขี่ทัวริ่งนุ่มแรงต้นดี",
            config = EngineConfig(
                platformId = EnginePlatforms.PCX_150.id,
                modelYearId = "pcx150_2018_2020",
                boreMm = 60.0f,
                addedStrokeMm = 0f,
                pistonType = PistonType.FORGED_FLAT,
                rodType = RodType.STOCK,
                addedValveMm = 0f,
                portingLevel = PortingLevel.STREET_MATCH,
                valveSpringType = ValveSpringType.STIFF,
                camProfile = CamProfile.STREET,
                throttleBodyMm = 30f,
                injectorCc = 185f,
                fuelType = FuelType.E20,
                ecuType = EcuType.REMAP,
                rpmLimiter = 10200,
                exhaustType = ExhaustType.MUFFLER_MOD,
                coolingType = CoolingType.STOCK,
                clutchType = ClutchType.HEAVY_SPRING,
                headSpacerMm = 0f
            )
        ),
        TuningPreset(
            id = "pcx160_63_e85",
            title = "PCX 160 (21–23 · K1Z) ลูก 63 E85",
            tag = "สกู๊ตเตอร์ 4V",
            description = "eSP+ 4 วาล์ว หม้อน้ำ ฟอร์จหัวนูน E85 รอบจัดปลายไหล",
            config = EngineConfig(
                platformId = EnginePlatforms.PCX_160.id,
                modelYearId = "pcx160_2021_2023",
                boreMm = 63.0f,
                addedStrokeMm = 0f,
                pistonType = PistonType.FORGED_DOME,
                rodType = RodType.FORGED_STD,
                addedValveMm = 1.0f,
                portingLevel = PortingLevel.STREET_MATCH,
                valveSpringType = ValveSpringType.STIFF,
                camProfile = CamProfile.TOURING,
                throttleBodyMm = 32f,
                injectorCc = 260f,
                fuelType = FuelType.E85,
                ecuType = EcuType.STANDALONE,
                rpmLimiter = 10800,
                exhaustType = ExhaustType.OPEN_RACE,
                coolingType = CoolingType.BIG_RADIATOR,
                clutchType = ClutchType.RACING_MULTI,
                headSpacerMm = 0.5f
            )
        ),
        TuningPreset(
            id = "wave125_59_s5_risk",
            title = "Wave 125i ลูก 59 ชัก 5 (ยังไม่ได้เก็บงาน!)",
            tag = "ทดสอบความเสี่ยง",
            description = "ลองสเปกแรงแต่ยังใช้อะไหล่เดิมหลายจุด เพื่อฝึกตรวจความเสี่ยง",
            config = EngineConfig(
                platformId = EnginePlatforms.WAVE_125.id,
                modelYearId = "w125_2012_2017",
                boreMm = 59.0f,
                addedStrokeMm = 5.0f,
                pistonType = PistonType.HI_COMP_CAST,
                rodType = RodType.STOCK,
                addedValveMm = 2.5f,
                portingLevel = PortingLevel.RACE_CNC,
                valveSpringType = ValveSpringType.STOCK,
                camProfile = CamProfile.RACE,
                throttleBodyMm = 24f,
                injectorCc = 125f,
                fuelType = FuelType.GAS_91,
                ecuType = EcuType.STANDALONE,
                rpmLimiter = 11400,
                exhaustType = ExhaustType.STOCK,
                coolingType = CoolingType.STOCK,
                clutchType = ClutchType.STOCK,
                headSpacerMm = 0f
            )
        ),
        TuningPreset(
            id = "cbr150_65_track",
            title = "CBR150R (16–25 · K56) ลูก 65 ชัก 3",
            tag = "เรซซิ่ง",
            description = "DOHC 4 วาล์ว รอบจัดจ้าน 12,600 RPM พร้อมชุดไทเทเนียม",
            config = EngineConfig(
                platformId = EnginePlatforms.CBR_150.id,
                modelYearId = "cbr150_2016_2025",
                boreMm = 65.0f,
                addedStrokeMm = 3.0f,
                pistonType = PistonType.FORGED_DOME,
                rodType = RodType.FORGED_LONG_3,
                addedValveMm = 2.0f,
                portingLevel = PortingLevel.RACE_CNC,
                valveSpringType = ValveSpringType.TITANIUM_DUAL,
                camProfile = CamProfile.RACE,
                throttleBodyMm = 36f,
                injectorCc = 340f,
                fuelType = FuelType.E85,
                ecuType = EcuType.STANDALONE,
                rpmLimiter = 12600,
                exhaustType = ExhaustType.TITANIUM_FULL,
                coolingType = CoolingType.BIG_RADIATOR,
                clutchType = ClutchType.RACING_MULTI,
                headSpacerMm = 1.0f
            )
        )
    )
}
