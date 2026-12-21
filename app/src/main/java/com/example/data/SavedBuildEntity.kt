package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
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

@Entity(tableName = "saved_builds")
data class SavedBuildEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val note: String,
    val platformId: String,
    val modelYearId: String,
    val boreMm: Float,
    val addedStrokeMm: Float,
    val pistonType: String,
    val rodType: String,
    val addedValveMm: Float,
    val portingLevel: String,
    val valveSpringType: String,
    val camProfile: String,
    val throttleBodyMm: Float,
    val injectorCc: Float,
    val fuelType: String,
    val ecuType: String,
    val rpmLimiter: Int,
    val exhaustType: String,
    val coolingType: String,
    val clutchType: String,
    val headSpacerMm: Float,
    val peakHp: Float,
    val displacementCc: Float,
    val safetyScore: Int,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toEngineConfig(): EngineConfig {
        val resolvedPlatform = EnginePlatforms.resolve(platformId, modelYearId)
        return EngineConfig(
            platformId = resolvedPlatform.id,
            modelYearId = resolvedPlatform.modelYearId,
            boreMm = boreMm,
            addedStrokeMm = addedStrokeMm,
            pistonType = enumOrDefault(pistonType, PistonType.STOCK_CAST),
            rodType = enumOrDefault(rodType, RodType.STOCK),
            addedValveMm = addedValveMm,
            portingLevel = enumOrDefault(portingLevel, PortingLevel.STOCK),
            valveSpringType = enumOrDefault(valveSpringType, ValveSpringType.STOCK),
            camProfile = enumOrDefault(camProfile, CamProfile.STOCK),
            throttleBodyMm = throttleBodyMm,
            injectorCc = injectorCc,
            fuelType = enumOrDefault(fuelType, FuelType.GAS_95),
            ecuType = enumOrDefault(ecuType, EcuType.STOCK),
            rpmLimiter = rpmLimiter,
            exhaustType = enumOrDefault(exhaustType, ExhaustType.STOCK),
            coolingType = enumOrDefault(coolingType, CoolingType.STOCK),
            clutchType = enumOrDefault(clutchType, ClutchType.STOCK),
            headSpacerMm = headSpacerMm
        )
    }

    companion object {
        fun fromConfig(
            name: String,
            note: String,
            config: EngineConfig,
            peakHp: Float,
            displacementCc: Float,
            safetyScore: Int
        ): SavedBuildEntity = SavedBuildEntity(
            name = name.trim(),
            note = note.trim(),
            platformId = config.platformId,
            modelYearId = config.modelYearId,
            boreMm = config.boreMm,
            addedStrokeMm = config.addedStrokeMm,
            pistonType = config.pistonType.name,
            rodType = config.rodType.name,
            addedValveMm = config.addedValveMm,
            portingLevel = config.portingLevel.name,
            valveSpringType = config.valveSpringType.name,
            camProfile = config.camProfile.name,
            throttleBodyMm = config.throttleBodyMm,
            injectorCc = config.injectorCc,
            fuelType = config.fuelType.name,
            ecuType = config.ecuType.name,
            rpmLimiter = config.rpmLimiter,
            exhaustType = config.exhaustType.name,
            coolingType = config.coolingType.name,
            clutchType = config.clutchType.name,
            headSpacerMm = config.headSpacerMm,
            peakHp = peakHp,
            displacementCc = displacementCc,
            safetyScore = safetyScore
        )

        private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T =
            runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
