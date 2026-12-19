package com.kerala.roadguard.di

import android.content.Context
import com.kerala.roadguard.audio.VoiceAlertPlayer
import com.kerala.roadguard.car.CarConnectionMonitor
import com.kerala.roadguard.data.local.RadarDatabase
import com.kerala.roadguard.data.preferences.RadarPreferences
import com.kerala.roadguard.data.repository.RadarRepository
import com.kerala.roadguard.data.seed.CameraSeeder
import com.kerala.roadguard.radar.RadarEngine
import com.kerala.roadguard.update.AppUpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight manual DI container shared across the phone UI,
 * background radar service, and Android Auto CarAppService.
 */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: RadarDatabase by lazy {
        RadarDatabase.create(appContext)
    }

    val cameraSeeder: CameraSeeder by lazy {
        CameraSeeder.fromAssets(
            cameraDao = database.cameraDao(),
            assets = appContext.assets
        )
    }

    val radarRepository: RadarRepository by lazy {
        RadarRepository(
            cameraDao = database.cameraDao(),
            passLogDao = database.passLogDao(),
            cameraSeeder = cameraSeeder,
            scope = appScope
        )
    }

    val radarPreferences: RadarPreferences by lazy {
        RadarPreferences(appContext)
    }

    val voiceAlertPlayer: VoiceAlertPlayer by lazy {
        VoiceAlertPlayer(appContext)
    }

    val radarEngine: RadarEngine by lazy {
        RadarEngine(
            onCameraAlert = { camera, _, _ ->
                voiceAlertPlayer.playCameraAlert(camera.type)
            },
            onCameraCleared = { camera, passSpeedKmh, clearedAtEpochMs ->
                appScope.launch {
                    radarRepository.recordCameraPass(
                        cameraId = camera.id,
                        cameraName = camera.name,
                        passedAtEpochMs = clearedAtEpochMs,
                        passSpeedKmh = passSpeedKmh
                    )
                }
                voiceAlertPlayer.playCameraCleared()
            }
        )
    }

    val carConnectionMonitor: CarConnectionMonitor by lazy {
        CarConnectionMonitor(
            context = appContext,
            preferences = radarPreferences,
            radarEngine = radarEngine,
            scope = appScope
        )
    }

    val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManager(context = appContext)
    }
}
