package com.kerala.roadguard.radar

enum class AlertRadiusMode(val storageKey: String, val label: String) {
    FIXED_300M("fixed_300m", "300 m"),
    FIXED_500M("fixed_500m", "500 m"),
    SPEED_SCALED("speed_scaled", "Auto Speed");

    companion object {
        fun fromStorageKey(key: String?): AlertRadiusMode {
            return entries.firstOrNull { it.storageKey == key } ?: SPEED_SCALED
        }
    }
}
