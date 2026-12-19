package com.kerala.roadguard.radar

import com.kerala.roadguard.data.local.CameraEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarEngineTest {

    // 1 degree latitude ≈ 111_195 m (0.0001° ≈ 11.1 m)
    private fun offsetNorth(baseLat: Double, metersNorth: Double): Double {
        return baseLat + (metersNorth / 111_195.0)
    }

    private fun offsetEast(baseLat: Double, baseLon: Double, metersEast: Double): Double {
        val metersPerLonDeg = 111_195.0 * kotlin.math.cos(Math.toRadians(baseLat))
        return baseLon + (metersEast / metersPerLonDeg)
    }

    private val testCam = CameraEntity(
        id = "KL-TEST-1",
        name = "Vyttila Junction",
        district = "Ernakulam",
        type = "AI_CAMERA",
        lat = 9.9670,
        lon = 76.3180,
        speedLimitKmh = 60,
        isActive = true
    )

    private val secondCam = CameraEntity(
        id = "KL-TEST-2",
        name = "Palarivattom",
        district = "Ernakulam",
        type = "AI_CAMERA",
        lat = offsetNorth(9.9670, 800.0),
        lon = 76.3180,
        speedLimitKmh = 60,
        isActive = true
    )

    @Test
    fun simulatedDrive_alertsOnce_clearsAfter2RecedingTicks_andLocks5MinCooldown() {
        var nowMs = 1_000_000L
        val alerts = mutableListOf<String>()
        val clears = mutableListOf<Pair<String, Float>>()

        val engine = RadarEngine(
            clockEpochMs = { nowMs },
            onCameraAlert = { cam, _, _ -> alerts.add(cam.id) },
            onCameraCleared = { cam, speed, _ -> clears.add(cam.id to speed) },
            initialRadiusMode = AlertRadiusMode.FIXED_500M
        )
        engine.setArmed(true)

        val cameras = listOf(testCam)

        // 1. 700 m south, heading North (0°) -> outside 500 m alert radius, visible as nearest ahead
        val state700 = engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -700.0), testCam.lon, 60f, 0f),
            cameras
        )
        assertEquals(0, alerts.size)
        assertEquals(testCam.id, state700.nearestCameraAhead?.id)
        assertNotNull(state700.distanceMeters)

        // 2. 450 m south -> enters cone -> ALERT fires ONCE
        nowMs += 10_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -450.0), testCam.lon, 60f, 0f),
            cameras
        )
        assertEquals(listOf(testCam.id), alerts)

        // 3. 300 m south -> still ALERTED, must NOT re-alert
        nowMs += 8_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -300.0), testCam.lon, 60f, 0f),
            cameras
        )
        assertEquals(1, alerts.size)
        assertEquals(0, clears.size)

        // 4. Closes to 50 m south (within <= 65 m clear zone) at 52 km/h
        nowMs += 15_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -50.0), testCam.lon, 52f, 0f),
            cameras
        )
        assertEquals(0, clears.size)

        // 5. Moves to 15 m north (still closing relative to previous 50 m distance!)
        nowMs += 4_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, 15.0), testCam.lon, 50f, 0f),
            cameras
        )
        assertEquals(0, clears.size)

        // 6. Moves away — Tick 1 (40 m north) -> NOT cleared yet
        nowMs += 2_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, 40.0), testCam.lon, 50f, 0f),
            cameras
        )
        assertEquals(0, clears.size)

        // 7. Moves away — Tick 2 (70 m north) -> CLEARED (+₹1,000 recorded at closest-point speed 50 km/h)
        nowMs += 2_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, 70.0), testCam.lon, 50f, 0f),
            cameras
        )
        assertEquals(1, clears.size)
        assertEquals(testCam.id, clears[0].first)
        assertEquals(50f, clears[0].second, 0.01f)

        // 8. Simulate traffic jam / U-turn back past same camera during 5-min cooldown -> NO alert, NO double count
        nowMs += 120_000L // 2 minutes later (< 5 min cooldown)
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -300.0), testCam.lon, 40f, 0f),
            cameras
        )
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -30.0), testCam.lon, 40f, 0f),
            cameras
        )
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, 20.0), testCam.lon, 40f, 0f),
            cameras
        )
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, 60.0), testCam.lon, 40f, 0f),
            cameras
        )
        assertEquals(1, alerts.size)
        assertEquals(1, clears.size)

        // 9. After 5-min cooldown expires -> eligible to alert again
        nowMs += 181_000L // total > 300_000 ms since clear
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -300.0), testCam.lon, 50f, 0f),
            cameras
        )
        assertEquals(2, alerts.size)
    }

    @Test
    fun sideRoadTurnOff_alertsOnce_butNeverRecordsSave() {
        var nowMs = 5_000_000L
        val alerts = mutableListOf<String>()
        val clears = mutableListOf<String>()

        val engine = RadarEngine(
            clockEpochMs = { nowMs },
            onCameraAlert = { cam, _, _ -> alerts.add(cam.id) },
            onCameraCleared = { cam, _, _ -> clears.add(cam.id) },
            initialRadiusMode = AlertRadiusMode.FIXED_500M
        )
        engine.setArmed(true)

        // Approach straight north to 350 m south -> ALERT fires
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -350.0), testCam.lon, 55f, 0f),
            listOf(testCam)
        )
        assertEquals(1, alerts.size)

        // Turn East onto a side road 200 m before the camera (always > 65 m away)
        nowMs += 10_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -200.0), offsetEast(testCam.lat, testCam.lon, 50.0), 40f, 90f),
            listOf(testCam)
        )
        nowMs += 10_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -200.0), offsetEast(testCam.lat, testCam.lon, 180.0), 40f, 90f),
            listOf(testCam)
        )
        nowMs += 10_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -200.0), offsetEast(testCam.lat, testCam.lon, 320.0), 40f, 90f),
            listOf(testCam)
        )
        assertEquals(0, clears.size)

        // Expire the 90s clear window
        nowMs += 70_000L
        engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -200.0), offsetEast(testCam.lat, testCam.lon, 500.0), 40f, 90f),
            listOf(testCam)
        )
        assertEquals(0, clears.size)
    }

    @Test
    fun slowSpeedUnder10Kmh_freezesHeadingEvaluationAndDoesNotAlert() {
        var nowMs = 2_000_000L
        val alerts = mutableListOf<String>()

        val engine = RadarEngine(
            clockEpochMs = { nowMs },
            onCameraAlert = { cam, _, _ -> alerts.add(cam.id) },
            initialRadiusMode = AlertRadiusMode.FIXED_500M
        )
        engine.setArmed(true)

        val state = engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -200.0), testCam.lon, 9.5f, 0f),
            listOf(testCam)
        )
        assertEquals(0, alerts.size)
        assertEquals(9.5f, state.currentSpeedKmh, 0.01f)
        assertNull(state.nearestCameraAhead)
    }

    @Test
    fun parallelServiceRoadOutsideCone_doesNotAlert() {
        var nowMs = 3_000_000L
        val alerts = mutableListOf<String>()

        val engine = RadarEngine(
            clockEpochMs = { nowMs },
            onCameraAlert = { cam, _, _ -> alerts.add(cam.id) },
            initialRadiusMode = AlertRadiusMode.FIXED_500M
        )
        engine.setArmed(true)

        // 250 m south, 180 m west -> bearing ~36° East of North (outside ±25° cone when heading 0°)
        val state = engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -250.0), offsetEast(testCam.lat, testCam.lon, -180.0), 50f, 0f),
            listOf(testCam)
        )
        assertEquals(0, alerts.size)
        assertNull(state.nearestCameraAhead)

        // Opposite direction (heading 180° away from camera)
        val opposite = engine.onLocationUpdate(
            RadarTick(offsetNorth(testCam.lat, -250.0), testCam.lon, 50f, 180f),
            listOf(testCam)
        )
        assertEquals(0, alerts.size)
        assertNull(opposite.nearestCameraAhead)
    }

    @Test
    fun mutedRadar_tracksPassesAndClearsWithoutCallingAudioCallback() {
        var nowMs = 4_000_000L
        val alerts = mutableListOf<String>()
        val clears = mutableListOf<String>()

        val engine = RadarEngine(
            clockEpochMs = { nowMs },
            onCameraAlert = { cam, _, _ -> alerts.add(cam.id) },
            onCameraCleared = { cam, _, _ -> clears.add(cam.id) },
            initialRadiusMode = AlertRadiusMode.FIXED_500M
        )
        engine.setArmed(true)
        engine.setMuted(true)

        engine.onLocationUpdate(RadarTick(offsetNorth(testCam.lat, -300.0), testCam.lon, 50f, 0f), listOf(testCam))
        nowMs += 15_000L
        engine.onLocationUpdate(RadarTick(offsetNorth(testCam.lat, -10.0), testCam.lon, 50f, 0f), listOf(testCam))
        nowMs += 2_000L
        engine.onLocationUpdate(RadarTick(offsetNorth(testCam.lat, 25.0), testCam.lon, 50f, 0f), listOf(testCam))
        nowMs += 2_000L
        engine.onLocationUpdate(RadarTick(offsetNorth(testCam.lat, 60.0), testCam.lon, 50f, 0f), listOf(testCam))

        assertTrue("Audio callback must not fire when muted", alerts.isEmpty())
        assertEquals("Pass tracking still records cleared camera", listOf(testCam.id), clears)
    }

    @Test
    fun cooldownOnFirstCamera_doesNotBlockAlertOnSecondCamera() {
        var nowMs = 6_000_000L
        val alerts = mutableListOf<String>()
        val clears = mutableListOf<String>()

        val engine = RadarEngine(
            clockEpochMs = { nowMs },
            onCameraAlert = { cam, _, _ -> alerts.add(cam.id) },
            onCameraCleared = { cam, _, _ -> clears.add(cam.id) },
            initialRadiusMode = AlertRadiusMode.FIXED_500M
        )
        engine.setArmed(true)

        val cameras = listOf(testCam, secondCam)
        engine.onLocationUpdate(RadarTick(offsetNorth(testCam.lat, -300.0), testCam.lon, 50f, 0f), cameras)
        nowMs += 10_000L
        engine.onLocationUpdate(RadarTick(offsetNorth(testCam.lat, -10.0), testCam.lon, 50f, 0f), cameras)
        nowMs += 2_000L
        engine.onLocationUpdate(RadarTick(offsetNorth(testCam.lat, 25.0), testCam.lon, 50f, 0f), cameras)
        nowMs += 2_000L
        engine.onLocationUpdate(RadarTick(offsetNorth(testCam.lat, 60.0), testCam.lon, 50f, 0f), cameras)

        assertEquals(listOf(testCam.id), clears)

        // Now approach second camera 800 m north
        nowMs += 15_000L
        engine.onLocationUpdate(RadarTick(offsetNorth(testCam.lat, 450.0), testCam.lon, 50f, 0f), cameras)
        assertEquals(listOf(testCam.id, secondCam.id), alerts)
    }
}
