package com.example.attendance.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

// "Last synced: 2026-12-21 14:30" (device local time), or "Never synced".
fun lastSyncLabel(lastSyncTime: String?): String {
    if (lastSyncTime == null) return "Never synced"
    return try {
        val local = Instant.parse(lastSyncTime).atZone(ZoneId.systemDefault())
        "Last synced: " + local.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    } catch (e: DateTimeParseException) {
        "Never synced"
    }
}
