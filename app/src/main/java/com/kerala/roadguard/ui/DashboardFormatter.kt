package com.kerala.roadguard.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object DashboardFormatter {
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val dayMonthTimeFormatter = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)

    /**
     * Formats an integer amount using Indian digit grouping (e.g., 12000 -> "12,000",
     * 100000 -> "1,00,000").
     */
    fun formatInrNumber(amount: Int): String {
        val isNegative = amount < 0
        val digits = kotlin.math.abs(amount.toLong()).toString()
        val formatted = if (digits.length <= 3) {
            digits
        } else {
            val lastThree = digits.takeLast(3)
            val rest = digits.dropLast(3)
            val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
            "$groupedRest,$lastThree"
        }
        return if (isNegative) "-$formatted" else formatted
    }

    fun formatInrWithSymbol(amount: Int): String = "₹ ${formatInrNumber(amount)}"

    fun formatDistanceMeters(meters: Double?): String {
        if (meters == null || !meters.isFinite()) return "--"
        val rounded = meters.roundToInt().coerceAtLeast(0)
        return if (rounded >= 1000) {
            String.format(Locale.ENGLISH, "%.1f km", rounded / 1000.0)
        } else {
            "$rounded m"
        }
    }

    fun formatSpeedKmh(speedKmh: Float): String {
        return "${speedKmh.roundToInt().coerceAtLeast(0)} km/h"
    }

    fun formatPassTimestamp(
        epochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val passZdt = Instant.ofEpochMilli(epochMs).atZone(zoneId)
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val passDate = passZdt.toLocalDate()
        return when (passDate) {
            today -> "Today, ${passZdt.format(timeFormatter)}"
            today.minusDays(1) -> "Yesterday, ${passZdt.format(timeFormatter)}"
            else -> passZdt.format(dayMonthTimeFormatter)
        }
    }
}
