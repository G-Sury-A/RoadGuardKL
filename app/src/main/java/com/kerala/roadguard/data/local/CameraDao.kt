package com.kerala.roadguard.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CameraDao {
    @Query("SELECT COUNT(*) FROM cameras")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(cameras: List<CameraEntity>): List<Long>

    @Query("UPDATE cameras SET isActive = 0 WHERE id = :cameraId")
    suspend fun markInactive(cameraId: String)

    @Query(
        """
        SELECT * FROM cameras
        WHERE isActive = 1
          AND lat BETWEEN :minLat AND :maxLat
          AND lon BETWEEN :minLon AND :maxLon
        """
    )
    suspend fun getActiveInBox(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<CameraEntity>

    @Query("SELECT * FROM cameras WHERE id = :cameraId LIMIT 1")
    suspend fun getById(cameraId: String): CameraEntity?
}
