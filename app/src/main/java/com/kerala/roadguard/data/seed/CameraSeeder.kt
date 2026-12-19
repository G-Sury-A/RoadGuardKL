package com.kerala.roadguard.data.seed

import android.content.res.AssetManager
import com.kerala.roadguard.data.local.CameraDao
import com.kerala.roadguard.data.local.CameraEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class CameraSeeder(
    private val cameraDao: CameraDao,
    private val openAssetStream: () -> java.io.InputStream,
    private val json: Json = DefaultJson
) {
    private val mutex = Mutex()

    /**
     * Idempotent first-launch importer from assets/cameras.json into Room.
     * Returns the number of newly inserted camera rows (0 if already seeded).
     */
    suspend fun seedIfEmpty(): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (cameraDao.count() > 0) {
                return@withContext 0
            }
            val rawJson = openAssetStream().bufferedReader(Charsets.UTF_8).use { it.readText() }
            val entities = parseCamerasJson(rawJson, json)
            if (entities.isEmpty()) {
                return@withContext 0
            }
            val insertResults = cameraDao.insertAll(entities)
            insertResults.count { it != -1L }
        }
    }

    companion object {
        const val ASSET_FILE_NAME = "cameras.json"

        val DefaultJson: Json = Json {
            ignoreUnknownKeys = true
        }

        fun fromAssets(cameraDao: CameraDao, assets: AssetManager): CameraSeeder {
            return CameraSeeder(
                cameraDao = cameraDao,
                openAssetStream = { assets.open(ASSET_FILE_NAME) }
            )
        }

        fun parseCamerasJson(rawJson: String, json: Json = DefaultJson): List<CameraEntity> {
            return json.decodeFromString<List<CameraSeedDto>>(rawJson)
                .asSequence()
                .filter { it.isValidForKerala() }
                .distinctBy { it.id.trim() }
                .map { it.toEntity() }
                .toList()
        }
    }
}
