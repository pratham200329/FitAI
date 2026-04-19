// FILE: app/src/main/java/com/fitai/util/DateUtils.kt
package com.fitai.util

import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object DateUtils {
    fun getStartOfDay(): Instant {
        return LocalDateTime.now()
            .with(LocalTime.MIN)
            .atZone(ZoneId.systemDefault())
            .toInstant()
    }

    fun getEndOfDay(): Instant {
        return LocalDateTime.now()
            .with(LocalTime.MAX)
            .atZone(ZoneId.systemDefault())
            .toInstant()
    }

    fun getStartOfWeek(): Instant {
        return LocalDateTime.now()
            .minusDays(6)
            .with(LocalTime.MIN)
            .atZone(ZoneId.systemDefault())
            .toInstant()
    }

    fun formatToDate(timestamp: Long): String {
        val formatter = DateTimeFormatter.ofPattern("MMM dd, yyyy")
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault()).format(formatter)
    }
}
