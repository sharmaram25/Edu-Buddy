package com.edubuddy.app

import android.app.AlarmManager
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.edubuddy.app.core.Clock
import com.edubuddy.app.data.db.AppDatabase
import com.edubuddy.app.data.db.RepeatRule
import com.edubuddy.app.data.db.SubtaskEntity
import com.edubuddy.app.data.db.TaskEntity
import com.edubuddy.app.data.prefs.SettingsRepository
import com.edubuddy.app.data.repo.TaskRepository
import com.edubuddy.app.reminders.ReminderReceiver
import com.edubuddy.app.reminders.ReminderScheduler
import com.edubuddy.app.reminders.ReminderType
import com.edubuddy.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Database migrations, repeating tasks and reminders against real SQLite and AlarmManager shadows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DataLayerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("Asia/Kolkata")
    private var now = ms("2026-12-02T10:00")
    private val clock = object : Clock {
        override fun now(): Instant = Instant.ofEpochMilli(this@DataLayerTest.now)
        override fun zone(): ZoneId = zone
    }
    private lateinit var db: AppDatabase
    private lateinit var reminders: ReminderScheduler
    private lateinit var tasks: TaskRepository

    private fun ms(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        reminders = ReminderScheduler(context, db, SettingsRepository(context), clock)
        tasks = TaskRepository(db, reminders, WidgetUpdater(context, CoroutineScope(Dispatchers.Default)), clock)
    }

    @After fun tearDown() = db.close()

    // ---- Migrations ----

    /** Builds a database file exactly as the released version [version] created it. */
    private fun createOldDatabase(version: Int, fill: (SQLiteDatabase) -> Unit) {
        val file = context.getDatabasePath(DB_NAME).apply { parentFile!!.mkdirs(); delete() }
        val schema = Json.parseToJsonElement(File("schemas/com.edubuddy.app.data.db.AppDatabase/$version.json").readText()).jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(file, null).use { sql ->
            schema["entities"]!!.jsonArray.map { it.jsonObject }.forEach { e ->
                val table = e["tableName"]!!.jsonPrimitive.content
                fun run(s: String) = sql.execSQL(s.replace("\${TABLE_NAME}", table))
                run(e["createSql"]!!.jsonPrimitive.content)
                e["indices"]?.jsonArray?.forEach { run(it.jsonObject["createSql"]!!.jsonPrimitive.content) }
            }
            schema["setupQueries"]!!.jsonArray.forEach { sql.execSQL(it.jsonPrimitive.content) }
            fill(sql)
            sql.version = version
        }
    }

    private fun checkUpgradeFrom(version: Int) = runBlocking {
        createOldDatabase(version) {
            it.execSQL("INSERT INTO subjects (id,name,code,instructor,colorIndex,archived,createdAt) VALUES (1,'Physics','PH1','Dr. Rao',2,0,5)")
            it.execSQL("INSERT INTO tasks (id,title,subjectId,kind,dueAt,priority,notes,reminderMinutes,createdAt) VALUES (7,'Lab report',1,'ASSIGNMENT',999,'HIGH','n',60,5)")
            it.execSQL("INSERT INTO subtasks (id,taskId,title,done,position) VALUES (1,7,'Graph',1,0)")
            if (version >= 2) it.execSQL("INSERT INTO holidays (id,title,startDay,endDay) VALUES (1,'Diwali',10,12)")
        }
        // Opening validates every table against the current schema, so a wrong migration fails here.
        val upgraded = AppDatabase.build(context)
        try {
            assertEquals(
                TaskEntity(id = 7, title = "Lab report", subjectId = 1, dueAt = 999, priority = com.edubuddy.app.data.db.Priority.HIGH, notes = "n", reminderMinutes = 60, createdAt = 5),
                upgraded.tasks().get(7),
            )
            assertEquals("Physics", upgraded.subjects().get(1)?.name)
            assertEquals("Graph", upgraded.tasks().subtasks(7).single().title)
            assertEquals(if (version >= 2) 1 else 0, upgraded.holidays().all().size)
            assertTrue(upgraded.grades().all().isEmpty())
        } finally { upgraded.close() }
    }

    @Test fun upgradesFrom1_0KeepingData() = checkUpgradeFrom(1)
    @Test fun upgradesFrom1_1KeepingData() = checkUpgradeFrom(2)

    // ---- Repeating tasks ----

    private suspend fun weekly() = tasks.save(
        TaskEntity(title = "Lab record", dueAt = ms("2026-12-04T17:00"), repeat = RepeatRule.WEEKLY, reminderMinutes = 60),
        listOf(SubtaskEntity(taskId = 0, title = "Readings", done = true), SubtaskEntity(taskId = 0, title = "Graph")),
    )

    @Test fun completingCreatesTheNextOneWithAFreshChecklist() = runBlocking {
        val id = weekly()
        tasks.setCompleted(id, true)
        val next = db.tasks().all().single { it.completedAt == null }
        assertEquals(ms("2026-12-11T17:00"), next.dueAt)
        assertEquals(listOf("Readings" to false, "Graph" to false), db.tasks().subtasks(next.id).map { it.title to it.done })
        assertEquals(ms("2026-12-11T16:00"), alarmFor(next.id))
        assertNull("the finished one must stay quiet", alarmFor(id))
    }

    @Test fun completingTwiceAddsOnlyOne() = runBlocking {
        val id = weekly()
        tasks.setCompleted(id, true); tasks.setCompleted(id, true)
        assertEquals(2, db.tasks().all().size)
    }

    @Test fun undoRemovesTheNextOneAndKeepsRepeating() = runBlocking {
        val id = weekly()
        val before = db.tasks().get(id)
        tasks.setCompleted(id, true); tasks.setCompleted(id, false)
        assertEquals(listOf(before), db.tasks().all())
        assertEquals(ms("2026-12-04T16:00"), alarmFor(id))
    }

    @Test fun undoKeepsANextOneThatWasAlreadyEdited() = runBlocking {
        val id = weekly()
        tasks.setCompleted(id, true)
        val next = db.tasks().all().single { it.completedAt == null }
        tasks.save(next.copy(notes = "Bring graph paper"))
        tasks.setCompleted(id, false)
        assertEquals("Bring graph paper", db.tasks().get(next.id)?.notes)
        assertEquals("only one of them may carry on the series", listOf(RepeatRule.NONE, RepeatRule.WEEKLY), listOf(id, next.id).map { db.tasks().get(it)!!.repeat })
    }

    // ---- Snooze ----

    @Test fun snoozeSurvivesARestart() = runBlocking {
        val id = tasks.save(TaskEntity(title = "Essay", dueAt = ms("2026-12-02T10:30"), reminderMinutes = 60))
        tasks.snooze(id, 60)
        assertEquals(ms("2026-12-02T11:00"), alarmFor(id))
        reminders.rescheduleAll() // what every cold start does
        assertEquals("a restart must not drop the snooze", ms("2026-12-02T11:00"), alarmFor(id))

        now = ms("2026-12-02T10:45") // past the deadline, snooze still pending
        reminders.rescheduleAll()
        assertEquals(ms("2026-12-02T11:00"), alarmFor(id))

        tasks.setCompleted(id, true)
        assertNull(alarmFor(id))
        assertNull(db.tasks().get(id)?.snoozedUntil)
        assertNotNull(db.tasks().get(id)?.completedAt)
    }

    private fun alarmFor(taskId: Long): Long? {
        val found = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.filter {
            val i = shadowOf(it.operation).savedIntent
            i.getIntExtra(ReminderReceiver.EXTRA_TYPE, 0) == ReminderType.TASK.code && i.getLongExtra(ReminderReceiver.EXTRA_ID, 0) == taskId
        }
        assertTrue("duplicate alarms", found.size <= 1)
        return found.firstOrNull()?.triggerAtMs
    }

    private companion object { const val DB_NAME = "edubuddy.db" }
}
