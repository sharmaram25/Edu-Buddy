package com.edubuddy.app

import com.edubuddy.app.core.GradeMath
import com.edubuddy.app.data.backup.BackupCodec
import com.edubuddy.app.data.backup.BackupException
import com.edubuddy.app.data.backup.BackupFile
import com.edubuddy.app.data.db.AttendanceEntity
import com.edubuddy.app.data.db.AttendanceStatus
import com.edubuddy.app.data.db.ClassSlotEntity
import com.edubuddy.app.data.db.GradeEntity
import com.edubuddy.app.data.db.HolidayEntity
import com.edubuddy.app.data.db.RepeatRule
import com.edubuddy.app.data.db.SubjectEntity
import com.edubuddy.app.data.db.TaskEntity
import com.edubuddy.app.data.prefs.Settings
import com.edubuddy.app.domain.AppLock
import com.edubuddy.app.domain.TaskRepeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class GradeMathTest {
    private fun e(credits: Int, points: Int) = GradeMath.Entry(credits * 10, points)

    @Test fun averageIsWeightedByCredits() {
        // (4×9 + 3×8 + 1×10) / 8 = 8.75
        assertEquals(875, GradeMath.average(listOf(e(4, 900), e(3, 800), e(1, 1000))).points)
    }

    @Test fun roundsHalfUp() {
        // (1×8.00 + 1×8.01) / 2 = 8.005 → 8.01
        assertEquals(801, GradeMath.average(listOf(e(1, 800), e(1, 801))).points)
    }

    @Test fun failedCourseStillCountsItsCredits() {
        assertEquals(400, GradeMath.average(listOf(e(4, 800), e(4, 0))).points)
    }

    @Test fun nothingGradedHasNoAverage() = assertNull(GradeMath.average(emptyList()).points)

    @Test fun aSemesterTotalEqualsItsCourses() {
        val courses = listOf(e(4, 900), e(4, 800))
        val asTotal = GradeMath.Entry(80, GradeMath.average(courses).points!!)
        val next = e(4, 700)
        assertEquals(GradeMath.average(courses + next).points, GradeMath.average(listOf(asTotal, next)).points)
    }

    @Test fun targetNeeds() {
        // 8.00 over 40 credits; 8.50 over 80 needs 9.00 in the other 40.
        assertEquals(GradeMath.Target.Needs(900), GradeMath.toReach(850, GradeMath.average(listOf(e(40, 800))), 400))
    }

    @Test fun targetSecuredOrOutOfReach() {
        val now = GradeMath.average(listOf(e(40, 800)))
        assertEquals(GradeMath.Target.Secured, GradeMath.toReach(400, now, 400))
        assertEquals(GradeMath.Target.OutOfReach(900), GradeMath.toReach(950, now, 400))
    }

    @Test fun promisedAverageAlwaysReachesTheTarget() {
        for (points in 0..1000 step 37) for (left in listOf(5, 15, 200, 1330)) for (target in 500..1000 step 13) {
            val now = GradeMath.Average(730, 730L * points)
            val r = GradeMath.toReach(target, now, left)
            if (r is GradeMath.Target.Needs) {
                assertTrue(now.weighted + left.toLong() * r.points >= target.toLong() * (730 + left))
                assertTrue(now.weighted + left.toLong() * (r.points - 1) < target.toLong() * (730 + left))
            }
        }
    }

    @Test fun parsesAndFormats() {
        assertEquals(15, GradeMath.parseCredits("1.5")); assertEquals(40, GradeMath.parseCredits(" 4 "))
        listOf("", "0", "-4", "1.25", "abc", "501", "1e9").forEach { assertNull(it, GradeMath.parseCredits(it)) }
        assertEquals(835, GradeMath.parsePoints("8.35")); assertEquals(1000, GradeMath.parsePoints("10")); assertEquals(0, GradeMath.parsePoints("0"))
        listOf("", "10.01", "-1", "8.355", "x").forEach { assertNull(it, GradeMath.parsePoints(it)) }
        assertEquals("8.35", GradeMath.formatPoints(835)); assertEquals("4", GradeMath.formatCredits(40)); assertEquals("1.5", GradeMath.formatCredits(15))
    }
}

class TaskRepeatTest {
    private val kolkata = ZoneId.of("Asia/Kolkata")
    private fun ms(s: String, z: ZoneId = kolkata) = LocalDateTime.parse(s).atZone(z).toInstant().toEpochMilli()

    @Test fun oneOffTasksDontRepeat() = assertNull(TaskRepeat.nextDue(0, RepeatRule.NONE, 0, kolkata))

    @Test fun finishingEarlyMovesToTheFollowingWeek() {
        assertEquals(ms("2026-12-11T17:00"), TaskRepeat.nextDue(ms("2026-12-04T17:00"), RepeatRule.WEEKLY, ms("2026-12-02T10:00"), kolkata))
    }

    @Test fun finishingLateSkipsMissedOnes() {
        // Due Fri 4 Dec, finished Wed 23 Dec → Fri 25 Dec, not the missed 11th or 18th.
        assertEquals(ms("2026-12-25T17:00"), TaskRepeat.nextDue(ms("2026-12-04T17:00"), RepeatRule.WEEKLY, ms("2026-12-23T10:00"), kolkata))
        assertEquals(ms("2027-01-01T17:00"), TaskRepeat.nextDue(ms("2026-12-04T17:00"), RepeatRule.FORTNIGHTLY, ms("2026-12-23T10:00"), kolkata))
    }

    @Test fun sameDayBeforeAndAfterTheTime() {
        val due = ms("2026-12-04T17:00")
        assertEquals(ms("2026-12-06T17:00"), TaskRepeat.nextDue(due, RepeatRule.DAILY, ms("2026-12-06T09:00"), kolkata))
        assertEquals(ms("2026-12-07T17:00"), TaskRepeat.nextDue(due, RepeatRule.DAILY, ms("2026-12-06T17:00"), kolkata))
    }

    @Test fun keepsTheClockTimeAcrossDst() {
        val london = ZoneId.of("Europe/London")
        assertEquals(ms("2026-04-03T17:00", london), TaskRepeat.nextDue(ms("2026-03-27T17:00", london), RepeatRule.WEEKLY, ms("2026-03-27T18:00", london), london))
    }
}

class AppLockTest {
    private var time = 1_000_000L
    private val lock = AppLock({ time }, graceMs = 60_000)

    @Test fun aNewProcessStartsLocked() = assertTrue(lock.locked.value)

    @Test fun recreatingTheActivityNeverUnlocks() {
        lock.onBackground(); lock.onForeground()
        assertTrue(lock.locked.value)
    }

    @Test fun shortTripsAwayStayUnlocked() {
        lock.unlock(); lock.onBackground(); time += 60_000; lock.onForeground()
        assertFalse(lock.locked.value)
    }

    @Test fun relocksAfterTheGracePeriod() {
        lock.unlock(); lock.onBackground(); time += 60_001; lock.onForeground()
        assertTrue(lock.locked.value)
    }
}

class BackupValidationTest {
    private val good = BackupFile(
        exportedAt = 0, appVersion = "1.2.0", settings = Settings(),
        subjects = listOf(SubjectEntity(id = 1, name = "Physics", attendanceTarget = 80)),
        classSlots = listOf(ClassSlotEntity(id = 1, subjectId = 1, dayOfWeek = 1, startMinute = 540, endMinute = 600)),
        tasks = listOf(TaskEntity(id = 1, title = "Lab record", dueAt = 5, repeat = RepeatRule.WEEKLY, snoozedUntil = 9, nextTaskId = 2)),
        attendance = listOf(AttendanceEntity(id = 1, subjectId = 1, epochDay = 20_000, status = AttendanceStatus.PRESENT)),
        holidays = listOf(HolidayEntity(id = 1, title = "Break", startDay = 20_000, endDay = 20_003)),
        grades = listOf(GradeEntity(id = 1, semester = 1, title = "Maths", creditTenths = 40, points = 900)),
    )

    private fun rejected(b: BackupFile) { assertThrows(BackupException::class.java) { BackupCodec.decode(BackupCodec.encode(b)) } }

    @Test fun newFieldsRoundTrip() = assertEquals(good, BackupCodec.decode(BackupCodec.encode(good)))

    @Test fun rejectsValuesThatWouldCrashTheApp() {
        val slot = good.classSlots[0]
        rejected(good.copy(classSlots = listOf(slot.copy(startMinute = 2000, endMinute = 2060))))
        rejected(good.copy(classSlots = listOf(slot.copy(endMinute = 1440))))
        rejected(good.copy(classSlots = listOf(slot.copy(dayOfWeek = 0))))
        rejected(good.copy(classSlots = listOf(slot.copy(startMinute = 600, endMinute = 540))))
        rejected(good.copy(subjects = listOf(good.subjects[0].copy(attendanceTarget = 100))))
        rejected(good.copy(attendance = listOf(good.attendance[0].copy(epochDay = Long.MAX_VALUE))))
        rejected(good.copy(holidays = listOf(good.holidays[0].copy(endDay = 19_000))))
        rejected(good.copy(grades = listOf(good.grades[0].copy(points = 1001))))
    }

    @Test fun backupsFromOlderVersionsStillLoad() {
        val v11 = """{"format":"edubuddy-backup","version":1,"exportedAt":0,"appVersion":"1.1.0","settings":{},
            "tasks":[{"id":3,"title":"Essay","dueAt":10,"kind":"ASSIGNMENT","priority":"HIGH","createdAt":1}]}"""
        val b = BackupCodec.decode(v11)
        assertEquals(RepeatRule.NONE, b.tasks.single().repeat)
        assertTrue(b.grades.isEmpty())
    }
}
