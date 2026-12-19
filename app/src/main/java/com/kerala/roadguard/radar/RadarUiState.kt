package com.kerala.roadguard.radar

import com.kerala.roadguard.data.local.CameraEntity

data class RadarUiState(
    val isArmed: Boolean = false,
    val isMuted: Boolean = false,
    val currentSpeedKmh: Float = 0f,
    val nearestCameraAhead: CameraEntity? = null,
    val distanceMeters: Double? = null,
    val lastAlertTimestamp: Long? = null
)
