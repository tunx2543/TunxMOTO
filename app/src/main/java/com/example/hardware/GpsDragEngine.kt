package com.example.hardware

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class GpsRunPhase(val label: String) {
    IDLE("ยังไม่เปิด GPS"),
    SEARCHING("กำลังค้นหาดาวเทียม..."),
    ARMED("พร้อมออกตัว (รอรถขยับ)"),
    RUNNING("กำลังจับเวลาจริง!"),
    FINISHED("จบการจับระยะ"),
    ERROR("GPS ไม่พร้อมใช้งาน")
}

data class GpsFixInput(
    val timeMs: Long,
    val latitude: Double,
    val longitude: Double,
    val speedMs: Float,
    val accuracyM: Float,
    val hasSpeed: Boolean,
    val altitudeM: Double? = null
)

data class GpsRunSample(
    val timeSec: Float,
    val speedKmh: Float,
    val distanceM: Float
)

data class GpsSessionState(
    val isTracking: Boolean = false,
    val phase: GpsRunPhase = GpsRunPhase.IDLE,
    val statusMessage: String = "กด \"เปิดจับ GPS จริง\" เพื่อเริ่มรับสัญญาณดาวเทียม (แนะนำใช้งานในพื้นที่โล่ง/ปิดเพื่อความปลอดภัย)",
    val liveSpeedKmh: Float = 0f,
    val peakSpeedKmh: Float = 0f,
    val accuracyM: Float? = null,
    val distanceM: Float = 0f,
    val elapsedSec: Float = 0f,
    val altitudeM: Double? = null,
    val slopePct: Float? = null,
    val time0To60Sec: Float? = null,
    val time0To100Sec: Float? = null,
    val time60To100Sec: Float? = null,
    val time200mSec: Float? = null,
    val trap200mKmh: Float? = null,
    val time400mSec: Float? = null,
    val trap400mKmh: Float? = null,
    val time1000mSec: Float? = null,
    val trap1000mKmh: Float? = null,
    val samples: List<GpsRunSample> = emptyList(),
    val fixCount: Int = 0
)

/**
 * Pure JVM state machine that processes real Android GPS fixes into accurate
 * road speed, distance, elevation slope, auto-launch trigger, and drag milestones.
 */
class GpsDragEngine {

    private var lastFix: GpsFixInput? = null
    private var startTimeMs: Long? = null
    private var lastSampleElapsedSec: Float = -1f

    var state: GpsSessionState = GpsSessionState()
        private set

    fun startTracking() {
        lastFix = null
        startTimeMs = null
        lastSampleElapsedSec = -1f
        state = GpsSessionState(
            isTracking = true,
            phase = GpsRunPhase.SEARCHING,
            statusMessage = "กำลังค้นหาสัญญาณ GPS จากดาวเทียม... (ควรอยู่ในที่โล่ง)"
        )
    }

    fun armLaunch() {
        startTimeMs = null
        lastSampleElapsedSec = -1f
        state = state.copy(
            phase = GpsRunPhase.ARMED,
            peakSpeedKmh = 0f,
            distanceM = 0f,
            elapsedSec = 0f,
            time0To60Sec = null,
            time0To100Sec = null,
            time60To100Sec = null,
            time200mSec = null,
            trap200mKmh = null,
            time400mSec = null,
            trap400mKmh = null,
            time1000mSec = null,
            trap1000mKmh = null,
            samples = emptyList(),
            statusMessage = "พร้อมแล้ว! พอบิดออกตัวเกิน 2.5 km/h ระบบจะเริ่มจับเวลาอัตโนมัติ"
        )
    }

    fun stopTracking(message: String = "หยุดรับสัญญาณ GPS แล้ว") {
        state = state.copy(
            isTracking = false,
            phase = if (state.distanceM >= 50f || state.peakSpeedKmh >= 10f) GpsRunPhase.FINISHED else GpsRunPhase.IDLE,
            liveSpeedKmh = 0f,
            statusMessage = message
        )
    }

    fun markError(message: String) {
        state = state.copy(
            isTracking = false,
            phase = GpsRunPhase.ERROR,
            statusMessage = message
        )
    }

    fun onFix(fix: GpsFixInput): GpsSessionState {
        // Always reflect latest GPS accuracy so rider knows lock quality
        if (fix.accuracyM > MAX_ACCEPTED_ACCURACY_M) {
            state = state.copy(
                accuracyM = fix.accuracyM,
                fixCount = state.fixCount + 1,
                statusMessage = "สัญญาณ GPS ยังไม่แม่นยำ (±${String.format("%.0f", fix.accuracyM)} ม.) กรุณาออกไปที่โล่ง"
            )
            return state
        }

        val prev = lastFix
        val dtSec = if (prev != null) ((fix.timeMs - prev.timeMs).coerceAtLeast(1L)) / 1000f else 0f
        val deltaDistM = if (prev != null) {
            haversineMeters(prev.latitude, prev.longitude, fix.latitude, fix.longitude)
        } else 0f

        // Compute true speed from Doppler chip reading when present, otherwise delta distance / time
        val rawSpeedMs = when {
            fix.hasSpeed && fix.speedMs >= 0f -> fix.speedMs
            prev != null && dtSec >= 0.05f -> deltaDistM / dtSec
            else -> 0f
        }

        // Filter out implausible GPS teleport spikes (> 342 km/h)
        if (rawSpeedMs > MAX_PLAUSIBLE_SPEED_MS) {
            return state
        }

        val speedKmh = if (rawSpeedMs < 0.45f) 0f else rawSpeedMs * 3.6f
        val slope = if (prev?.altitudeM != null && fix.altitudeM != null && deltaDistM >= 8f) {
            (((fix.altitudeM - prev.altitudeM) / deltaDistM) * 100.0).toFloat().coerceIn(-20f, 20f)
        } else state.slopePct

        lastFix = fix

        var nextPhase = state.phase
        var nextStatus = state.statusMessage
        var nextDist = state.distanceM
        var nextElapsed = state.elapsedSec
        var nextPeak = maxOf(state.peakSpeedKmh, speedKmh)
        var t60 = state.time0To60Sec
        var t100 = state.time0To100Sec
        var t60to100 = state.time60To100Sec
        var t200 = state.time200mSec
        var trap200 = state.trap200mKmh
        var t400 = state.time400mSec
        var trap400 = state.trap400mKmh
        var t1000 = state.time1000mSec
        var trap1000 = state.trap1000mKmh
        var nextSamples = state.samples

        when (state.phase) {
            GpsRunPhase.SEARCHING -> {
                nextPhase = GpsRunPhase.ARMED
                nextStatus = "ล็อกสัญญาณ GPS แล้ว (±${String.format("%.1f", fix.accuracyM)} ม.) — ออกตัวได้เลย!"
                nextPeak = 0f
                nextDist = 0f
                nextElapsed = 0f
            }
            GpsRunPhase.ARMED -> {
                if (speedKmh >= LAUNCH_SPEED_THRESHOLD_KMH) {
                    startTimeMs = fix.timeMs
                    lastSampleElapsedSec = 0f
                    nextPhase = GpsRunPhase.RUNNING
                    nextStatus = "กำลังจับเวลาจริง! รักษาความปลอดภัยและมองถนนเป็นหลัก"
                    nextDist = 0f
                    nextElapsed = 0f
                    nextPeak = speedKmh
                    nextSamples = listOf(GpsRunSample(0f, speedKmh, 0f))
                } else {
                    nextStatus = "ล็อก GPS แล้ว (±${String.format("%.1f", fix.accuracyM)} ม.) · รอรถออกตัว ≥ 2.5 km/h"
                }
            }
            GpsRunPhase.RUNNING -> {
                val startMs = startTimeMs ?: fix.timeMs
                nextElapsed = ((fix.timeMs - startMs).coerceAtLeast(0L)) / 1000f
                if (prev != null && speedKmh >= 1.5f && deltaDistM in 0f..120f) {
                    nextDist += deltaDistM
                }

                if (t60 == null && speedKmh >= 60f) t60 = nextElapsed
                if (t100 == null && speedKmh >= 100f) {
                    t100 = nextElapsed
                    if (t60 != null) t60to100 = (nextElapsed - t60).coerceAtLeast(0.01f)
                }
                if (t200 == null && nextDist >= 200f) {
                    t200 = nextElapsed
                    trap200 = speedKmh
                }
                if (t400 == null && nextDist >= 400f) {
                    t400 = nextElapsed
                    trap400 = speedKmh
                }
                if (t1000 == null && nextDist >= 1000f) {
                    t1000 = nextElapsed
                    trap1000 = speedKmh
                    nextPhase = GpsRunPhase.FINISHED
                    nextStatus = "ครบระยะ 1,000 ม. แล้ว! กด \"พร้อมออกตัว\" เพื่อรันรอบใหม่"
                }

                if (nextElapsed - lastSampleElapsedSec >= 0.2f || nextPhase == GpsRunPhase.FINISHED) {
                    lastSampleElapsedSec = nextElapsed
                    nextSamples = (nextSamples + GpsRunSample(nextElapsed, speedKmh, nextDist)).takeLast(450)
                }
            }
            else -> {
                // Keep monitoring live speed in FINISHED/IDLE state
            }
        }

        state = state.copy(
            phase = nextPhase,
            statusMessage = nextStatus,
            liveSpeedKmh = speedKmh,
            peakSpeedKmh = nextPeak,
            accuracyM = fix.accuracyM,
            distanceM = nextDist,
            elapsedSec = nextElapsed,
            altitudeM = fix.altitudeM ?: state.altitudeM,
            slopePct = slope,
            time0To60Sec = t60,
            time0To100Sec = t100,
            time60To100Sec = t60to100,
            time200mSec = t200,
            trap200mKmh = trap200,
            time400mSec = t400,
            trap400mKmh = trap400,
            time1000mSec = t1000,
            trap1000mKmh = trap1000,
            samples = nextSamples,
            fixCount = state.fixCount + 1
        )
        return state
    }

    companion object {
        const val MAX_ACCEPTED_ACCURACY_M = 25f
        const val LAUNCH_SPEED_THRESHOLD_KMH = 2.5f
        const val MAX_PLAUSIBLE_SPEED_MS = 95f // ~342 km/h sanity cap

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return (r * c).toFloat()
        }

        fun exportCsv(state: GpsSessionState, bikeLabel: String): String {
            val sb = StringBuilder()
            sb.appendLine("# MotoTune Real GPS Road Run Export")
            sb.appendLine("# Bike: $bikeLabel")
            sb.appendLine("# Peak GPS Speed: ${String.format("%.1f", state.peakSpeedKmh)} km/h")
            sb.appendLine("# 0-60: ${state.time0To60Sec?.let { String.format("%.2f", it) } ?: "-"} s")
            sb.appendLine("# 0-100: ${state.time0To100Sec?.let { String.format("%.2f", it) } ?: "-"} s")
            sb.appendLine("# 0-200m: ${state.time200mSec?.let { String.format("%.2f", it) } ?: "-"} s")
            sb.appendLine("# 0-400m: ${state.time400mSec?.let { String.format("%.2f", it) } ?: "-"} s")
            sb.appendLine("time_s,speed_kmh,distance_m")
            state.samples.forEach { s ->
                sb.appendLine("${String.format("%.2f", s.timeSec)},${String.format("%.1f", s.speedKmh)},${String.format("%.1f", s.distanceM)}")
            }
            return sb.toString()
        }
    }
}
