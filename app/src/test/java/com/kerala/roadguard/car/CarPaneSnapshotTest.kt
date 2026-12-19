package com.kerala.roadguard.car

import com.kerala.roadguard.data.local.CameraEntity
import com.kerala.roadguard.radar.RadarUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CarPaneSnapshotTest {

    private val sampleCamera = CameraEntity(
        id = "KL-1",
        name = "Vyttila Jn",
        district = "Ernakulam",
        type = "AI_CAMERA",
        lat = 9.9670,
        lon = 76.3180,
        speedLimitKmh = 60,
        isActive = true
    )

    @Test
    fun standbySnapshot_formatsAllFourRowsAndActions() {
        val snap = CarPaneSnapshot.from(
            radarState = RadarUiState(isArmed = false, isMuted = false, currentSpeedKmh = 0f),
            totalSavedInr = 0,
            totalCamerasSkipped = 0,
            todayCamerasSkipped = 0
        )

        assertEquals("Standby · 0 km/h", snap.statusRowText)
        assertEquals("₹ 0 — 0 cameras skipped", snap.totalSavedRowText)
        assertEquals("0 skipped today", snap.todayRowText)
        assertEquals("Clear ahead", snap.nearestRowText)
        assertEquals("Arm", snap.primaryActionTitle)
        assertEquals("Mute Voice", snap.secondaryActionTitle)
    }

    @Test
    fun armedSnapshot_showsNearestCameraAndSingularPluralFormatting() {
        val snap = CarPaneSnapshot.from(
            radarState = RadarUiState(
                isArmed = true,
                isMuted = true,
                currentSpeedKmh = 62.4f,
                nearestCameraAhead = sampleCamera,
                distanceMeters = 385.0
            ),
            totalSavedInr = 1000,
            totalCamerasSkipped = 1,
            todayCamerasSkipped = 1
        )

        assertEquals("Armed (muted) · 62 km/h", snap.statusRowText)
        assertEquals("₹ 1,000 — 1 camera skipped", snap.totalSavedRowText)
        assertEquals("1 skipped today", snap.todayRowText)
        assertEquals("Vyttila Jn · 385 m", snap.nearestRowText)
        assertEquals("Standby", snap.primaryActionTitle)
        assertEquals("Unmute Voice", snap.secondaryActionTitle)
    }

    @Test
    fun identicalRenderedValues_produceEqualSnapshotsToAvoidUnnecessaryInvalidates() {
        val a = CarPaneSnapshot.from(
            radarState = RadarUiState(isArmed = true, currentSpeedKmh = 55.1f, nearestCameraAhead = sampleCamera, distanceMeters = 300.1),
            totalSavedInr = 5000,
            totalCamerasSkipped = 5,
            todayCamerasSkipped = 2
        )
        val b = CarPaneSnapshot.from(
            radarState = RadarUiState(isArmed = true, currentSpeedKmh = 55.4f, nearestCameraAhead = sampleCamera, distanceMeters = 300.3),
            totalSavedInr = 5000,
            totalCamerasSkipped = 5,
            todayCamerasSkipped = 2
        )
        val c = CarPaneSnapshot.from(
            radarState = RadarUiState(isArmed = true, currentSpeedKmh = 56.0f, nearestCameraAhead = sampleCamera, distanceMeters = 290.0),
            totalSavedInr = 5000,
            totalCamerasSkipped = 5,
            todayCamerasSkipped = 2
        )

        assertEquals(a, b)
        assertNotEquals(a, c)
    }
}
