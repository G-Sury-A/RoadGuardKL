package com.kerala.roadguard.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.kerala.roadguard.MainActivity
import com.kerala.roadguard.R
import com.kerala.roadguard.RoadGuardApp
import com.kerala.roadguard.di.AppContainer
import com.kerala.roadguard.radar.RadarEngine
import com.kerala.roadguard.radar.RadarMath
import com.kerala.roadguard.radar.RadarTick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class RadarForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var container: AppContainer
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var notificationManager: NotificationManager

    private var isHighRateMode: Boolean = false
    private var lastLocation: Location? = null
    private var locationUpdatesStarted: Boolean = false
    private var settingsJob: Job? = null
    private var uiStateJob: Job? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            handleLocation(location)
        }
    }

    override fun onCreate() {
        super.onCreate()
        container = (application as RoadGuardApp).container
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISARM -> {
                disarmAndStop()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_MUTE -> {
                val nextMuted = container.radarEngine.toggleMuted()
                serviceScope.launch(Dispatchers.IO) {
                    container.radarPreferences.setMuted(nextMuted)
                }
                if (container.radarEngine.uiState.value.isArmed) {
                    updateNotification()
                }
                return START_STICKY
            }

            else -> {
                armAndStart()
                return START_STICKY
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopLocationUpdates()
        settingsJob?.cancel()
        uiStateJob?.cancel()
        serviceScope.cancel()
        container.radarEngine.setArmed(false)
        super.onDestroy()
    }

    private fun armAndStart() {
        if (!hasLocationPermission()) {
            Log.w(TAG, "Cannot arm radar without location permission")
            stopSelf()
            return
        }

        container.radarEngine.setArmed(true)
        startForegroundCompat(buildNotification())
        observePreferencesAndUiState()
        startLocationUpdates(highRate = false)

        serviceScope.launch(Dispatchers.IO) {
            container.radarRepository.seedIfNeeded()
        }
    }

    private fun disarmAndStop() {
        stopLocationUpdates()
        container.radarEngine.setArmed(false)
        container.voiceAlertPlayer.stopAndRelease()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun observePreferencesAndUiState() {
        if (settingsJob == null) {
            settingsJob = serviceScope.launch {
                container.radarPreferences.settings.collectLatest { settings ->
                    container.radarEngine.setAlertRadiusMode(settings.alertRadiusMode)
                    container.radarEngine.setMuted(settings.isMuted)
                    if (container.radarEngine.uiState.value.isArmed) {
                        updateNotification()
                    }
                }
            }
        }
        if (uiStateJob == null) {
            uiStateJob = serviceScope.launch {
                container.radarEngine.uiState.collectLatest { state ->
                    if (state.isArmed) {
                        updateNotification()
                    }
                }
            }
        }
    }

    private fun handleLocation(location: Location) {
        val speedKmh = if (location.hasSpeed()) {
            (location.speed * 3.6f).coerceAtLeast(0f)
        } else {
            0f
        }

        val bearingDeg = when {
            location.hasBearing() -> location.bearing
            lastLocation != null && speedKmh >= RadarEngine.MIN_HEADING_SPEED_KMH -> {
                val prev = lastLocation!!
                RadarMath.bearingDegrees(
                    prev.latitude,
                    prev.longitude,
                    location.latitude,
                    location.longitude
                ).toFloat()
            }
            else -> 0f
        }
        lastLocation = location

        // Dynamic speed-gated polling: 1 Hz high-accuracy >= 10 km/h, 8s balanced < 10 km/h.
        val shouldUseHighRate = speedKmh >= RadarEngine.MIN_HEADING_SPEED_KMH
        if (shouldUseHighRate != isHighRateMode) {
            startLocationUpdates(highRate = shouldUseHighRate)
        }

        val tick = RadarTick(
            lat = location.latitude,
            lon = location.longitude,
            speedKmh = speedKmh,
            bearingDegrees = bearingDeg
        )

        serviceScope.launch(Dispatchers.IO) {
            val box = RadarMath.boundingBoxAround(
                lat = tick.lat,
                lon = tick.lon,
                radiusMeters = RadarEngine.QUERY_RADIUS_METERS
            )
            val nearby = container.radarRepository.getActiveCamerasInBox(
                minLat = box.minLat,
                maxLat = box.maxLat,
                minLon = box.minLon,
                maxLon = box.maxLon
            )
            container.radarEngine.onLocationUpdate(tick, nearby)
        }
    }

    @Suppress("MissingPermission")
    private fun startLocationUpdates(highRate: Boolean) {
        if (!hasLocationPermission()) return
        if (locationUpdatesStarted && isHighRateMode == highRate) return

        if (locationUpdatesStarted) {
            fusedClient.removeLocationUpdates(locationCallback)
        }

        val request = if (highRate) {
            LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, HIGH_RATE_INTERVAL_MS)
                .setMinUpdateIntervalMillis(HIGH_RATE_MIN_INTERVAL_MS)
                .setWaitForAccurateLocation(false)
                .build()
        } else {
            LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, LOW_RATE_INTERVAL_MS)
                .setMinUpdateIntervalMillis(LOW_RATE_MIN_INTERVAL_MS)
                .setWaitForAccurateLocation(false)
                .build()
        }

        try {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            isHighRateMode = highRate
            locationUpdatesStarted = true
        } catch (se: SecurityException) {
            Log.e(TAG, "Lost location permission while requesting updates", se)
            disarmAndStop()
        }
    }

    private fun stopLocationUpdates() {
        if (locationUpdatesStarted) {
            fusedClient.removeLocationUpdates(locationCallback)
            locationUpdatesStarted = false
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun startForegroundCompat(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun updateNotification() {
        notificationManager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val uiState = container.radarEngine.uiState.value
        val openAppIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIntent = PendingIntent.getService(
            this,
            REQ_TOGGLE_MUTE,
            Intent(this, RadarForegroundService::class.java).apply {
                action = ACTION_TOGGLE_MUTE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disarmIntent = PendingIntent.getService(
            this,
            REQ_DISARM,
            Intent(this, RadarForegroundService::class.java).apply {
                action = ACTION_DISARM
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val speedText = "${uiState.currentSpeedKmh.toInt()} km/h"
        val statusText = when {
            uiState.nearestCameraAhead != null && uiState.distanceMeters != null ->
                "${uiState.nearestCameraAhead.name} · ${uiState.distanceMeters.toInt()} m"
            uiState.isMuted -> "Armed (muted) · $speedText"
            else -> "Armed · $speedText · Clear ahead"
        }

        val muteLabel = if (uiState.isMuted) {
            getString(R.string.notification_action_unmute)
        } else {
            getString(R.string.notification_action_mute)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_radar)
            .setContentTitle(getString(R.string.notification_radar_title))
            .setContentText(statusText)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, muteLabel, muteIntent)
            .addAction(0, getString(R.string.notification_action_disarm), disarmIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "RadarForegroundService"
        private const val CHANNEL_ID = "roadguard_radar_channel"
        private const val NOTIFICATION_ID = 1001

        private const val REQ_OPEN_APP = 10
        private const val REQ_TOGGLE_MUTE = 11
        private const val REQ_DISARM = 12

        private const val LOW_RATE_INTERVAL_MS = 8_000L
        private const val LOW_RATE_MIN_INTERVAL_MS = 5_000L
        private const val HIGH_RATE_INTERVAL_MS = 1_000L
        private const val HIGH_RATE_MIN_INTERVAL_MS = 500L

        const val ACTION_ARM = "com.kerala.roadguard.action.ARM"
        const val ACTION_DISARM = "com.kerala.roadguard.action.DISARM"
        const val ACTION_TOGGLE_MUTE = "com.kerala.roadguard.action.TOGGLE_MUTE"

        fun startArmed(context: Context) {
            val intent = Intent(context, RadarForegroundService::class.java).apply {
                action = ACTION_ARM
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RadarForegroundService::class.java).apply {
                action = ACTION_DISARM
            }
            context.startService(intent)
        }

        fun toggleMute(context: Context) {
            val intent = Intent(context, RadarForegroundService::class.java).apply {
                action = ACTION_TOGGLE_MUTE
            }
            context.startService(intent)
        }
    }
}
