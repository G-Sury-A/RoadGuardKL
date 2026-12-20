package com.kerala.roadguard.update

import android.content.Context

object UpdateNotificationScheduler {
    fun schedule(context: Context) {
        UpdateNotificationWorker.schedule(context)
    }

    fun cancel(context: Context) {
        UpdateNotificationWorker.cancel(context)
    }
}
