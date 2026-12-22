package com.example.hardware

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * Lightweight foreground Android LocationManager GPS tracker.
 * Uses zero external dependencies and never requests background location.
 */
class RealGpsTracker(private val context: Context) {

    private val locationManager: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private var activeListener: LocationListener? = null

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isGpsEnabled(): Boolean {
        val lm = locationManager ?: return false
        return runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun start(
        onFix: (GpsFixInput) -> Unit,
        onProviderState: (String) -> Unit
    ): Result<Unit> {
        val lm = locationManager ?: return Result.failure(IllegalStateException("อุปกรณ์นี้ไม่รองรับ GPS"))
        if (!hasLocationPermission()) {
            return Result.failure(SecurityException("กรุณาอนุญาตสิทธิ์ตำแหน่ง GPS ก่อนใช้งาน"))
        }
        val gpsOn = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        if (!gpsOn) {
            return Result.failure(IllegalStateException("GPS ยังปิดอยู่ — กรุณาเปิดบริการตำแหน่ง (Location) ในตั้งค่ามือถือ"))
        }

        stop()
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                onFix(
                    GpsFixInput(
                        timeMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        latitude = location.latitude,
                        longitude = location.longitude,
                        speedMs = if (location.hasSpeed()) location.speed else 0f,
                        accuracyM = if (location.hasAccuracy()) location.accuracy else 99f,
                        hasSpeed = location.hasSpeed(),
                        altitudeM = if (location.hasAltitude()) location.altitude else null
                    )
                )
            }

            override fun onProviderDisabled(provider: String) {
                if (provider == LocationManager.GPS_PROVIDER) {
                    onProviderState("สัญญาณ GPS ถูกปิดในตั้งค่ามือถือ")
                }
            }

            override fun onProviderEnabled(provider: String) {
                if (provider == LocationManager.GPS_PROVIDER) {
                    onProviderState("เปิด GPS แล้ว กำลังค้นหาดาวเทียม...")
                }
            }
        }

        return runCatching {
            lm.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                200L,
                0f,
                listener,
                Looper.getMainLooper()
            )
            activeListener = listener
        }
    }

    fun stop() {
        val listener = activeListener ?: return
        runCatching { locationManager?.removeUpdates(listener) }
        activeListener = null
    }
}
