package com.dayblock.app.data

import com.dayblock.app.model.ReminderItem
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

object DateUtils {
    private val isoDateFmt = DateTimeFormatter.ISO_LOCAL_DATE
    private val shortFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val humanFmt = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.getDefault())
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    fun uid(prefix: String): String =
        "${prefix}_${System.currentTimeMillis().toString(36)}_${UUID.randomUUID().toString().take(5)}"

    fun todayStr(): String = LocalDate.now().format(isoDateFmt)

    fun nowHHMM(): String = LocalTime.now().format(timeFmt)

    fun nowIso(): String = Instant.now().toString()

    fun parseDate(dateStr: String): LocalDate =
        runCatching { LocalDate.parse(dateStr, isoDateFmt) }.getOrElse { LocalDate.now() }

    fun addDays(dateStr: String, delta: Long): String =
        parseDate(dateStr).plusDays(delta).format(isoDateFmt)

    fun formatShort(dateStr: String): String = parseDate(dateStr).format(shortFmt)

    fun formatHuman(dateStr: String): String = parseDate(dateStr).format(humanFmt)

    fun getGreeting(): String {
        val hr = LocalTime.now().hour
        return when {
            hr < 12 -> "Good morning"
            hr < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    fun formatDurationMin(mins: Int): String {
        if (mins < 60) return "${mins}m"
        val h = mins / 60
        val rem = mins % 60
        return if (rem > 0) "${h}h ${rem}m" else "${h}h"
    }

    fun categoryColor(cat: String): String = when (cat) {
        "Work" -> "lavender"
        "Health" -> "mint"
        "Personal" -> "yellow"
        "Study" -> "blue"
        "Errands" -> "peach"
        "Habit" -> "green"
        else -> "cream"
    }

    /** Day index matching JS Date.getDay(): 0 = Sun, 1 = Mon .. 6 = Sat */
    fun jsDayOfWeek(date: LocalDate): Int = when (date.dayOfWeek) {
        DayOfWeek.SUNDAY -> 0
        DayOfWeek.MONDAY -> 1
        DayOfWeek.TUESDAY -> 2
        DayOfWeek.WEDNESDAY -> 3
        DayOfWeek.THURSDAY -> 4
        DayOfWeek.FRIDAY -> 5
        DayOfWeek.SATURDAY -> 6
    }

    fun isReminderDueOnDate(rem: ReminderItem, dateStr: String): Boolean {
        if (!rem.active) return false
        val startDate = rem.createdAt.take(10).ifBlank { dateStr }
        if (dateStr < startDate) return false
        val date = parseDate(dateStr)
        val dow = jsDayOfWeek(date)

        return when (rem.frequency) {
            "daily" -> true
            "weekdays" -> dow in 1..5
            "weekends" -> dow == 0 || dow == 6
            "custom" -> rem.daysOfWeek.contains(dow)
            "interval" -> {
                val n = rem.intervalDays.coerceAtLeast(1)
                val diff = ChronoUnit.DAYS.between(parseDate(startDate), date)
                diff >= 0 && diff % n == 0L
            }
            else -> true
        }
    }

    fun computeStreak(rem: ReminderItem, logs: Map<String, Map<String, Boolean>>): Pair<Int, Int> {
        val today = todayStr()
        var best = 0
        var running = 0
        for (i in 89 downTo 0) {
            val d = addDays(today, -i.toLong())
            if (!isReminderDueOnDate(rem, d)) continue
            val done = logs[d]?.get(rem.id) == true
            if (done) {
                running++
                if (running > best) best = running
            } else if (d != today) {
                running = 0
            }
        }

        var current = 0
        var checkDate = if (logs[today]?.get(rem.id) == true) today else addDays(today, -1)
        for (i in 0 until 90) {
            val d = addDays(checkDate, -i.toLong())
            if (!isReminderDueOnDate(rem, d)) continue
            if (logs[d]?.get(rem.id) == true) current++ else break
        }
        return current to maxOf(best, current)
    }
}
