package com.kerala.roadguard.data

import com.kerala.roadguard.data.local.CameraDao
import com.kerala.roadguard.data.local.CameraEntity
import com.kerala.roadguard.data.local.PassLogDao
import com.kerala.roadguard.data.local.PassLogEntity
import com.kerala.roadguard.data.repository.RadarRepository
import com.kerala.roadguard.data.seed.CameraSeedDto
import com.kerala.roadguard.data.seed.CameraSeeder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@OptIn(ExperimentalCoroutinesApi::class)
class CameraDatasetAndRepositoryTest {

    private fun readProductionCamerasJson(): String {
        val candidates = listOf(
            File("src/main/assets/cameras.json"),
            File("app/src/main/assets/cameras.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate cameras.json from cwd=${File(".").absolutePath}")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun productionCamerasJson_deserializesWithZeroMalformedCoordinates() {
        val rawJson = readProductionCamerasJson()
        val rawDtos = CameraSeeder.DefaultJson.decodeFromString<List<CameraSeedDto>>(rawJson)
        val parsed = CameraSeeder.parseCamerasJson(rawJson)

        assertTrue("Expected real Kerala cameras in cameras.json", rawDtos.isNotEmpty())
        assertEquals("Every DTO in production asset must be valid", rawDtos.size, parsed.size)

        val uniqueIds = parsed.map { it.id }.toSet()
        assertEquals("Camera IDs must be unique", parsed.size, uniqueIds.size)

        parsed.forEach { cam ->
            assertTrue("ID blank for $cam", cam.id.isNotBlank())
            assertTrue("Name blank for $cam", cam.name.isNotBlank())
            assertTrue("District blank for $cam", cam.district.isNotBlank())
            assertTrue("Invalid type for $cam", cam.type in CameraSeedDto.VALID_TYPES)
            assertTrue("Lat out of Kerala bounds for $cam", cam.lat in 8.0..13.0)
            assertTrue("Lon out of Kerala bounds for $cam", cam.lon in 74.5..77.6)
            assertTrue("Camera should default active: $cam", cam.isActive)
        }
    }

    @Test
    fun productionCamerasJson_hasNoDuplicatesWithin25Meters() {
        val rawJson = readProductionCamerasJson()
        val parsed = CameraSeeder.parseCamerasJson(rawJson)

        var closePairs = 0
        for (i in parsed.indices) {
            for (j in i + 1 until parsed.size) {
                val a = parsed[i]
                val b = parsed[j]
                if (kotlin.math.abs(a.lat - b.lat) > 0.0005) continue
                if (kotlin.math.abs(a.lon - b.lon) > 0.0005) continue
                if (haversineMeters(a.lat, a.lon, b.lat, b.lon) <= 25.0) {
                    closePairs++
                }
            }
        }
        assertEquals("Expected zero camera pairs within 25 meters", 0, closePairs)
    }

    @Test
    fun seeder_isIdempotentAndBoundingBoxQueryMatchesExpectedCameras() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repoScope = CoroutineScope(SupervisorJob() + dispatcher)
        val cameraDao = FakeCameraDao()
        val passLogDao = FakePassLogDao()
        val rawJson = readProductionCamerasJson()
        val seeder = CameraSeeder(
            cameraDao = cameraDao,
            openAssetStream = { rawJson.byteInputStream(Charsets.UTF_8) }
        )

        val zone = ZoneId.of("Asia/Kolkata")
        val nowMs = LocalDate.of(2026, 12, 19).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

        val repository = RadarRepository(
            cameraDao = cameraDao,
            passLogDao = passLogDao,
            cameraSeeder = seeder,
            scope = repoScope,
            clockEpochMs = { nowMs },
            zoneId = zone
        )

        val firstInsert = repository.seedIfNeeded()
        val secondInsert = repository.seedIfNeeded()
        assertTrue(firstInsert > 600)
        assertEquals(0, secondInsert)
        assertEquals(firstInsert, repository.getCameraCount())

        // Bounding box around central Thiruvananthapuram (8.47..8.53, 76.92..76.97)
        val tvmMatches = repository.getActiveCamerasInBox(
            minLat = 8.47,
            maxLat = 8.53,
            minLon = 76.92,
            maxLon = 76.97
        )
        assertTrue("Expected cameras in central Thiruvananthapuram", tvmMatches.isNotEmpty())
        assertTrue(tvmMatches.all { it.lat in 8.47..8.53 && it.lon in 76.92..76.97 })
        assertTrue(tvmMatches.any { it.district == "Thiruvananthapuram" })

        // Mark one camera inactive and ensure it disappears from bounding-box results
        val deactivated = tvmMatches.first()
        repository.markCameraInactive(deactivated.id)
        val afterDeactivate = repository.getActiveCamerasInBox(
            minLat = 8.47,
            maxLat = 8.53,
            minLon = 76.92,
            maxLon = 76.97
        )
        assertFalse(afterDeactivate.any { it.id == deactivated.id })

        // Re-seeding must not restore or overwrite user-deactivated camera
        assertEquals(0, repository.seedIfNeeded())
        assertFalse(cameraDao.getById(deactivated.id)!!.isActive)

        // Verify empty bounding box outside Kerala
        val emptyBox = repository.getActiveCamerasInBox(
            minLat = 13.5,
            maxLat = 14.0,
            minLon = 78.0,
            maxLon = 79.0
        )
        assertTrue(emptyBox.isEmpty())

        // Record passes (one last month, two today) and assert StateFlow aggregations
        val lastMonthMs = LocalDate.of(2026, 11, 20).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val kochiCam = repository.getActiveCamerasInBox(9.95, 10.02, 76.25, 76.33).first()

        repository.recordCameraPass(deactivated.id, deactivated.name, lastMonthMs, 54f)
        repository.recordCameraPass(kochiCam.id, kochiCam.name, nowMs - 60_000L, 48f)
        repository.recordCameraPass(kochiCam.id, kochiCam.name, nowMs, 52f)
        advanceUntilIdle()

        assertEquals(3000, repository.totalSavedInr.value)
        assertEquals(3, repository.totalCamerasSkipped.value)
        assertEquals(2, repository.todayCamerasSkipped.value)
        assertEquals(2000, repository.monthSavedInr.value)
        assertEquals(kochiCam.name, repository.mostPassedCamera.value)
        assertEquals(3, repository.recentPasses.value.size)
        assertNotNull(repository.recentPasses.value.firstOrNull())
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dp = Math.toRadians(lat2 - lat1)
        val dl = Math.toRadians(lon2 - lon1)
        val a = sin(dp / 2.0) * sin(dp / 2.0) +
            cos(p1) * cos(p2) * sin(dl / 2.0) * sin(dl / 2.0)
        return 2.0 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}

private class FakeCameraDao : CameraDao {
    private val store = linkedMapOf<String, CameraEntity>()

    override suspend fun count(): Int = store.size

    override suspend fun insertAll(cameras: List<CameraEntity>): List<Long> {
        return cameras.mapIndexed { idx, cam ->
            if (store.containsKey(cam.id)) {
                -1L
            } else {
                store[cam.id] = cam
                (idx + 1).toLong()
            }
        }
    }

    override suspend fun markInactive(cameraId: String) {
        store[cameraId]?.let { store[cameraId] = it.copy(isActive = false) }
    }

    override suspend fun getActiveInBox(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<CameraEntity> {
        return store.values.filter {
            it.isActive && it.lat in minLat..maxLat && it.lon in minLon..maxLon
        }
    }

    override suspend fun getById(cameraId: String): CameraEntity? = store[cameraId]
}

private class FakePassLogDao : PassLogDao {
    private val rows = MutableStateFlow<List<PassLogEntity>>(emptyList())
    private var nextId = 1L

    override suspend fun insert(entry: PassLogEntity): Long {
        val saved = entry.copy(id = nextId++)
        rows.value = rows.value + saved
        return saved.id
    }

    override fun observeTotalSavedInr(): Flow<Int> = rows.map { list -> list.sumOf { it.savedInr } }

    override suspend fun getTotalSavedInr(): Int = rows.value.sumOf { it.savedInr }

    override fun observeTotalCount(): Flow<Int> = rows.map { it.size }

    override suspend fun getTotalCount(): Int = rows.value.size

    override fun observeCountSince(sinceEpochMs: Long): Flow<Int> =
        rows.map { list -> list.count { it.passedAtEpochMs >= sinceEpochMs } }

    override fun observeSavedSince(sinceEpochMs: Long): Flow<Int> =
        rows.map { list -> list.filter { it.passedAtEpochMs >= sinceEpochMs }.sumOf { it.savedInr } }

    override fun observeRecent(limit: Int): Flow<List<PassLogEntity>> =
        rows.map { list -> list.sortedByDescending { it.passedAtEpochMs }.take(limit) }

    override fun observeMostPassedCameraName(): Flow<String?> = rows.map { list ->
        list.groupBy { it.cameraId }
            .maxWithOrNull(
                compareBy<Map.Entry<String, List<PassLogEntity>>> { it.value.size }
                    .thenBy { entry -> entry.value.maxOf { it.passedAtEpochMs } }
            )
            ?.value
            ?.firstOrNull()
            ?.cameraName
    }
}
