package com.kerala.roadguard.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseParserTest {

    @Test
    fun isNewerVersion_comparesSemanticSegmentsNumerically() {
        assertTrue(ReleaseParser.isNewerVersion("1.0.0", "v1.0.1"))
        assertTrue(ReleaseParser.isNewerVersion("1.2.0", "v1.10.0"))
        assertTrue(ReleaseParser.isNewerVersion("1.0", "1.0.1"))
        assertFalse(ReleaseParser.isNewerVersion("1.0.0", "v1.0.0"))
        assertFalse(ReleaseParser.isNewerVersion("1.2.0", "v1.1.9"))
        assertFalse(ReleaseParser.isNewerVersion("1.0.0", "nightly"))
    }

    @Test
    fun parseLatestReleaseJson_returnsUpdateAvailableAndPrefersReleaseApk() {
        val json = """
            {
              "tag_name": "v1.1.0",
              "name": "RoadGuard KL 1.1.0",
              "body": "Improved radar audio timing.",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "roadguard-debug.apk",
                  "browser_download_url": "https://github.com/G-Sury-A/RoadGuardKL/releases/download/v1.1.0/roadguard-debug.apk",
                  "size": 24000000
                },
                {
                  "name": "roadguard-release.apk",
                  "browser_download_url": "https://github.com/G-Sury-A/RoadGuardKL/releases/download/v1.1.0/roadguard-release.apk",
                  "size": 21000000
                }
              ]
            }
        """.trimIndent()

        val result = ReleaseParser.parseLatestReleaseJson(json, currentVersionName = "1.0.0")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val info = (result as UpdateCheckResult.UpdateAvailable).info
        assertEquals("1.1.0", info.versionName)
        assertEquals("roadguard-release.apk", info.apkFileName)
        assertEquals(21000000L, info.apkSizeBytes)
        assertEquals("Improved radar audio timing.", info.releaseNotes)
    }

    @Test
    fun parseLatestReleaseJson_returnsUpToDateWhenSameVersion() {
        val json = """
            {
              "tag_name": "v1.0.0",
              "assets": [
                {
                  "name": "app-debug.apk",
                  "browser_download_url": "https://github.com/G-Sury-A/RoadGuardKL/releases/download/v1.0.0/app-debug.apk",
                  "size": 24000000
                }
              ]
            }
        """.trimIndent()

        val result = ReleaseParser.parseLatestReleaseJson(json, currentVersionName = "1.0.0")
        assertEquals(UpdateCheckResult.UpToDate, result)
    }
}
