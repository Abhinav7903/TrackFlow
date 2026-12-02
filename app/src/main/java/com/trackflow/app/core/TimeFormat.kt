package com.trackflow.app.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoUnit

object TimeFormat {
    private val shortFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
    private val dayFormatter = DateTimeFormatter.ofPattern("EEE, d MMM").withZone(ZoneId.systemDefault())
    private val dayLabelFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM")
    private val fullFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm").withZone(ZoneId.systemDefault())
    private val utcMillisFormatter = DateTimeFormatterBuilder()
        .appendInstant(3)
        .toFormatter()

    /** ISO 8601 UTC with a fixed millisecond precision so lexical ordering is safe. */
    fun isoUtc(epochMillis: Long): String =
        utcMillisFormatter.format(Instant.ofEpochMilli(epochMillis))

    fun relative(epochMillis: Long, now: Long = System.currentTimeMillis()): String {
        val seconds = ((now - epochMillis) / 1000).coerceAtLeast(0)
        return when {
            seconds < 45 -> "Just now"
            seconds < 3_600 -> "${seconds / 60} min ago"
            seconds < 86_400 -> "${seconds / 3_600} h ago"
            seconds < 172_800 -> "Yesterday, ${shortFormatter.format(Instant.ofEpochMilli(epochMillis))}"
            seconds < 604_800 -> dayFormatter.format(Instant.ofEpochMilli(epochMillis))
            else -> fullFormatter.format(Instant.ofEpochMilli(epochMillis))
        }
    }

    fun absolute(epochMillis: Long): String =
        fullFormatter.format(Instant.ofEpochMilli(epochMillis))

    /** Reader-friendly day label used to group the listening history. */
    fun dayLabel(epochMillis: Long, now: Long = System.currentTimeMillis()): String {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when (date) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> dayLabelFormatter.format(date)
        }
    }

    fun nextScheduled(epochMillis: Long?, now: Long = System.currentTimeMillis()): String {
        if (epochMillis == null) return "Not scheduled"
        if (epochMillis <= now) return "Due now"
        val minutes = ChronoUnit.MINUTES.between(
            Instant.ofEpochMilli(now),
            Instant.ofEpochMilli(epochMillis),
        )
        return when {
            minutes < 1 -> "In under a minute"
            minutes < 60 -> "In $minutes min"
            minutes < 1_440 -> "In ${minutes / 60} h ${minutes % 60} min"
            else -> absolute(epochMillis)
        }
    }

    fun duration(millis: Long?): String? {
        if (millis == null || millis <= 0) return null
        val totalSeconds = millis / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%d:%02d".format(minutes, seconds)
    }
}
