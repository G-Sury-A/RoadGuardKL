package com.kerala.roadguard.car

import android.Manifest
import android.content.pm.PackageManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.content.ContextCompat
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

    private var currentSnapshot: CarPaneSnapshot = CarPaneSnapshot.from(
        radarState = container.radarEngine.uiState.value,
        totalSavedInr = container.radarRepository.totalSavedInr.value,
        totalCamerasSkipped = container.radarRepository.totalCamerasSkipped.value,
        todayCamerasSkipped = container.radarRepository.todayCamerasSkipped.value
    )

    init {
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

        return PaneTemplate.Builder(pane)
            .setTitle("RoadGuard KL")
            .setHeaderAction(Action.APP_ICON)
            .build()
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
