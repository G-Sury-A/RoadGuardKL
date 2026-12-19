package com.kerala.roadguard.car

import com.kerala.roadguard.radar.RadarUiState
import com.kerala.roadguard.ui.DashboardFormatter

/**
 * Immutable snapshot of exactly what [RadarCarScreen] renders on the Android Auto PaneTemplate.
 * Used for equality checks so `invalidate()` is called only when displayed content actually changes.
 */
data class CarPaneSnapshot(
    val statusRowTitle: String,
    val statusRowText: String,
    val totalSavedRowTitle: String,
    val totalSavedRowText: String,
    val todayRowTitle: String,
    val todayRowText: String,
    val nearestRowTitle: String,
    val nearestRowText: String,
    val primaryActionTitle: String,
    val secondaryActionTitle: String,
    val isArmed: Boolean,
    val isMuted: Boolean
) {
    companion object {
        fun from(
            radarState: RadarUiState,
            totalSavedInr: Int,
            totalCamerasSkipped: Int,
            todayCamerasSkipped: Int
        ): CarPaneSnapshot {
            val speedText = DashboardFormatter.formatSpeedKmh(radarState.currentSpeedKmh)
            val statusText = when {
                radarState.isArmed && radarState.isMuted -> "Armed (muted) · $speedText"
                radarState.isArmed -> "Armed · $speedText"
                else -> "Standby · $speedText"
            }

            val skippedLabel = if (totalCamerasSkipped == 1) "camera skipped" else "cameras skipped"
            val totalSavedText = "${DashboardFormatter.formatInrWithSymbol(totalSavedInr)} — $totalCamerasSkipped $skippedLabel"

            val todayText = "$todayCamerasSkipped skipped today"

            val nearestCam = radarState.nearestCameraAhead
            val nearestText = if (radarState.isArmed && nearestCam != null) {
                "${nearestCam.name} · ${DashboardFormatter.formatDistanceMeters(radarState.distanceMeters)}"
            } else {
                "Clear ahead"
            }

            return CarPaneSnapshot(
                statusRowTitle = "Radar Status",
                statusRowText = statusText,
                totalSavedRowTitle = "Total Saved",
                totalSavedRowText = totalSavedText,
                todayRowTitle = "Today",
                todayRowText = todayText,
                nearestRowTitle = "Nearest Camera Ahead",
                nearestRowText = nearestText,
                primaryActionTitle = if (radarState.isArmed) "Standby" else "Arm",
                secondaryActionTitle = if (radarState.isMuted) "Unmute Voice" else "Mute Voice",
                isArmed = radarState.isArmed,
                isMuted = radarState.isMuted
            )
        }
    }
}
