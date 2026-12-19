package com.kerala.roadguard.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
internal data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L
)

object ReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun normalizeVersion(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
    }

    /**
     * Compares numeric dot-separated version segments (e.g., 1.2.0 < 1.10.0).
     */
    fun isNewerVersion(currentVersion: String, candidateTag: String): Boolean {
        val currentParts = parseNumericParts(currentVersion) ?: return false
        val candidateParts = parseNumericParts(candidateTag) ?: return false
        val maxLen = maxOf(currentParts.size, candidateParts.size)
        for (i in 0 until maxLen) {
            val cur = currentParts.getOrElse(i) { 0 }
            val cand = candidateParts.getOrElse(i) { 0 }
            if (cand != cur) return cand > cur
        }
        return false
    }

    fun parseLatestReleaseJson(
        rawJson: String,
        currentVersionName: String
    ): UpdateCheckResult {
        val dto = try {
            json.decodeFromString<GitHubReleaseDto>(rawJson)
        } catch (t: Throwable) {
            return UpdateCheckResult.Error("Invalid release metadata")
        }

        if (dto.draft || dto.prerelease || dto.tagName.isBlank()) {
            return UpdateCheckResult.UpToDate
        }

        val apkAsset = dto.assets
            .filter { it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.startsWith("https://") }
            .sortedByDescending { it.name.contains("release", ignoreCase = true) }
            .firstOrNull()
            ?: return UpdateCheckResult.Error("No APK attached to release ${dto.tagName}")

        if (!isNewerVersion(currentVersionName, dto.tagName)) {
            return UpdateCheckResult.UpToDate
        }

        return UpdateCheckResult.UpdateAvailable(
            AppUpdateInfo(
                versionName = normalizeVersion(dto.tagName),
                tagName = dto.tagName,
                releaseNotes = dto.body.trim().ifBlank { "Bug fixes and improvements." },
                apkDownloadUrl = apkAsset.browserDownloadUrl,
                apkFileName = apkAsset.name,
                apkSizeBytes = apkAsset.size
            )
        )
    }

    private fun parseNumericParts(raw: String): List<Int>? {
        val clean = normalizeVersion(raw)
        if (clean.isEmpty()) return null
        val parts = clean.split(".")
        val ints = parts.map { it.toIntOrNull() ?: return null }
        return ints.takeIf { it.isNotEmpty() }
    }
}
