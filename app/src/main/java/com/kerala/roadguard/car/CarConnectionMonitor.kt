package com.kerala.roadguard.car

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.car.app.connection.CarConnection
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import com.kerala.roadguard.data.preferences.RadarPreferences
import com.kerala.roadguard.radar.RadarEngine
import com.kerala.roadguard.service.RadarForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Monitors Android Auto projection connection state and automatically starts
 * [RadarForegroundService] when the user enables "Auto-arm on Android Auto".
 */
class CarConnectionMonitor(
    context: Context,
    private val preferences: RadarPreferences,
    private val radarEngine: RadarEngine,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val carConnection = CarConnection(appContext)
    private var started = false
    private var lastConnectionType: Int = CarConnection.CONNECTION_TYPE_NOT_CONNECTED

    private val connectionObserver = Observer<Int> { connectionType ->
        if (connectionType == lastConnectionType) return@Observer
        lastConnectionType = connectionType

        if (connectionType == CarConnection.CONNECTION_TYPE_PROJECTION) {
            onProjectionConnected()
        }
    }

    fun start() {
        if (started) return
        started = true
        carConnection.type.observeForever(connectionObserver)
    }

    fun stop() {
        if (!started) return
        started = false
        carConnection.type.removeObserver(connectionObserver)
    }

    private fun onProjectionConnected() {
        scope.launch {
            val settings = preferences.settings.first()
            if (!settings.autoArmOnAndroidAuto) return@launch
            if (radarEngine.uiState.value.isArmed) return@launch
            if (!hasLocationPermission()) {
                Log.w(TAG, "Android Auto connected, skipping auto-arm because location permission is missing")
                return@launch
            }
            try {
                RadarForegroundService.startArmed(appContext)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to auto-arm radar on Android Auto connection", t)
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    companion object {
        private const val TAG = "CarConnectionMonitor"
    }
}
