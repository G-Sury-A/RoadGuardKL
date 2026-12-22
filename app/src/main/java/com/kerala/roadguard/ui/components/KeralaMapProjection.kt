package com.kerala.roadguard.ui.components

import com.kerala.roadguard.data.local.CameraEntity
import kotlin.math.min

data class ProjectedCameraPoint(
    val x: Float,
    val y: Float,
    val isAiCamera: Boolean,
    val isSpeedCamera: Boolean
)

data class CameraTypeBreakdown(
    val total: Int = 0,
    val aiCount: Int = 0,
    val speedCount: Int = 0,
    val otherCount: Int = 0
)

/**
 * Pure Kotlin geographic projection mapping real Kerala camera coordinates
 * onto a normalized matte-dark radar map canvas with correct lat/lon aspect ratio.
 */
object KeralaMapProjection {
    const val MIN_LAT = 8.20
    const val MAX_LAT = 12.85
    const val MIN_LON = 74.82
    const val MAX_LON = 77.48

    // Approximate cosine latitude correction for Kerala (~10.5° N)
    private const val LON_ASPECT_FACTOR = 0.983

    fun projectCameras(
        cameras: List<CameraEntity>,
        canvasWidth: Float,
        canvasHeight: Float,
        padding: Float = 12f
    ): List<ProjectedCameraPoint> {
        if (cameras.isEmpty() || canvasWidth <= padding * 2f || canvasHeight <= padding * 2f) {
            return emptyList()
        }

        val lonSpan = (MAX_LON - MIN_LON) * LON_ASPECT_FACTOR
        val latSpan = MAX_LAT - MIN_LAT
        val usableW = canvasWidth - padding * 2f
        val usableH = canvasHeight - padding * 2f
        val scale = min(usableW / lonSpan.toFloat(), usableH / latSpan.toFloat())
        val mapW = (lonSpan * scale).toFloat()
        val mapH = (latSpan * scale).toFloat()
        val offsetX = (canvasWidth - mapW) / 2f
        val offsetY = (canvasHeight - mapH) / 2f

        return cameras.mapNotNull { cam ->
            if (!cam.lat.isFinite() || !cam.lon.isFinite()) return@mapNotNull null
            if (cam.lat < 8.0 || cam.lat > 13.0 || cam.lon < 74.5 || cam.lon > 77.6) return@mapNotNull null
            val nx = ((cam.lon - MIN_LON) / (MAX_LON - MIN_LON)).toFloat().coerceIn(0f, 1f)
            val ny = (1.0 - (cam.lat - MIN_LAT) / (MAX_LAT - MIN_LAT)).toFloat().coerceIn(0f, 1f)
            ProjectedCameraPoint(
                x = offsetX + nx * mapW,
                y = offsetY + ny * mapH,
                isAiCamera = cam.type.equals("AI_CAMERA", ignoreCase = true),
                isSpeedCamera = cam.type.equals("SPEED", ignoreCase = true)
            )
        }
    }

    /**
     * Maps a live approaching camera distance (0..1000 m) to a normalized radius
     * fraction [0.20, 0.88] inside the dashboard [LiveRadarScope] dial.
     */
    fun blipRadiusFraction(distanceMeters: Double?): Float? {
        if (distanceMeters == null || !distanceMeters.isFinite()) return null
        if (distanceMeters > 1000.0 || distanceMeters < 0.0) return null
        val norm = (distanceMeters / 1000.0).toFloat().coerceIn(0f, 1f)
        return 0.20f + norm * 0.68f
    }

    fun summarizeTypes(cameras: List<CameraEntity>): CameraTypeBreakdown {
        var ai = 0
        var speed = 0
        var other = 0
        for (cam in cameras) {
            when {
                cam.type.equals("AI_CAMERA", ignoreCase = true) -> ai++
                cam.type.equals("SPEED", ignoreCase = true) -> speed++
                else -> other++
            }
        }
        return CameraTypeBreakdown(
            total = cameras.size,
            aiCount = ai,
            speedCount = speed,
            otherCount = other
        )
    }
}
