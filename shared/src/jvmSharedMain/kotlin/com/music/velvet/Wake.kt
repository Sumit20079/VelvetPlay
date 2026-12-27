package com.music.velvet

import kotlinx.serialization.Serializable
import java.time.ZonedDateTime

/** The alarm, as it was set. */
@Serializable
data class Wake(
    val on: Boolean = false,
    val hour: Int = 6,
    val minute: Int = 30,
    /** The days it rings on, Monday being 1. With none it rings once. */
    val days: Set<Int> = setOf(1, 2, 3, 4, 5),
    val song: Packed? = null,
    /** Another loved song each morning. */
    val fresh: Boolean = false,
    /** Begins quietly, and takes a minute to be as loud as it gets. */
    val quiet: Boolean = true,
    val snooze: Int = 10,
) {
    /** When it next rings, going by [now]. */
    fun next(now: ZonedDateTime): ZonedDateTime {
        val today = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        return (0L..7L).map { today.plusDays(it).withHour(hour).withMinute(minute) }.first { it.isAfter(now) && (days.isEmpty() || it.dayOfWeek.value in days) }
    }

    fun flip(day: Int) = copy(days = if (day in days) days - day else days + day)

    companion object {
        val SNOOZES = listOf(5, 10, 15, 20)
        const val RISE_MS = 60_000L

        /** How loud it is [ms] after it began: an ear hears steps, not amounts, so it grows by the square. */
        fun loud(ms: Long, quiet: Boolean): Float = if (!quiet) 1f else (ms / RISE_MS.toFloat()).coerceIn(0f, 1f).let { .03f + .97f * it * it }

        /** Tomorrow's song: one of [loved], and not one of the last few it was. */
        fun pick(loved: List<Packed>, lately: List<String>): Packed? = loved.filter { it.id !in lately }.ifEmpty { loved }.randomOrNull()
    }
}
