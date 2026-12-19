package com.kerala.roadguard.data.seed

import com.kerala.roadguard.data.local.CameraEntity
import kotlinx.serialization.Serializable

@Serializable
data class CameraSeedDto(
    val id: String,
    val name: String,
    val district: String,
    val type: String,
    val lat: Double,
    val lon: Double,
    val speedLimitKmh: Int? = null,
    val isActive: Boolean = true
) {
    fun isValidForKerala(): Boolean {
        return id.isNotBlank() &&
            name.isNotBlank() &&
            district.isNotBlank() &&
            type in VALID_TYPES &&
            lat.isFinite() &&
            lon.isFinite() &&
            lat in KERALA_LAT_RANGE &&
            lon in KERALA_LON_RANGE
    }

    fun toEntity(): CameraEntity {
        return CameraEntity(
            id = id.trim(),
            name = name.trim(),
            district = district.trim(),
            type = type.trim(),
            lat = lat,
            lon = lon,
            speedLimitKmh = speedLimitKmh,
            isActive = isActive
        )
    }

    companion object {
        val VALID_TYPES = setOf("AI_CAMERA", "SPEED", "RED_LIGHT", "LEGACY")
        val KERALA_LAT_RANGE = 8.0..13.0
        val KERALA_LON_RANGE = 74.5..77.6
    }
}
