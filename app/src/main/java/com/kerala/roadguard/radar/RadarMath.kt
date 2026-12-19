package com.kerala.roadguard.radar

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class BoundingBox(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double
)

object RadarMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val SPEED_SCALED_LOOKAHEAD_SECONDS = 18.0
    private const val MIN_LOOKAHEAD_METERS = 300.0
    private const val MAX_LOOKAHEAD_METERS = 700.0

    /**
     * Great-circle distance in meters between two WGS84 coordinates.
     */
    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaPhi = Math.toRadians(lat2 - lat1)
        val deltaLambda = Math.toRadians(lon2 - lon1)

        val sinHalfPhi = sin(deltaPhi / 2.0)
        val sinHalfLambda = sin(deltaLambda / 2.0)
        val a = (sinHalfPhi * sinHalfPhi) +
            cos(phi1) * cos(phi2) * (sinHalfLambda * sinHalfLambda)
        return 2.0 * EARTH_RADIUS_METERS * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    /**
     * Initial forward azimuth (bearing) from point 1 to point 2 in degrees [0.0, 360.0).
     */
    fun bearingDegrees(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaLambda = Math.toRadians(lon2 - lon1)

        val y = sin(deltaLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
        val rawDegrees = Math.toDegrees(atan2(y, x))
        return ((rawDegrees % 360.0) + 360.0) % 360.0
    }

    /**
     * Smallest angular separation between two compass bearings, normalized to [0.0, 180.0].
     */
    fun angularDeltaDegrees(heading: Double, targetBearing: Double): Double {
        val normalizedHeading = ((heading % 360.0) + 360.0) % 360.0
        val normalizedTarget = ((targetBearing % 360.0) + 360.0) % 360.0
        val diff = kotlin.math.abs(normalizedHeading - normalizedTarget)
        return if (diff > 180.0) 360.0 - diff else diff
    }

    /**
     * Alert trigger radius in meters based on the configured radius mode and current speed.
     * In [AlertRadiusMode.SPEED_SCALED], computes an 18-second lookahead clamped to 300–700 m.
     */
    fun computeAlertRadiusMeters(speedKmh: Float, mode: AlertRadiusMode): Double {
        return when (mode) {
            AlertRadiusMode.FIXED_300M -> 300.0
            AlertRadiusMode.FIXED_500M -> 500.0
            AlertRadiusMode.SPEED_SCALED -> {
                val safeSpeedKmh = speedKmh.coerceAtLeast(0f).toDouble()
                val speedMps = safeSpeedKmh / 3.6
                val lookahead = speedMps * SPEED_SCALED_LOOKAHEAD_SECONDS
                lookahead.coerceIn(MIN_LOOKAHEAD_METERS, MAX_LOOKAHEAD_METERS)
            }
        }
    }

    /**
     * Computes an approximate latitude/longitude bounding box around a coordinate.
     */
    fun boundingBoxAround(
        lat: Double,
        lon: Double,
        radiusMeters: Double
    ): BoundingBox {
        val latDelta = radiusMeters / 111_320.0
        val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.1)
        val lonDelta = radiusMeters / (111_320.0 * cosLat)
        return BoundingBox(
            minLat = lat - latDelta,
            maxLat = lat + latDelta,
            minLon = lon - lonDelta,
            maxLon = lon + lonDelta
        )
    }
}
