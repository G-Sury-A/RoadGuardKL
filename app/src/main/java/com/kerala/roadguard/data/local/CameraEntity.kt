package com.kerala.roadguard.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cameras",
    indices = [Index(value = ["lat", "lon"])]
)
data class CameraEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val district: String,
    val type: String,
    val lat: Double,
    val lon: Double,
    val speedLimitKmh: Int?,
    val isActive: Boolean = true
)
