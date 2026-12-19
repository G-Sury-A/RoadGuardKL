package com.kerala.roadguard.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kerala.roadguard.MainActivity
import com.kerala.roadguard.R
import com.kerala.roadguard.RoadGuardApp
import kotlinx.coroutines.flow.first
import java.util.Locale
import java.util.concurrent.TimeUnit

object UpdateNotificationFormatter {
    fun shouldNotify(lastNotifiedTag: String?, candidateTag: String): Boolean {
        if (candidateTag.isBlank()) return false
        return lastNotifiedTag?.trim() != candidateTag.trim()
    }

    fun buildTitle(info: AppUpdateInfo): String {
        return "RoadGuard KL v${info.versionName} available"
    }

    fun buildBody(info: AppUpdateInfo): String {
        return if (info.apkSizeBytes > 0) {
            val mb = String.format(Locale.ENGLISH, "%.1f MB", info.apkSizeBytes / (1024.0 * 1024.0))
            "$mb · Tap to download & update manually"
        } else {
            "Tap to review notes & update manually"
        }
    }
}

/**
 * Lightweight periodic update checker that runs over ANY connection
 * (mobile data or Wi-Fi) without auto-downloading the APK.
 * Posts a notification inviting the user to review and download manually.
 */
class UpdateNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? RoadGuardApp ?: return Result.success()
        val container = app.container
        val settings = container.radarPreferences.settings.first()

        if (!settings.updateNotificationsEnabled) {
            return Result.success()
        }

        return when (val result = container.appUpdateManager.checkForUpdate()) {
            is UpdateCheckResult.UpdateAvailable -> {
                val info = result.info
                if (UpdateNotificationFormatter.shouldNotify(settings.lastNotifiedUpdateTag, info.tagName)) {
                    val posted = postUpdateNotification(applicationContext, info)
                    if (posted) {
                        container.radarPreferences.setLastNotifiedUpdateTag(info.tagName)
                    }
                }
                Result.success()
            }
            UpdateCheckResult.UpToDate -> Result.success()
            is UpdateCheckResult.Error -> Result.retry()
        }
    }

    private fun postUpdateNotification(context: Context, info: AppUpdateInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(context, manager)

        val openUpdateIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_UPDATE,
            openUpdateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_radar)
            .setContentTitle(UpdateNotificationFormatter.buildTitle(info))
            .setContentText(UpdateNotificationFormatter.buildBody(info))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
        return true
    }

    private fun ensureChannel(context: Context, manager: NotificationManager) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_updates_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_updates_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val WORK_NAME = "roadguard_update_check"
        const val CHANNEL_ID = "roadguard_updates_channel"
        const val EXTRA_OPEN_UPDATE = "com.kerala.roadguard.extra.OPEN_UPDATE"

        private const val NOTIFICATION_ID = 2002
        private const val REQ_OPEN_UPDATE = 20
        private const val CHECK_INTERVAL_HOURS = 12L

        /**
         * Schedules periodic background update checks over any network
         * (mobile data or Wi-Fi). Only fetches tiny release metadata — never
         * auto-downloads the APK without the user's tap.
         */
        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<UpdateNotificationWorker>(
                CHECK_INTERVAL_HOURS,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }
}
