package com.example.myvoronesh.core.utils

import com.example.myvoronesh.core.platform.currentTimeMillis

/**
 * Formats epoch milliseconds into an ISO-8601 UTC instant string (e.g. "2026-12-16T15:30:00Z")
 * without platform-specific date APIs so it works identically across Android, iOS, and JVM host tests.
 */
fun formatEpochMillisToIso8601Utc(epochMillis: Long): String {
    val totalSeconds = floorDiv(epochMillis, 1000L)
    val daysSinceEpoch = floorDiv(totalSeconds, 86400L)
    val secondsOfDay = floorMod(totalSeconds, 86400L).toInt()

    val hour = secondsOfDay / 3600
    val minute = (secondsOfDay % 3600) / 60
    val second = secondsOfDay % 60

    // Howard Hinnant's civil-from-days algorithm (0 = 1970-01-01)
    val z = daysSinceEpoch + 719468L
    val era = (if (z >= 0L) z else z - 146096L) / 146097L
    val doe = (z - era * 146097L).toInt()
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val y = yoe + era * 400L
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val day = doy - (153 * mp + 2) / 5 + 1
    val month = mp + (if (mp < 10) 3 else -9)
    val year = y + (if (month <= 2) 1 else 0)

    return buildString(20) {
        append(year.toString().padStart(4, '0'))
        append('-')
        append(month.toString().padStart(2, '0'))
        append('-')
        append(day.toString().padStart(2, '0'))
        append('T')
        append(hour.toString().padStart(2, '0'))
        append(':')
        append(minute.toString().padStart(2, '0'))
        append(':')
        append(second.toString().padStart(2, '0'))
        append('Z')
    }
}

fun currentIsoUtcTimestamp(): String = formatEpochMillisToIso8601Utc(currentTimeMillis())

private fun floorDiv(a: Long, b: Long): Long {
    val q = a / b
    return if ((a xor b) < 0L && q * b != a) q - 1L else q
}

private fun floorMod(a: Long, b: Long): Long = a - floorDiv(a, b) * b
