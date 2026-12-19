package com.kerala.roadguard.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceClipSelectorTest {

    @Test
    fun alertPool_rotatesAcrossAllSixRealClips() {
        val pool = listOf(101, 102, 103, 104, 105, 106)
        val selector = VoiceClipSelector(alertPoolResIds = pool)

        val picked = (1..7).map { selector.selectAlertClipResId("AI_CAMERA") }
        assertEquals(listOf(101, 102, 103, 104, 105, 106, 101), picked)
        assertNull(selector.selectClearedClipResId())
    }

    @Test
    fun aiCameraSpecificClip_overridesPoolWhenProvided() {
        val selector = VoiceClipSelector(
            alertPoolResIds = listOf(101, 102),
            aiCameraSpecificResId = 999,
            clearedResId = 888
        )

        assertEquals(999, selector.selectAlertClipResId("AI_CAMERA"))
        assertEquals(101, selector.selectAlertClipResId("SPEED"))
        assertEquals(888, selector.selectClearedClipResId())
    }
}
