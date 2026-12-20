package com.kerala.roadguard.car

import android.Manifest
import android.content.pm.PackageManager
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapController
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.versioning.CarAppApiLevels
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.kerala.roadguard.di.AppContainer
import com.kerala.roadguard.service.RadarForegroundService
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class RadarCarScreen(
    carContext: CarContext,
    private val container: AppContainer
) : Screen(carContext) {

    private val surfaceRenderer = RoadRadarSurfaceRenderer()
    private val supportsMapSurface = carContext.carAppApiLevel >= CarAppApiLevels.LEVEL_7

    private var currentSnapshot: CarPaneSnapshot = CarPaneSnapshot.from(
        radarState = container.radarEngine.uiState.value,
        totalSavedInr = container.radarRepository.totalSavedInr.value,
        totalCamerasSkipped = container.radarRepository.totalCamerasSkipped.value,
        todayCamerasSkipped = container.radarRepository.todayCamerasSkipped.value
    )

    init {
        if (supportsMapSurface) {
            lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onCreate(owner: LifecycleOwner) {
                    try {
                        carContext.getCarService(AppManager::class.java)
                            .setSurfaceCallback(surfaceRenderer)
                    } catch (_: SecurityException) {
                        // Host denied surface access; fall back safely.
                    }
                }

                override fun onStart(owner: LifecycleOwner) {
                    surfaceRenderer.updateRadarState(container.radarEngine.uiState.value)
                    surfaceRenderer.setLifecycleActive(true)
                }

                override fun onStop(owner: LifecycleOwner) {
                    surfaceRenderer.setLifecycleActive(false)
                }

                override fun onDestroy(owner: LifecycleOwner) {
                    surfaceRenderer.setLifecycleActive(false)
                    try {
                        carContext.getCarService(AppManager::class.java)
                            .setSurfaceCallback(null)
                    } catch (_: Throwable) {
                        // Ignore during teardown.
                    }
                }
            })
        }

        // Feed live radar telemetry continuously to the 30fps animated road surface
        lifecycleScope.launch {
            container.radarEngine.uiState.collect { radarState ->
                surfaceRenderer.updateRadarState(radarState)
            }
        }

        // Only invalidate the Car App template when displayed text actually changes
        lifecycleScope.launch {
            combine(
                container.radarEngine.uiState,
                container.radarRepository.totalSavedInr,
                container.radarRepository.totalCamerasSkipped,
                container.radarRepository.todayCamerasSkipped
            ) { radarState, totalSaved, totalSkipped, todaySkipped ->
                CarPaneSnapshot.from(
                    radarState = radarState,
                    totalSavedInr = totalSaved,
                    totalCamerasSkipped = totalSkipped,
                    todayCamerasSkipped = todaySkipped
                )
            }
                .distinctUntilChanged()
                .collect { updated ->
                    if (updated != currentSnapshot) {
                        currentSnapshot = updated
                        invalidate()
                    }
                }
        }
    }

    override fun onGetTemplate(): Template {
        val snap = currentSnapshot

        val armToggleAction = Action.Builder()
            .setTitle(snap.primaryActionTitle)
            .setOnClickListener { handleArmToggle(snap.isArmed) }
            .build()

        val muteToggleAction = Action.Builder()
            .setTitle(snap.secondaryActionTitle)
            .setOnClickListener { handleMuteToggle(snap.isArmed) }
            .build()

        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(snap.statusRowTitle)
                    .addText(snap.statusRowText)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle(snap.totalSavedRowTitle)
                    .addText(snap.totalSavedRowText)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle(snap.todayRowTitle)
                    .addText(snap.todayRowText)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle(snap.nearestRowTitle)
                    .addText(snap.nearestRowText)
                    .build()
            )
            .addAction(armToggleAction)
            .addAction(muteToggleAction)
            .build()

        return if (supportsMapSurface) {
            val contentPane = PaneTemplate.Builder(pane)
                .setHeader(
                    Header.Builder()
                        .setTitle("RoadGuard KL")
                        .setStartHeaderAction(Action.APP_ICON)
                        .build()
                )
                .build()

            MapWithContentTemplate.Builder()
                .setMapController(MapController.Builder().build())
                .setContentTemplate(contentPane)
                .build()
        } else {
            @Suppress("DEPRECATION")
            PaneTemplate.Builder(pane)
                .setTitle("RoadGuard KL")
                .setHeaderAction(Action.APP_ICON)
                .build()
        }
    }

    private fun handleArmToggle(currentlyArmed: Boolean) {
        if (currentlyArmed) {
            RadarForegroundService.stop(carContext.applicationContext)
            return
        }
        if (!hasLocationPermission()) {
            CarToast.makeText(
                carContext,
                "Grant location permission on phone first",
                CarToast.LENGTH_LONG
            ).show()
            return
        }
        RadarForegroundService.startArmed(carContext.applicationContext)
    }

    private fun handleMuteToggle(currentlyArmed: Boolean) {
        if (currentlyArmed) {
            RadarForegroundService.toggleMute(carContext.applicationContext)
        } else {
            val nextMuted = container.radarEngine.toggleMuted()
            lifecycleScope.launch {
                container.radarPreferences.setMuted(nextMuted)
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            carContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            carContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }
}
