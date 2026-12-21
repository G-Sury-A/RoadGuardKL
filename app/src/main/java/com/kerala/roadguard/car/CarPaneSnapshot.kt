package com.kerala.roadguard.car

import com.kerala.roadguard.radar.RadarUiState
import com.kerala.roadguard.ui.DashboardFormatter

/**
 * Immutable snapshot of exactly what [RadarCarScreen] renders on the Android Auto PaneTemplate.
 * Sized to 3 compact rows so every key metric fits above the fold without scrolling on 720p hosts.
 * Used for equality checks so `invalidate()` is called only when displayed content actually changes.
 */
data class CarPaneSnapshot(
    val statusRowTitle: String,
    val statusRowText: String,
    val nearestRowTitle: String,
    val nearestRowText: String,
    val totalSavedRowTitle: String,
    val totalSavedRowText: String,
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

            val nearestCam = radarState.nearestCameraAhead
            val nearestText = if (radarState.isArmed && nearestCam != null) {
                "${nearestCam.name} · ${DashboardFormatter.formatDistanceMeters(radarState.distanceMeters)}"
            } else {
                "Clear ahead"
            }

            val totalSavedText =
                "${DashboardFormatter.formatInrWithSymbol(totalSavedInr)} · $totalCamerasSkipped skipped ($todayCamerasSkipped today)"

            return CarPaneSnapshot(
                statusRowTitle = "Radar Status",
                statusRowText = statusText,
                nearestRowTitle = "Nearest Camera",
                nearestRowText = nearestText,
                totalSavedRowTitle = "Total Saved",
                totalSavedRowText = totalSavedText,
                primaryActionTitle = if (radarState.isArmed) "Standby" else "Arm",
                secondaryActionTitle = if (radarState.isMuted) "Unmute Voice" else "Mute Voice",
                isArmed = radarState.isArmed,
                isMuted = radarState.isMuted
            )
        }
    }
}
