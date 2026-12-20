package com.kerala.roadguard.update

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

object UpdateConstants {
    const val EXTRA_OPEN_UPDATE = "com.kerala.roadguard.extra.OPEN_UPDATE"
}
