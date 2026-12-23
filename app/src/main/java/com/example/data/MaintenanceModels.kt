package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class ServiceLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val partName: String = "",
    val category: String = "engine_oil",
    val mileageKm: Int = 0,
    val intervalKm: Int = 2000,
    val costThb: Double = 0.0,
    val note: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val nextDueKm: Int get() = mileageKm + intervalKm
}

@Keep
@IgnoreExtraProperties
data class FuelLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val odometerKm: Int = 0,
    val liters: Double = 0.0,
    val pricePerLiter: Double = 0.0,
    val totalThb: Double = 0.0,
    val fuelType: String = "แก๊สโซฮอล์ 95",
    val note: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class ServiceCategoryPreset(
    val key: String,
    val labelTh: String,
    val defaultIntervalKm: Int,
    val typicalCostThb: Int
)

object MaintenancePresets {
    val CATEGORIES: List<ServiceCategoryPreset> = listOf(
        ServiceCategoryPreset("engine_oil", "น้ำมันเครื่อง", 2000, 180),
        ServiceCategoryPreset("gear_oil", "น้ำมันเฟืองท้าย", 6000, 90),
        ServiceCategoryPreset("air_filter", "ไส้กรองอากาศ", 8000, 160),
        ServiceCategoryPreset("spark_plug", "หัวเทียน", 8000, 150),
        ServiceCategoryPreset("cvt_belt", "สายพาน CVT", 20000, 650),
        ServiceCategoryPreset("cvt_rollers", "เม็ดตุ้มแรงเหวี่ยง", 12000, 250),
        ServiceCategoryPreset("brake_pad", "ผ้าเบรกหน้า/หลัง", 10000, 280),
        ServiceCategoryPreset("coolant", "น้ำยาหล่อเย็น", 24000, 150),
        ServiceCategoryPreset("valve_check", "ตั้งระยะห่างวาล์ว", 12000, 400)
    )

    val FUEL_TYPES: List<String> = listOf(
        "แก๊สโซฮอล์ 95",
        "แก๊สโซฮอล์ 91",
        "E20",
        "เบนซิน 95"
    )

    fun labelForCategory(key: String): String =
        CATEGORIES.firstOrNull { it.key == key }?.labelTh ?: key
}

data class FuelEconomySummary(
    val latestKmPerL: Double? = null,
    val averageKmPerL: Double? = null,
    val averageThbPerKm: Double? = null,
    val totalSpentThb: Double = 0.0,
    val totalLiters: Double = 0.0,
    val totalDistanceKm: Int = 0
)

/**
 * Pure helper to calculate real fill-up fuel efficiency (km/L) and THB/km
 * from consecutive odometer fuel log entries sorted oldest→newest.
 */
object FuelEconomyCalculator {
    fun summarize(entries: List<FuelLogEntry>): FuelEconomySummary {
        if (entries.isEmpty()) return FuelEconomySummary()
        val sorted = entries.sortedBy { it.odometerKm }
        val totalSpent = sorted.sumOf { it.totalThb }
        val totalLiters = sorted.sumOf { it.liters }
        if (sorted.size < 2) {
            return FuelEconomySummary(
                totalSpentThb = totalSpent,
                totalLiters = totalLiters
            )
        }
        val intervals = sorted.zipWithNext().mapNotNull { (prev, curr) ->
            val deltaKm = curr.odometerKm - prev.odometerKm
            if (deltaKm > 0 && curr.liters > 0.0) {
                Triple(deltaKm, curr.liters, curr.totalThb)
            } else null
        }
        if (intervals.isEmpty()) {
            return FuelEconomySummary(
                totalSpentThb = totalSpent,
                totalLiters = totalLiters
            )
        }
        val sumKm = intervals.sumOf { it.first }
        val sumL = intervals.sumOf { it.second }
        val sumCost = intervals.sumOf { it.third }
        val last = intervals.last()
        return FuelEconomySummary(
            latestKmPerL = last.first / last.second,
            averageKmPerL = if (sumL > 0.0) sumKm / sumL else null,
            averageThbPerKm = if (sumKm > 0) sumCost / sumKm else null,
            totalSpentThb = totalSpent,
            totalLiters = totalLiters,
            totalDistanceKm = sumKm
        )
    }
}
