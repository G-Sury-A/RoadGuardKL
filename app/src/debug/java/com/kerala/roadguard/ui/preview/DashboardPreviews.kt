package com.kerala.roadguard.ui.preview

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import com.kerala.roadguard.data.local.CameraEntity
import com.kerala.roadguard.data.local.PassLogEntity
import com.kerala.roadguard.data.seed.CameraSeedDto
import com.kerala.roadguard.radar.RadarUiState
import com.kerala.roadguard.ui.DashboardScreen
import com.kerala.roadguard.ui.DashboardUiState
import com.kerala.roadguard.ui.theme.RoadGuardTheme
import kotlinx.serialization.json.Json

private val previewJson = Json { ignoreUnknownKeys = true }

@Composable
private fun rememberRealAssetCameras(): List<CameraEntity> {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val raw = context.assets.open("cameras.json").bufferedReader().use { it.readText() }
            previewJson.decodeFromString<List<CameraSeedDto>>(raw).map { it.toEntity() }
        }.getOrDefault(emptyList())
    }
}

@Preview(
    name = "Dashboard · Armed",
    showBackground = true,
    backgroundColor = 0xFF121110,
    widthDp = 412,
    heightDp = 1220
)
@Composable
fun DashboardArmedPreview() {
    val realCameras = rememberRealAssetCameras()
    val leadCamera = realCameras.firstOrNull { it.type == "AI_CAMERA" } ?: realCameras.firstOrNull()
    val now = System.currentTimeMillis()
    val samplePasses = realCameras.take(3).mapIndexed { index, cam ->
        PassLogEntity(
            id = (index + 1).toLong(),
            cameraId = cam.id,
            cameraName = cam.name,
            passedAtEpochMs = now - (index * 1_800_000L) - 600_000L,
            passSpeedKmh = 56f + index * 4f,
            savedInr = 1000
        )
    }

    RoadGuardTheme {
        DashboardScreen(
            state = DashboardUiState(
                totalSavedInr = 14_000,
                totalCamerasSkipped = 14,
                todayCamerasSkipped = 3,
                monthSavedInr = 9_000,
                mostPassedCamera = leadCamera?.name,
                recentPasses = samplePasses,
                radarState = RadarUiState(
                    isArmed = true,
                    isMuted = false,
                    currentSpeedKmh = 62f,
                    nearestCameraAhead = leadCamera,
                    distanceMeters = 320.0
                ),
                cameraDatasetCount = realCameras.size,
                mapCameras = realCameras,
                hasFineLocation = true,
                hasBackgroundLocation = true
            ),
            revealActive = true,
            snackbarHostState = remember { SnackbarHostState() },
            onToggleArmed = {},
            onToggleMute = {},
            onOpenSettings = {},
            onOpenPermissionSheet = {},
            onSelectPass = {}
        )
    }
}

@Preview(
    name = "Dashboard · Standby",
    showBackground = true,
    backgroundColor = 0xFF121110,
    widthDp = 412,
    heightDp = 1220
)
@Composable
fun DashboardStandbyPreview() {
    val realCameras = rememberRealAssetCameras()

    RoadGuardTheme {
        DashboardScreen(
            state = DashboardUiState(
                totalSavedInr = 0,
                totalCamerasSkipped = 0,
                todayCamerasSkipped = 0,
                monthSavedInr = 0,
                mostPassedCamera = null,
                recentPasses = emptyList(),
                radarState = RadarUiState(isArmed = false),
                cameraDatasetCount = realCameras.size,
                mapCameras = realCameras,
                hasFineLocation = true,
                hasBackgroundLocation = false
            ),
            revealActive = true,
            snackbarHostState = remember { SnackbarHostState() },
            onToggleArmed = {},
            onToggleMute = {},
            onOpenSettings = {},
            onOpenPermissionSheet = {},
            onSelectPass = {}
        )
    }
}
