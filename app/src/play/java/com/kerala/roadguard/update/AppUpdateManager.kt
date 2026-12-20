package com.kerala.roadguard.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.kerala.roadguard.BuildConfig
import kotlinx.coroutines.tasks.await
import java.io.File

/**
 * Play Store–compliant updater using Google Play In-App Updates.
 * Contains zero APK download or REQUEST_INSTALL_PACKAGES code.
 */
class AppUpdateManager(context: Context) {
    private val appContext = context.applicationContext
    private val playUpdateManager = AppUpdateManagerFactory.create(appContext)
    private var cachedPlayInfo: com.google.android.play.core.appupdate.AppUpdateInfo? = null

    suspend fun checkForUpdate(
        @Suppress("UNUSED_PARAMETER") currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult {
        return try {
            val info = playUpdateManager.appUpdateInfo.await()
            if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
            ) {
                cachedPlayInfo = info
                UpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        versionName = "code ${info.availableVersionCode()}",
                        tagName = "play-${info.availableVersionCode()}",
                        releaseNotes = "A newer version of RoadGuard KL is ready on Google Play.",
                        apkDownloadUrl = "",
                        apkFileName = "",
                        apkSizeBytes = 0L
                    )
                )
            } else {
                cachedPlayInfo = null
                UpdateCheckResult.UpToDate
            }
        } catch (t: Throwable) {
            Log.d(TAG, "Play In-App Update check unavailable: ${t.message}")
            UpdateCheckResult.UpToDate
        }
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun downloadApk(
        info: AppUpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<File> {
        return Result.failure(UnsupportedOperationException("Use Google Play to update."))
    }

    fun canRequestPackageInstalls(): Boolean = true

    @Suppress("UNUSED_PARAMETER")
    fun openInstallUnknownAppsSettings(activityContext: Context) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun launchInstaller(activityContext: Context, apkFile: File) = Unit

    fun startPlayUpdate(activity: Activity): Boolean {
        val info = cachedPlayInfo
        if (info != null && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
            return try {
                playUpdateManager.startUpdateFlow(
                    info,
                    activity,
                    AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE)
                )
                true
            } catch (t: Throwable) {
                Log.w(TAG, "Could not launch Play update flow", t)
                openPlayStoreListing(activity)
                true
            }
        }
        openPlayStoreListing(activity)
        return true
    }

    private fun openPlayStoreListing(activity: Activity) {
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=${appContext.packageName}")
        )
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=${appContext.packageName}")
        )
        try {
            activity.startActivity(marketIntent)
        } catch (_: Throwable) {
            activity.startActivity(webIntent)
        }
    }

    companion object {
        private const val TAG = "PlayAppUpdateManager"
    }
}
