package com.trackflow.app.core

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TimeFormatTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `relative time is clamped for future timestamps`() {
        assertThat(TimeFormat.relative(now + 60_000L, now)).isEqualTo("Just now")
    }

    @Test
    fun `relative time uses just now under 45 seconds`() {
        assertThat(TimeFormat.relative(now, now)).isEqualTo("Just now")
        assertThat(TimeFormat.relative(now - 44_000L, now)).isEqualTo("Just now")
    }

    @Test
    fun `relative time switches to minutes and hours`() {
        assertThat(TimeFormat.relative(now - 60_000L, now)).isEqualTo("1 min ago")
        assertThat(TimeFormat.relative(now - 59 * 60_000L, now)).isEqualTo("59 min ago")
        assertThat(TimeFormat.relative(now - 3_600_000L, now)).isEqualTo("1 h ago")
        assertThat(TimeFormat.relative(now - 23 * 3_600_000L, now)).isEqualTo("23 h ago")
    }

    @Test
    fun `relative time labels yesterday`() {
        assertThat(TimeFormat.relative(now - 86_400_000L, now)).startsWith("Yesterday, ")
    }

    @Test
    fun `next scheduled handles missing due and near times`() {
        assertThat(TimeFormat.nextScheduled(null, now)).isEqualTo("Not scheduled")
        assertThat(TimeFormat.nextScheduled(now - 1_000L, now)).isEqualTo("Due now")
        assertThat(TimeFormat.nextScheduled(now + 30_000L, now)).isEqualTo("In under a minute")
        assertThat(TimeFormat.nextScheduled(now + 5 * 60_000L, now)).isEqualTo("In 5 min")
        assertThat(TimeFormat.nextScheduled(now + 90 * 60_000L, now)).isEqualTo("In 1 h 30 min")
    }

    @Test
    fun `duration formats minutes and seconds and rejects invalid values`() {
        assertThat(TimeFormat.duration(null)).isNull()
        assertThat(TimeFormat.duration(0L)).isNull()
        assertThat(TimeFormat.duration(-5_000L)).isNull()
        assertThat(TimeFormat.duration(44_000L)).isEqualTo("0:44")
        assertThat(TimeFormat.duration(65_000L)).isEqualTo("1:05")
        assertThat(TimeFormat.duration(3_600_000L)).isEqualTo("60:00")
    }

    @Test
    fun `iso utc always has millisecond precision`() {
        assertThat(TimeFormat.isoUtc(0L)).isEqualTo("1970-01-01T00:00:00.000Z")
        assertThat(TimeFormat.isoUtc(1_700_000_000_007L)).isEqualTo("2023-11-14T22:13:20.007Z")
    }

    @Test
    fun `day labels mark today and yesterday`() {
        assertThat(TimeFormat.dayLabel(now, now)).isEqualTo("Today")
        assertThat(TimeFormat.dayLabel(now - 86_400_000L, now)).isEqualTo("Yesterday")
    }

    @Test
    fun `older days are formatted as a weekday and date`() {
        val label = TimeFormat.dayLabel(now - 3 * 86_400_000L, now)
        assertThat(label).isNotEqualTo("Today")
        assertThat(label).isNotEqualTo("Yesterday")
        assertThat(label).isNotEmpty()
    }
}
