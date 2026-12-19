package com.kerala.roadguard.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PassLogDao {
    @Insert
    suspend fun insert(entry: PassLogEntity): Long

    @Query("SELECT COALESCE(SUM(savedInr), 0) FROM pass_logs")
    fun observeTotalSavedInr(): Flow<Int>

    @Query("SELECT COALESCE(SUM(savedInr), 0) FROM pass_logs")
    suspend fun getTotalSavedInr(): Int

    @Query("SELECT COUNT(*) FROM pass_logs")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM pass_logs")
    suspend fun getTotalCount(): Int

    @Query("SELECT COUNT(*) FROM pass_logs WHERE passedAtEpochMs >= :sinceEpochMs")
    fun observeCountSince(sinceEpochMs: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(savedInr), 0) FROM pass_logs WHERE passedAtEpochMs >= :sinceEpochMs")
    fun observeSavedSince(sinceEpochMs: Long): Flow<Int>

    @Query("SELECT * FROM pass_logs ORDER BY passedAtEpochMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<PassLogEntity>>

    @Query(
        """
        SELECT cameraName FROM pass_logs
        GROUP BY cameraId
        ORDER BY COUNT(*) DESC, MAX(passedAtEpochMs) DESC
        LIMIT 1
        """
    )
    fun observeMostPassedCameraName(): Flow<String?>
}
