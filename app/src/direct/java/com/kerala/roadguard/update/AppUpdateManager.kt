package com.kerala.roadguard.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.kerala.roadguard.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Direct-distribution updater backed by GitHub Releases.
 * Checks releases/latest, downloads the signed APK over HTTPS, and hands off
 * to Android's package installer without USB debugging.
 */
class AppUpdateManager(
    context: Context,
    private val githubRepo: String = BuildConfig.GITHUB_REPO
) {
    private val appContext = context.applicationContext

    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (githubRepo.isBlank() || !githubRepo.contains('/')) {
            return@withContext UpdateCheckResult.Error("GitHub repository is not configured")
        }

        val endpoint = "https://api.github.com/repos/$githubRepo/releases/latest"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "RoadGuardKL/$currentVersionName")
            }

            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    ReleaseParser.parseLatestReleaseJson(body, currentVersionName)
                }
                HttpURLConnection.HTTP_NOT_FOUND -> UpdateCheckResult.UpToDate
                else -> UpdateCheckResult.Error("Update server returned HTTP $code")
            }
        } catch (t: Throwable) {
            UpdateCheckResult.Error("Could not reach GitHub Releases")
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadApk(
        info: AppUpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val updatesDir = File(appContext.cacheDir, UPDATES_DIR).apply { mkdirs() }
            val targetFile = File(updatesDir, LOCAL_APK_NAME)
            if (targetFile.exists()) targetFile.delete()

            connection = (URL(info.apkDownloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RoadGuardKL/${BuildConfig.VERSION_NAME}")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext Result.failure(
                    IllegalStateException("Download failed (HTTP ${connection.responseCode})")
                )
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0 } ?: info.apkSizeBytes
            var downloadedBytes = 0L
            connection.inputStream.use { input ->
                targetFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0) {
                            onProgress((downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }
            onProgress(1f)
            Result.success(targetFile)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            connection?.disconnect()
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(activityContext: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            )
            activityContext.startActivity(intent)
        }
    }

    fun launchInstaller(activityContext: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activityContext.startActivity(intent)
    }

    @Suppress("UNUSED_PARAMETER")
    fun startPlayUpdate(activity: Activity): Boolean = false

    companion object {
        private const val UPDATES_DIR = "updates"
        private const val LOCAL_APK_NAME = "roadguard-update.apk"
        private const val TIMEOUT_MS = 10_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000
    }
}
