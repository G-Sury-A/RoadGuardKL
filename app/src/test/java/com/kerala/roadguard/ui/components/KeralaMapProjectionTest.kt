package com.kerala.roadguard.ui.components

import com.kerala.roadguard.data.local.CameraEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeralaMapProjectionTest {

    private val kasaragod = CameraEntity("K1", "Kasaragod North", "Kasaragod", "AI_CAMERA", 12.50, 75.00, 60, true)
    private val tvm = CameraEntity("T1", "Pattom", "Thiruvananthapuram", "SPEED", 8.52, 76.94, 70, true)
    private val legacy = CameraEntity("L1", "Kochi Bypass", "Ernakulam", "LEGACY", 9.98, 76.31, null, true)
    private val outOfBounds = CameraEntity("X1", "Outside", "None", "AI_CAMERA", 19.0, 72.8, 60, true)

    @Test
    fun projectCameras_placesNorthAboveSouthAndDropsOutOfBounds() {
        val points = KeralaMapProjection.projectCameras(
            cameras = listOf(kasaragod, tvm, outOfBounds),
            canvasWidth = 200f,
            canvasHeight = 320f,
            padding = 12f
        )

        assertEquals(2, points.size)
        val north = points[0]
        val south = points[1]
        assertTrue("North camera should render higher (smaller y)", north.y < south.y)
        assertTrue("North-west camera should render left of south-east", north.x < south.x)
        assertTrue(north.isAiCamera)
        assertTrue(south.isSpeedCamera)
    }

    @Test
    fun blipRadiusFraction_clampsInsideScopeAndRejectsOutOfRange() {
        assertNull(KeralaMapProjection.blipRadiusFraction(null))
        assertNull(KeralaMapProjection.blipRadiusFraction(1200.0))
        assertNull(KeralaMapProjection.blipRadiusFraction(-10.0))

        val close = KeralaMapProjection.blipRadiusFraction(50.0)!!
        val far = KeralaMapProjection.blipRadiusFraction(900.0)!!
        assertTrue(close in 0.20f..0.30f)
        assertTrue(far in 0.78f..0.88f)
        assertTrue(close < far)
    }

    @Test
    fun summarizeTypes_countsCategoriesAccurately() {
        val summary = KeralaMapProjection.summarizeTypes(listOf(kasaragod, tvm, legacy))
        assertEquals(3, summary.total)
        assertEquals(1, summary.aiCount)
        assertEquals(1, summary.speedCount)
        assertEquals(1, summary.otherCount)
    }
}
