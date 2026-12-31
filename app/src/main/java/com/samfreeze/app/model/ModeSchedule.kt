package com.samfreeze.app.model

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDateTime

/**
 * When a mode freezes and unfreezes its apps by itself. Times are minutes after
 * midnight. Both apply on each of [days], so Monday to Friday with 18:00 and
 * 9:00 leaves the apps frozen from Friday evening until Monday morning.
 */
data class ModeSchedule(val freezeAt: Int, val unfreezeAt: Int, val days: Set<DayOfWeek>) {

    /** One change the schedule makes. */
    data class Event(val time: LocalDateTime, val freeze: Boolean)

    private fun eventsOn(day: LocalDateTime): List<Event> {
        if (day.dayOfWeek !in days) return emptyList()
        val midnight = day.toLocalDate().atStartOfDay()
        return listOf(
            Event(midnight.plusMinutes(freezeAt.toLong()), true),
            Event(midnight.plusMinutes(unfreezeAt.toLong()), false)
        )
    }

    /** The first change later than [time]. */
    fun next(time: LocalDateTime): Event? =
        (0L..7L).flatMap { eventsOn(time.plusDays(it)) }.filter { it.time > time }.minByOrNull { it.time }

    /** The last change later than [since] that is due by [now]. Older ones no longer matter. */
    fun latestDue(since: LocalDateTime, now: LocalDateTime): Event? =
        (0L..7L).flatMap { eventsOn(now.minusDays(it)) }.filter { it.time > since && it.time <= now }.maxByOrNull { it.time }

    fun toJson(): JSONObject = JSONObject()
        .put("freezeAt", freezeAt)
        .put("unfreezeAt", unfreezeAt)
        .put("days", JSONArray(days.map { it.value }.sorted()))

    companion object {
        private val MINUTES = 0 until 24 * 60

        /** Null when there is no usable schedule in [json]. */
        fun fromJson(json: JSONObject?): ModeSchedule? {
            if (json == null) return null
            val freezeAt = json.optInt("freezeAt", -1)
            val unfreezeAt = json.optInt("unfreezeAt", -1)
            val array = json.optJSONArray("days") ?: return null
            val days = (0 until array.length()).map { array.optInt(it) }.filter { it in 1..7 }.map { DayOfWeek.of(it) }.toSet()
            if (freezeAt !in MINUTES || unfreezeAt !in MINUTES || freezeAt == unfreezeAt || days.isEmpty()) return null
            return ModeSchedule(freezeAt, unfreezeAt, days)
        }
    }
}
