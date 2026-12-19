package com.kerala.roadguard.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.lifecycle.lifecycleScope
import com.kerala.roadguard.di.AppContainer
import kotlinx.coroutines.launch

class RadarCarSession(
    private val container: AppContainer
) : Session() {

    override fun onCreateScreen(intent: Intent): Screen {
        // Ensure offline camera dataset is seeded even if MainActivity was never opened.
        lifecycleScope.launch {
            container.radarRepository.seedIfNeeded()
        }
        return RadarCarScreen(carContext, container)
    }
}
