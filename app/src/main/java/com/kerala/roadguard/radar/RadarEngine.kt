package com.kerala.roadguard.radar

import com.kerala.roadguard.data.local.CameraEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class RadarTick(
    val lat: Double,
    val lon: Double,
    val speedKmh: Float,
    val bearingDegrees: Float
)

/**
 * Pure Kotlin two-stage camera radar state machine:
 *   IDLE -> ALERTED -> CLEARED -> COOLDOWN_5_MIN
 *
 * - Heading evaluation for new alerts is frozen when speedKmh < 10 km/h.
 * - Forward directional cone is ±25° within the computed alert radius.
 * - Stage 2 clear requires closing within <= 65 m of an ALERTED camera within 90 s,
 *   then moving away for 2 consecutive GPS ticks.
 * - Cleared cameras are locked in a 5-minute cooldown to prevent double-alerts
 *   or double-counting in slow traffic.
 */
class RadarEngine(
    private val clockEpochMs: () -> Long = { System.currentTimeMillis() },
    private val onCameraAlert: (camera: CameraEntity, distanceMeters: Double, speedKmh: Float) -> Unit = { _, _, _ -> },
    private val onCameraCleared: (camera: CameraEntity, passSpeedKmh: Float, clearedAtEpochMs: Long) -> Unit = { _, _, _ -> },
    initialRadiusMode: AlertRadiusMode = AlertRadiusMode.SPEED_SCALED
) {
    private enum class CameraStage {
        IDLE,
        ALERTED,
        CLEARED,
        COOLDOWN_5_MIN
    }

    private data class PendingAlert(
        val camera: CameraEntity,
        val alertedAtMs: Long,
        var minDistanceMeters: Double,
        var lastDistanceMeters: Double,
        var passSpeedKmh: Float,
        var enteredClearZone: Boolean,
        var movingAwayTicks: Int
    )

    private val _uiState = MutableStateFlow(RadarUiState())
    val uiState: StateFlow<RadarUiState> = _uiState.asStateFlow()

    @Volatile
    private var alertRadiusMode: AlertRadiusMode = initialRadiusMode

    private val cameraStages = mutableMapOf<String, CameraStage>()
    private val pendingAlerts = mutableMapOf<String, PendingAlert>()
    private val cooldownUntilMs = mutableMapOf<String, Long>()

    @Synchronized
    fun setAlertRadiusMode(mode: AlertRadiusMode) {
        alertRadiusMode = mode
    }

    @Synchronized
    fun getAlertRadiusMode(): AlertRadiusMode = alertRadiusMode

    @Synchronized
    fun setArmed(armed: Boolean) {
        if (!armed) {
            pendingAlerts.clear()
            cameraStages.clear()
            cooldownUntilMs.clear()
        }
        _uiState.update { state ->
            if (armed) {
                state.copy(isArmed = true)
            } else {
                state.copy(
                    isArmed = false,
                    currentSpeedKmh = 0f,
                    nearestCameraAhead = null,
                    distanceMeters = null
                )
            }
        }
    }

    @Synchronized
    fun setMuted(muted: Boolean) {
        _uiState.update { it.copy(isMuted = muted) }
    }

    @Synchronized
    fun toggleMuted(): Boolean {
        val next = !_uiState.value.isMuted
        _uiState.update { it.copy(isMuted = next) }
        return next
    }

    /**
     * Evaluates a single GPS tick against active cameras in the ~1 km bounding box.
     */
    @Synchronized
    fun onLocationUpdate(
        tick: RadarTick,
        nearbyActiveCameras: List<CameraEntity>
    ): RadarUiState {
        val nowMs = clockEpochMs()
        if (!_uiState.value.isArmed) {
            return _uiState.value
        }

        val speedKmh = tick.speedKmh.coerceAtLeast(0f)
        val isMuted = _uiState.value.isMuted
        val cameraById = nearbyActiveCameras.associateBy { it.id }

        // 1. Expire finished cooldowns
        val expiredCooldowns = cooldownUntilMs.entries
            .filter { nowMs >= it.value }
            .map { it.key }
        expiredCooldowns.forEach { id ->
            cooldownUntilMs.remove(id)
            cameraStages[id] = CameraStage.IDLE
        }

        // 2. Advance or expire Stage 2 pending alerts (even if vehicle slows below 10 km/h)
        val pendingIterator = pendingAlerts.entries.iterator()
        while (pendingIterator.hasNext()) {
            val (cameraId, pending) = pendingIterator.next()
            if (nowMs - pending.alertedAtMs > CLEAR_WINDOW_MS) {
                pendingIterator.remove()
                cameraStages[cameraId] = CameraStage.IDLE
                continue
            }

            val cam = cameraById[cameraId] ?: pending.camera
            val distance = RadarMath.haversineMeters(tick.lat, tick.lon, cam.lat, cam.lon)

            if (distance <= CLEAR_PROXIMITY_METERS) {
                pending.enteredClearZone = true
                if (distance <= pending.minDistanceMeters) {
                    pending.minDistanceMeters = distance
                    pending.passSpeedKmh = speedKmh
                }
            }

            if (pending.enteredClearZone) {
                if (distance > pending.lastDistanceMeters + RECEDING_EPSILON_METERS) {
                    pending.movingAwayTicks++
                } else if (distance <= pending.lastDistanceMeters) {
                    pending.movingAwayTicks = 0
                }
            }

            pending.lastDistanceMeters = distance

            if (pending.enteredClearZone && pending.movingAwayTicks >= REQUIRED_RECEDING_TICKS) {
                // Stage 2: CLEARED -> immediately lock into COOLDOWN_5_MIN
                pendingIterator.remove()
                cameraStages[cameraId] = CameraStage.CLEARED
                onCameraCleared(cam, pending.passSpeedKmh, nowMs)
                cameraStages[cameraId] = CameraStage.COOLDOWN_5_MIN
                cooldownUntilMs[cameraId] = nowMs + COOLDOWN_MS
            }
        }

        // 3. Speed-gated heading evaluation (< 10 km/h freezes heading checks)
        if (speedKmh < MIN_HEADING_SPEED_KMH) {
            val updated = _uiState.value.copy(currentSpeedKmh = speedKmh)
            _uiState.value = updated
            return updated
        }

        val alertRadiusMeters = RadarMath.computeAlertRadiusMeters(speedKmh, alertRadiusMode)
        var nearestAhead: CameraEntity? = null
        var nearestAheadDistance = Double.MAX_VALUE
        var lastAlertTs = _uiState.value.lastAlertTimestamp

        var alertCandidate: CameraEntity? = null
        var alertCandidateDistance = Double.MAX_VALUE

        for (cam in nearbyActiveCameras) {
            if (!cam.isActive) continue
            val distance = RadarMath.haversineMeters(tick.lat, tick.lon, cam.lat, cam.lon)
            if (distance > QUERY_RADIUS_METERS) continue

            val targetBearing = RadarMath.bearingDegrees(tick.lat, tick.lon, cam.lat, cam.lon)
            val delta = RadarMath.angularDeltaDegrees(tick.bearingDegrees.toDouble(), targetBearing)
            if (delta > HEADING_CONE_HALF_ANGLE_DEG) continue

            if (distance < nearestAheadDistance) {
                nearestAhead = cam
                nearestAheadDistance = distance
            }

            val stage = cameraStages[cam.id] ?: CameraStage.IDLE
            if (stage == CameraStage.IDLE && distance <= alertRadiusMeters && distance < alertCandidateDistance) {
                alertCandidate = cam
                alertCandidateDistance = distance
            }
        }

        // 4. Stage 1: Fire alert for the closest eligible camera entering the forward cone
        if (alertCandidate != null) {
            val enteredClearZone = alertCandidateDistance <= CLEAR_PROXIMITY_METERS
            cameraStages[alertCandidate.id] = CameraStage.ALERTED
            pendingAlerts[alertCandidate.id] = PendingAlert(
                camera = alertCandidate,
                alertedAtMs = nowMs,
                minDistanceMeters = alertCandidateDistance,
                lastDistanceMeters = alertCandidateDistance,
                passSpeedKmh = speedKmh,
                enteredClearZone = enteredClearZone,
                movingAwayTicks = 0
            )
            lastAlertTs = nowMs
            if (!isMuted) {
                onCameraAlert(alertCandidate, alertCandidateDistance, speedKmh)
            }
        }

        val updated = RadarUiState(
            isArmed = true,
            isMuted = isMuted,
            currentSpeedKmh = speedKmh,
            nearestCameraAhead = nearestAhead,
            distanceMeters = if (nearestAhead != null) nearestAheadDistance else null,
            lastAlertTimestamp = lastAlertTs
        )
        _uiState.value = updated
        return updated
    }

    companion object {
        const val QUERY_RADIUS_METERS = 1_000.0
        const val MIN_HEADING_SPEED_KMH = 10f
        const val HEADING_CONE_HALF_ANGLE_DEG = 25.0
        const val CLEAR_PROXIMITY_METERS = 65.0
        const val CLEAR_WINDOW_MS = 90_000L
        const val COOLDOWN_MS = 300_000L
        const val REQUIRED_RECEDING_TICKS = 2
        const val RECEDING_EPSILON_METERS = 0.5
    }
}
