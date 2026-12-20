package com.kerala.roadguard.update

import android.content.Context

/**
 * Play Store handles update notifications natively, so the background
 * GitHub OTA worker is a no-op in the `play` flavor.
 */
object UpdateNotificationScheduler {
    @Suppress("UNUSED_PARAMETER")
    fun schedule(context: Context) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun cancel(context: Context) = Unit
}
