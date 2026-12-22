package com.kerala.roadguard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kerala.roadguard.data.local.CameraEntity
import com.kerala.roadguard.data.local.PassLogEntity
import com.kerala.roadguard.data.preferences.RadarSettings
import com.kerala.roadguard.service.RadarForegroundService
import com.kerala.roadguard.ui.DashboardScreen
import com.kerala.roadguard.ui.DashboardUiState
import com.kerala.roadguard.ui.components.CameraActionSheet
import com.kerala.roadguard.ui.components.LaunchExperienceOverlay
import com.kerala.roadguard.ui.components.LocationPermissionSheet
import com.kerala.roadguard.ui.components.SettingsBottomSheet
import com.kerala.roadguard.ui.components.UpdateAvailableSheet
import com.kerala.roadguard.ui.theme.RoadGuardTheme
import com.kerala.roadguard.update.AppUpdateInfo
import com.kerala.roadguard.update.UpdateCheckResult
import com.kerala.roadguard.update.UpdateConstants
import com.kerala.roadguard.update.UpdateNotificationScheduler
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var openUpdateTrigger by mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(UpdateConstants.EXTRA_OPEN_UPDATE, false)) {
            openUpdateTrigger++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launchedFromUpdateNotification = intent?.getBooleanExtra(
            UpdateConstants.EXTRA_OPEN_UPDATE,
            false
        ) == true
        val basaltArgb = Color(0xFF121110).toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(basaltArgb),
            navigationBarStyle = SystemBarStyle.dark(basaltArgb)
        )

        val container = (application as RoadGuardApp).container

        setContent {
            RoadGuardTheme {
                val scope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }
                val lifecycleOwner = LocalLifecycleOwner.current

                val totalSaved by container.radarRepository.totalSavedInr.collectAsStateWithLifecycle()
                val totalSkipped by container.radarRepository.totalCamerasSkipped.collectAsStateWithLifecycle()
                val todaySkipped by container.radarRepository.todayCamerasSkipped.collectAsStateWithLifecycle()
                val monthSaved by container.radarRepository.monthSavedInr.collectAsStateWithLifecycle()
                val mostPassed by container.radarRepository.mostPassedCamera.collectAsStateWithLifecycle()
                val recentPasses by container.radarRepository.recentPasses.collectAsStateWithLifecycle()
                val radarState by container.radarEngine.uiState.collectAsStateWithLifecycle()
                val settings by container.radarPreferences.settings.collectAsStateWithLifecycle(
                    initialValue = RadarSettings()
                )

                var cameraCount by remember { mutableIntStateOf(0) }
                var mapCameras by remember { mutableStateOf<List<CameraEntity>>(emptyList()) }
                var initialSkipped by remember { mutableIntStateOf(0) }
                var initialSaved by remember { mutableIntStateOf(0) }
                var introDataReady by remember { mutableStateOf(false) }
                var showLaunchOverlay by remember { mutableStateOf(!launchedFromUpdateNotification) }
                var dashboardRevealActive by remember { mutableStateOf(launchedFromUpdateNotification) }
                var hasFineLocation by remember { mutableStateOf(checkFineLocation()) }
                var hasBackgroundLocation by remember { mutableStateOf(checkBackgroundLocation()) }
                var showSettingsSheet by remember { mutableStateOf(false) }
                var showPermissionSheet by remember { mutableStateOf(false) }
                var pendingArmAfterPermission by remember { mutableStateOf(false) }
                var selectedPass by remember { mutableStateOf<PassLogEntity?>(null) }
                var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
                var isCheckingUpdate by remember { mutableStateOf(false) }
                var isDownloadingUpdate by remember { mutableStateOf(false) }
                var downloadProgress by remember { mutableFloatStateOf(0f) }
                var canInstallUnknownApps by remember {
                    mutableStateOf(container.appUpdateManager.canRequestPackageInstalls())
                }

                fun refreshPermissions() {
                    hasFineLocation = checkFineLocation()
                    hasBackgroundLocation = checkBackgroundLocation()
                    canInstallUnknownApps = container.appUpdateManager.canRequestPackageInstalls()
                }

                // Refresh permission badges whenever user returns from system Settings
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            refreshPermissions()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(Unit) {
                    container.radarRepository.seedIfNeeded()
                    val (skippedSnap, savedSnap) = container.radarRepository.getInitialTotals()
                    cameraCount = container.radarRepository.getCameraCount()
                    mapCameras = container.radarRepository.getActiveCamerasInBox(
                        minLat = 8.0,
                        maxLat = 13.0,
                        minLon = 74.5,
                        maxLon = 77.6
                    )
                    initialSkipped = skippedSnap
                    initialSaved = savedSnap
                    introDataReady = true
                    // Silent background check against GitHub Releases (no-op if offline or no release yet).
                    val result = container.appUpdateManager.checkForUpdate()
                    if (result is UpdateCheckResult.UpdateAvailable) {
                        availableUpdate = result.info
                    }
                }

                LaunchedEffect(openUpdateTrigger) {
                    if (openUpdateTrigger > 0) {
                        val result = container.appUpdateManager.checkForUpdate()
                        if (result is UpdateCheckResult.UpdateAvailable) {
                            availableUpdate = result.info
                        }
                    }
                }

                fun checkForUpdateManually() {
                    if (isCheckingUpdate) return
                    isCheckingUpdate = true
                    scope.launch {
                        when (val result = container.appUpdateManager.checkForUpdate()) {
                            is UpdateCheckResult.UpdateAvailable -> {
                                showSettingsSheet = false
                                availableUpdate = result.info
                            }
                            UpdateCheckResult.UpToDate -> {
                                snackbarHostState.showSnackbar("You're up to date (v${BuildConfig.VERSION_NAME}).")
                            }
                            is UpdateCheckResult.Error -> {
                                snackbarHostState.showSnackbar(result.message)
                            }
                        }
                        isCheckingUpdate = false
                    }
                }

                val notificationLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    // Notification permission is optional; arming continues even if denied.
                    if (pendingArmAfterPermission && hasFineLocation) {
                        pendingArmAfterPermission = false
                        RadarForegroundService.startArmed(this@MainActivity)
                    }
                }

                val foregroundLocationLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { result ->
                    refreshPermissions()
                    val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                    if (granted) {
                        showPermissionSheet = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (pendingArmAfterPermission) {
                            pendingArmAfterPermission = false
                            RadarForegroundService.startArmed(this@MainActivity)
                        }
                    } else {
                        pendingArmAfterPermission = false
                        scope.launch {
                            snackbarHostState.showSnackbar("Location permission is required to arm the radar.")
                        }
                    }
                }

                val backgroundLocationLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    refreshPermissions()
                    showPermissionSheet = false
                }

                fun handleArmToggle() {
                    if (radarState.isArmed) {
                        RadarForegroundService.stop(this@MainActivity)
                        return
                    }
                    refreshPermissions()
                    if (!hasFineLocation) {
                        pendingArmAfterPermission = true
                        showPermissionSheet = true
                        return
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingArmAfterPermission = true
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        RadarForegroundService.startArmed(this@MainActivity)
                    }
                }

                fun requestBackgroundOrSettings() {
                    if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                        backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        showPermissionSheet = false
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", packageName, null)
                        )
                        startActivity(intent)
                    } else {
                        showPermissionSheet = false
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    DashboardScreen(
                        state = DashboardUiState(
                            totalSavedInr = totalSaved,
                            totalCamerasSkipped = totalSkipped,
                            todayCamerasSkipped = todaySkipped,
                            monthSavedInr = monthSaved,
                            mostPassedCamera = mostPassed,
                            recentPasses = recentPasses,
                            radarState = radarState,
                            cameraDatasetCount = cameraCount,
                            mapCameras = mapCameras,
                            hasFineLocation = hasFineLocation,
                            hasBackgroundLocation = hasBackgroundLocation
                        ),
                        revealActive = dashboardRevealActive,
                        snackbarHostState = snackbarHostState,
                        onToggleArmed = ::handleArmToggle,
                        onToggleMute = {
                            if (radarState.isArmed) {
                                RadarForegroundService.toggleMute(this@MainActivity)
                            } else {
                                val nextMuted = container.radarEngine.toggleMuted()
                                scope.launch {
                                    container.radarPreferences.setMuted(nextMuted)
                                }
                            }
                        },
                        onOpenSettings = { showSettingsSheet = true },
                        onOpenPermissionSheet = { showPermissionSheet = true },
                        onSelectPass = { selectedPass = it }
                    )

                    if (showLaunchOverlay) {
                        LaunchExperienceOverlay(
                            totalCamerasSkipped = if (introDataReady) maxOf(initialSkipped, totalSkipped) else 0,
                            totalSavedInr = if (introDataReady) maxOf(initialSaved, totalSaved) else 0,
                            indexedCameraCount = cameraCount,
                            dataReady = introDataReady,
                            onRevealDashboard = { dashboardRevealActive = true },
                            onFinished = { showLaunchOverlay = false }
                        )
                    }
                }

                if (showSettingsSheet) {
                    SettingsBottomSheet(
                        settings = settings,
                        hasFineLocation = hasFineLocation,
                        hasBackgroundLocation = hasBackgroundLocation,
                        voiceClipCount = container.voiceAlertPlayer.alertPoolResIds.size,
                        currentVersionName = BuildConfig.VERSION_NAME,
                        isCheckingUpdate = isCheckingUpdate,
                        onSelectRadiusMode = { mode ->
                            container.radarEngine.setAlertRadiusMode(mode)
                            scope.launch {
                                container.radarPreferences.setAlertRadiusMode(mode)
                            }
                        },
                        onToggleAutoArm = { enabled ->
                            scope.launch {
                                container.radarPreferences.setAutoArmOnAndroidAuto(enabled)
                            }
                        },
                        onPreviewVoice = {
                            container.voiceAlertPlayer.previewVoice()
                        },
                        onOpenLocationSetup = {
                            showSettingsSheet = false
                            showPermissionSheet = true
                        },
                        onToggleUpdateNotifications = { enabled ->
                            scope.launch {
                                container.radarPreferences.setUpdateNotificationsEnabled(enabled)
                            }
                            if (enabled) {
                                UpdateNotificationScheduler.schedule(this@MainActivity)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                UpdateNotificationScheduler.cancel(this@MainActivity)
                            }
                        },
                        onCheckForUpdate = ::checkForUpdateManually,
                        onDismiss = { showSettingsSheet = false }
                    )
                }

                availableUpdate?.let { update ->
                    UpdateAvailableSheet(
                        updateInfo = update,
                        currentVersionName = BuildConfig.VERSION_NAME,
                        isDownloading = isDownloadingUpdate,
                        downloadProgress = downloadProgress,
                        needsInstallPermission = !canInstallUnknownApps,
                        onInstallClick = {
                            if (BuildConfig.IS_PLAY_DISTRIBUTION) {
                                availableUpdate = null
                                container.appUpdateManager.startPlayUpdate(this@MainActivity)
                                return@UpdateAvailableSheet
                            }
                            if (!container.appUpdateManager.canRequestPackageInstalls()) {
                                container.appUpdateManager.openInstallUnknownAppsSettings(this@MainActivity)
                                return@UpdateAvailableSheet
                            }
                            isDownloadingUpdate = true
                            downloadProgress = 0f
                            scope.launch {
                                val downloaded = container.appUpdateManager.downloadApk(update) { progress ->
                                    downloadProgress = progress
                                }
                                isDownloadingUpdate = false
                                downloaded.onSuccess { apkFile ->
                                    availableUpdate = null
                                    container.appUpdateManager.launchInstaller(this@MainActivity, apkFile)
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Update download failed.")
                                }
                            }
                        },
                        onDismiss = { availableUpdate = null }
                    )
                }

                if (showPermissionSheet) {
                    LocationPermissionSheet(
                        hasFineLocation = hasFineLocation,
                        hasBackgroundLocation = hasBackgroundLocation,
                        onRequestForeground = {
                            foregroundLocationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        onRequestBackground = ::requestBackgroundOrSettings,
                        onDismiss = {
                            pendingArmAfterPermission = false
                            showPermissionSheet = false
                        }
                    )
                }

                selectedPass?.let { pass ->
                    CameraActionSheet(
                        pass = pass,
                        onMarkInactive = {
                            selectedPass = null
                            scope.launch {
                                container.radarRepository.markCameraInactive(pass.cameraId)
                                mapCameras = container.radarRepository.getActiveCamerasInBox(
                                    minLat = 8.0,
                                    maxLat = 13.0,
                                    minLon = 74.5,
                                    maxLon = 77.6
                                )
                                cameraCount = mapCameras.size
                                snackbarHostState.showSnackbar("Marked ${pass.cameraName} inactive.")
                            }
                        },
                        onDismiss = { selectedPass = null }
                    )
                }
            }
        }
    }

    private fun checkFineLocation(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkBackgroundLocation(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            checkFineLocation()
        }
    }
}
