package com.kerala.roadguard.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadSceneMathTest {

    @Test
    fun scrollSpeedFactor_scalesWithArmStateAndSpeed() {
        val standby = RoadSceneMath.scrollSpeedFactor(60f, isArmed = false)
        val armedIdle = RoadSceneMath.scrollSpeedFactor(0f, isArmed = true)
        val armedCruise = RoadSceneMath.scrollSpeedFactor(65f, isArmed = true)
        val armedFast = RoadSceneMath.scrollSpeedFactor(140f, isArmed = true)

        assertTrue(standby < armedIdle)
        assertTrue(armedIdle < armedCruise)
        assertTrue(armedCruise < armedFast)
        assertEquals(2.0f, armedFast, 0.001f)
    }

    @Test
    fun cameraDepthProgress_mapsDistanceFromHorizonToOverhead() {
        assertNull(RoadSceneMath.cameraDepthProgress(null))
        assertNull(RoadSceneMath.cameraDepthProgress(1200.0))

        val far = RoadSceneMath.cameraDepthProgress(1000.0)!!
        val mid = RoadSceneMath.cameraDepthProgress(520.0)!!
        val close = RoadSceneMath.cameraDepthProgress(40.0)!!

        assertEquals(0.0f, far, 0.001f)
        assertEquals(0.48f, mid, 0.01f)
        assertEquals(0.96f, close, 0.001f)
        assertTrue(far < mid && mid < close)
    }

    @Test
    fun cameraLightIntensity_staysZeroWhenClearAndBrightensCloser() {
        assertEquals(0f, RoadSceneMath.cameraLightIntensity(null, 1.0f), 0.001f)
        val farPeak = (0..20).maxOf { RoadSceneMath.cameraLightIntensity(900.0, it * 0.05f) }
        val nearPeak = (0..20).maxOf { RoadSceneMath.cameraLightIntensity(80.0, it * 0.05f) }
        assertNotNull(farPeak)
        assertTrue(nearPeak > farPeak)
        assertTrue(nearPeak in 0.7f..1.0f)
    }
}
