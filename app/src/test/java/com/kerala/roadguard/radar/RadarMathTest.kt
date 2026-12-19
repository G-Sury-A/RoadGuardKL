package com.kerala.roadguard.radar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarMathTest {

    @Test
    fun haversineMeters_matchesKnownShortAndLongDistances() {
        // Same point -> 0 m
        assertEquals(0.0, RadarMath.haversineMeters(9.98, 76.28, 9.98, 76.28), 0.01)

        // ~0.001 degree latitude ≈ 111.2 m
        val stepNorth = RadarMath.haversineMeters(9.9800, 76.2800, 9.9810, 76.2800)
        assertEquals(111.2, stepNorth, 1.0)

        // Thiruvananthapuram to Kochi ≈ 175–185 km straight-line
        val tvmToKochi = RadarMath.haversineMeters(8.5241, 76.9366, 9.9312, 76.2673)
        assertTrue("Expected ~173 km, got $tvmToKochi", tvmToKochi in 170_000.0..180_000.0)
    }

    @Test
    fun bearingDegrees_handlesCardinalDirections() {
        // Due North
        assertEquals(0.0, RadarMath.bearingDegrees(9.0, 76.0, 9.01, 76.0), 0.2)
        // Due East
        assertEquals(90.0, RadarMath.bearingDegrees(9.0, 76.0, 9.0, 76.01), 0.2)
        // Due South
        assertEquals(180.0, RadarMath.bearingDegrees(9.01, 76.0, 9.0, 76.0), 0.2)
        // Due West
        assertEquals(270.0, RadarMath.bearingDegrees(9.0, 76.01, 9.0, 76.0), 0.2)
    }

    @Test
    fun angularDeltaDegrees_normalizesNorthWrapAroundAndOpposite() {
        assertEquals(10.0, RadarMath.angularDeltaDegrees(355.0, 5.0), 0.001)
        assertEquals(10.0, RadarMath.angularDeltaDegrees(5.0, 355.0), 0.001)
        assertEquals(2.0, RadarMath.angularDeltaDegrees(359.0, 1.0), 0.001)
        assertEquals(0.0, RadarMath.angularDeltaDegrees(360.0, 0.0), 0.001)
        assertEquals(180.0, RadarMath.angularDeltaDegrees(0.0, 180.0), 0.001)
        assertEquals(180.0, RadarMath.angularDeltaDegrees(90.0, 270.0), 0.001)
    }

    @Test
    fun angularDeltaDegrees_enforcesParallelServiceRoadConeBoundary() {
        // Heading 0° (North): camera at 24° is inside ±25° cone; 26° / 35° are outside
        assertTrue(RadarMath.angularDeltaDegrees(0.0, 24.0) <= RadarEngine.HEADING_CONE_HALF_ANGLE_DEG)
        assertTrue(RadarMath.angularDeltaDegrees(0.0, 336.0) <= RadarEngine.HEADING_CONE_HALF_ANGLE_DEG)
        assertTrue(RadarMath.angularDeltaDegrees(0.0, 25.0) <= RadarEngine.HEADING_CONE_HALF_ANGLE_DEG)
        assertTrue(RadarMath.angularDeltaDegrees(0.0, 26.0) > RadarEngine.HEADING_CONE_HALF_ANGLE_DEG)
        assertTrue(RadarMath.angularDeltaDegrees(0.0, 334.0) > RadarEngine.HEADING_CONE_HALF_ANGLE_DEG)
    }

    @Test
    fun computeAlertRadiusMeters_respectsAllModesAndClamping() {
        assertEquals(300.0, RadarMath.computeAlertRadiusMeters(10f, AlertRadiusMode.FIXED_300M), 0.001)
        assertEquals(300.0, RadarMath.computeAlertRadiusMeters(120f, AlertRadiusMode.FIXED_300M), 0.001)

        assertEquals(500.0, RadarMath.computeAlertRadiusMeters(10f, AlertRadiusMode.FIXED_500M), 0.001)
        assertEquals(500.0, RadarMath.computeAlertRadiusMeters(120f, AlertRadiusMode.FIXED_500M), 0.001)

        // Speed scaled: 18s lookahead clamped to 300..700 m
        assertEquals(300.0, RadarMath.computeAlertRadiusMeters(0f, AlertRadiusMode.SPEED_SCALED), 0.001)
        assertEquals(300.0, RadarMath.computeAlertRadiusMeters(36f, AlertRadiusMode.SPEED_SCALED), 0.001) // 180m -> 300m
        assertEquals(400.0, RadarMath.computeAlertRadiusMeters(80f, AlertRadiusMode.SPEED_SCALED), 0.001) // 400m
        assertEquals(450.0, RadarMath.computeAlertRadiusMeters(90f, AlertRadiusMode.SPEED_SCALED), 0.001) // 450m
        assertEquals(600.0, RadarMath.computeAlertRadiusMeters(120f, AlertRadiusMode.SPEED_SCALED), 0.001) // 600m
        assertEquals(700.0, RadarMath.computeAlertRadiusMeters(160f, AlertRadiusMode.SPEED_SCALED), 0.001) // 800m -> 700m
    }
}
