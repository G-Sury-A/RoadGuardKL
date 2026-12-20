package com.kerala.roadguard.car

import kotlin.math.pow
import kotlin.math.sin

/**
 * Pure Kotlin perspective & animation math for the Android Auto live road surface.
 */
object RoadSceneMath {
    const val MAX_VISIBLE_CAMERA_METERS = 1000.0
    const val MIN_VISIBLE_CAMERA_METERS = 40.0

    /**
     * Normalized scroll speed factor for lane markings and roadside posts.
     */
    fun scrollSpeedFactor(speedKmh: Float, isArmed: Boolean): Float {
        if (!isArmed) return 0.08f
        val safeSpeed = speedKmh.coerceAtLeast(0f)
        if (safeSpeed < 5f) return 0.22f
        return (0.22f + (safeSpeed / 65f)).coerceIn(0.22f, 2.0f)
    }

    /**
     * Maps camera distance in meters to perspective depth in [0.0, 0.96]:
     *   0.0 = far horizon (1000 m), 0.96 = nearly overhead (<= 40 m).
     * Returns null when no camera is ahead within visible range.
     */
    fun cameraDepthProgress(distanceMeters: Double?): Float? {
        if (distanceMeters == null || !distanceMeters.isFinite()) return null
        if (distanceMeters > MAX_VISIBLE_CAMERA_METERS) return null
        val clamped = distanceMeters.coerceIn(MIN_VISIBLE_CAMERA_METERS, MAX_VISIBLE_CAMERA_METERS)
        val norm = 1.0 - (clamped - MIN_VISIBLE_CAMERA_METERS) / (MAX_VISIBLE_CAMERA_METERS - MIN_VISIBLE_CAMERA_METERS)
        return (norm * 0.96).toFloat().coerceIn(0f, 0.96f)
    }

    /**
     * Pulsing intensity [0.0, 1.0] for the road camera detection light beam & asphalt glow.
     * Pulses faster and brighter as the car closes inside 450 m.
     */
    fun cameraLightIntensity(distanceMeters: Double?, timeSec: Float): Float {
        val depth = cameraDepthProgress(distanceMeters) ?: return 0f
        val proximity = (0.35f + depth * 0.65f).coerceIn(0.35f, 1.0f)
        val pulseHz = 1.4f + depth * 2.8f
        val wave = 0.5f + 0.5f * sin(timeSec * Math.PI.toFloat() * 2f * pulseHz)
        return (proximity * (0.55f + 0.45f * wave)).coerceIn(0f, 1f)
    }

    /**
     * Non-linear perspective Y coordinate from horizon (depth = 0) to car (depth = 1).
     */
    fun perspectiveY(depth: Float, horizonY: Float, bottomY: Float): Float {
        val d = depth.coerceIn(0f, 1f)
        val curved = d.toDouble().pow(1.75).toFloat()
        return horizonY + (bottomY - horizonY) * curved
    }

    /**
     * Perspective road half-width at a given depth [0..1].
     */
    fun roadHalfWidthAt(depth: Float, halfWidthTop: Float, halfWidthBottom: Float): Float {
        val d = depth.coerceIn(0f, 1f)
        val curved = d.toDouble().pow(1.75).toFloat()
        return halfWidthTop + (halfWidthBottom - halfWidthTop) * curved
    }
}
