package com.kerala.roadguard.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DashboardFormatterTest {

    @Test
    fun formatInrNumber_usesIndianDigitGrouping() {
        assertEquals("0", DashboardFormatter.formatInrNumber(0))
        assertEquals("999", DashboardFormatter.formatInrNumber(999))
        assertEquals("1,000", DashboardFormatter.formatInrNumber(1_000))
        assertEquals("12,000", DashboardFormatter.formatInrNumber(12_000))
        assertEquals("1,25,000", DashboardFormatter.formatInrNumber(125_000))
        assertEquals("12,34,567", DashboardFormatter.formatInrNumber(1_234_567))
    }

    @Test
    fun formatDistanceAndSpeed_areCleanAndReadable() {
        assertEquals("--", DashboardFormatter.formatDistanceMeters(null))
        assertEquals("420 m", DashboardFormatter.formatDistanceMeters(419.8))
        assertEquals("1.2 km", DashboardFormatter.formatDistanceMeters(1230.0))
        assertEquals("58 km/h", DashboardFormatter.formatSpeedKmh(57.6f))
    }

    @Test
    fun formatPassTimestamp_labelsTodayYesterdayAndOlderDates() {
        val zone = ZoneId.of("Asia/Kolkata")
        val nowMs = LocalDateTime.of(2026, 12, 19, 18, 30).atZone(zone).toInstant().toEpochMilli()
        val todayMs = LocalDateTime.of(2026, 12, 19, 9, 15).atZone(zone).toInstant().toEpochMilli()
        val yestMs = LocalDateTime.of(2026, 12, 18, 21, 5).atZone(zone).toInstant().toEpochMilli()
        val olderMs = LocalDateTime.of(2026, 12, 10, 14, 0).atZone(zone).toInstant().toEpochMilli()

        assertEquals("Today, 9:15 AM", DashboardFormatter.formatPassTimestamp(todayMs, nowMs, zone))
        assertEquals("Yesterday, 9:05 PM", DashboardFormatter.formatPassTimestamp(yestMs, nowMs, zone))
        assertEquals("10 Dec, 2:00 PM", DashboardFormatter.formatPassTimestamp(olderMs, nowMs, zone))
    }
}
