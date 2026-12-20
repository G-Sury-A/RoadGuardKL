package com.kerala.roadguard.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateNotificationFormatterTest {

    private val sampleInfo = AppUpdateInfo(
        versionName = "1.0.2",
        tagName = "v1.0.2",
        releaseNotes = "Update notifications over data.",
        apkDownloadUrl = "https://github.com/G-Sury-A/RoadGuardKL/releases/download/v1.0.2/roadguard-kl-v1.0.2-release.apk",
        apkFileName = "roadguard-kl-v1.0.2-release.apk",
        apkSizeBytes = 18_200_000L
    )

    @Test
    fun shouldNotify_deduplicatesAlreadyNotifiedTag() {
        assertTrue(UpdateNotificationFormatter.shouldNotify(null, "v1.0.2"))
        assertTrue(UpdateNotificationFormatter.shouldNotify("v1.0.1", "v1.0.2"))
        assertFalse(UpdateNotificationFormatter.shouldNotify("v1.0.2", "v1.0.2"))
        assertFalse(UpdateNotificationFormatter.shouldNotify("v1.0.2", ""))
    }

    @Test
    fun buildTitleAndBody_describeManualDownloadWithSize() {
        assertEquals("RoadGuard KL v1.0.2 available", UpdateNotificationFormatter.buildTitle(sampleInfo))
        assertEquals("17.4 MB · Tap to download & update manually", UpdateNotificationFormatter.buildBody(sampleInfo))
        assertEquals(
            "Tap to review notes & update manually",
            UpdateNotificationFormatter.buildBody(sampleInfo.copy(apkSizeBytes = 0L))
        )
    }
}
