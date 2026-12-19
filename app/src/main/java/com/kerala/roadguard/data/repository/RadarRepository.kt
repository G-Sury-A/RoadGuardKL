package com.kerala.roadguard.data.repository

import com.kerala.roadguard.data.local.CameraDao
import com.kerala.roadguard.data.local.CameraEntity
import com.kerala.roadguard.data.local.PassLogDao
import com.kerala.roadguard.data.local.PassLogEntity
import com.kerala.roadguard.data.seed.CameraSeeder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId

class RadarRepository(
    private val cameraDao: CameraDao,
    private val passLogDao: PassLogDao,
    private val cameraSeeder: CameraSeeder,
    scope: CoroutineScope,
    private val clockEpochMs: () -> Long = { System.currentTimeMillis() },
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {
    private val todayStartEpochMs: Long = startOfDayEpochMs(clockEpochMs(), zoneId)
    private val monthStartEpochMs: Long = startOfMonthEpochMs(clockEpochMs(), zoneId)

    val totalSavedInr: StateFlow<Int> = passLogDao
        .observeTotalSavedInr()
        .stateIn(scope, SharingStarted.Eagerly, 0)

    val totalCamerasSkipped: StateFlow<Int> = passLogDao
        .observeTotalCount()
        .stateIn(scope, SharingStarted.Eagerly, 0)

    val todayCamerasSkipped: StateFlow<Int> = passLogDao
        .observeCountSince(todayStartEpochMs)
        .stateIn(scope, SharingStarted.Eagerly, 0)

    val monthSavedInr: StateFlow<Int> = passLogDao
        .observeSavedSince(monthStartEpochMs)
        .stateIn(scope, SharingStarted.Eagerly, 0)

    val recentPasses: StateFlow<List<PassLogEntity>> = passLogDao
        .observeRecent(limit = 50)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val mostPassedCamera: StateFlow<String?> = passLogDao
        .observeMostPassedCameraName()
        .stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun seedIfNeeded(): Int = cameraSeeder.seedIfEmpty()

    suspend fun getCameraCount(): Int = cameraDao.count()

    suspend fun getInitialTotals(): Pair<Int, Int> {
        return passLogDao.getTotalCount() to passLogDao.getTotalSavedInr()
    }

    suspend fun markCameraInactive(cameraId: String) {
        cameraDao.markInactive(cameraId)
    }

    suspend fun getActiveCamerasInBox(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<CameraEntity> {
        return cameraDao.getActiveInBox(minLat, maxLat, minLon, maxLon)
    }

    suspend fun recordCameraPass(
        cameraId: String,
        cameraName: String,
        passedAtEpochMs: Long = clockEpochMs(),
        passSpeedKmh: Float,
        savedInr: Int = PassLogEntity.DEFAULT_SAVED_INR
    ): Long {
        return passLogDao.insert(
            PassLogEntity(
                cameraId = cameraId,
                cameraName = cameraName,
                passedAtEpochMs = passedAtEpochMs,
                passSpeedKmh = passSpeedKmh,
                savedInr = savedInr
            )
        )
    }

    companion object {
        fun startOfDayEpochMs(epochMs: Long, zoneId: ZoneId): Long {
            return Instant.ofEpochMilli(epochMs)
                .atZone(zoneId)
                .toLocalDate()
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
        }

        fun startOfMonthEpochMs(epochMs: Long, zoneId: ZoneId): Long {
            return Instant.ofEpochMilli(epochMs)
                .atZone(zoneId)
                .toLocalDate()
                .withDayOfMonth(1)
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
        }
    }
}
