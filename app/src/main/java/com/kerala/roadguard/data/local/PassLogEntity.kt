package com.kerala.roadguard.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pass_logs",
    indices = [Index(value = ["passedAtEpochMs"]), Index(value = ["cameraId"])]
)
data class PassLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val cameraId: String,
    val cameraName: String,
    val passedAtEpochMs: Long,
    val passSpeedKmh: Float,
    val savedInr: Int = DEFAULT_SAVED_INR
) {
    companion object {
        const val DEFAULT_SAVED_INR = 1000
    }
}
