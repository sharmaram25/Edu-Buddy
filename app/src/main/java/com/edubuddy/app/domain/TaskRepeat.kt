package com.edubuddy.app.domain

import com.edubuddy.app.data.db.RepeatRule
import java.time.Instant
import java.time.ZoneId

object TaskRepeat {
    /**
     * Due time of the next occurrence after one due at [dueAt] is completed, or null if the task
     * doesn't repeat. Missed occurrences are skipped, so finishing a late weekly task gives you the
     * next one still ahead rather than another overdue one. Steps in local dates, so "every Friday
     * 17:00" stays at 17:00 across DST changes.
     */
    fun nextDue(dueAt: Long, rule: RepeatRule, now: Long, zone: ZoneId): Long? {
        if (rule.days == 0L) return null
        val due = Instant.ofEpochMilli(dueAt).atZone(zone).toLocalDateTime()
        val nowDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val behind = java.time.temporal.ChronoUnit.DAYS.between(due.toLocalDate(), nowDate)
        // Jump close to now in one step (a task may be years late), then settle on the first future one.
        var steps = (behind / rule.days).coerceAtLeast(1)
        while (true) {
            val next = due.plusDays(steps * rule.days).atZone(zone).toInstant().toEpochMilli()
            if (next > now) return next
            steps++
        }
    }
}
