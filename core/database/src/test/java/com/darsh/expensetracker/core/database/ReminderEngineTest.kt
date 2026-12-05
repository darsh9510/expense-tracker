package com.darsh.expensetracker.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.common.PlannedReminder
import com.darsh.expensetracker.core.common.ReminderChannel
import com.darsh.expensetracker.core.common.ReminderSource
import com.darsh.expensetracker.core.common.Reminders
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/** Spec 4.1: reminders saved in the database fire once and survive the job running again. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ReminderEngineTest {
    private lateinit var db: AppDatabase
    private val zone = ZoneId.of("Asia/Kolkata")
    private val nine = Reminders.fireAt(LocalDate.of(2026, 12, 15), zone)
    private val notice = Notice(ReminderChannel.CARD_PAYMENTS, "HDFC card", "₹12,400 due on 18 Dec", "account:card1")
    private var wanted = listOf(PlannedReminder("CARD_DUE", "card1:before", nine, notice))
    private val source = object : ReminderSource {
        override suspend fun planned(now: Long, zone: ZoneId) = wanted
    }

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    @Test fun firesOnceAndSavesWhenItFired() = runTest {
        val engine = ReminderEngine(db, setOf(source))
        assertEquals(listOf(notice), engine.runDue(nine + 5 * 60_000, zone))
        val row = db.reminderDao().all().single()
        assertEquals("CARD_DUE", row.kind)
        assertEquals("card1:before", row.refId)
        assertEquals(nine + 5 * 60_000, row.lastFiredAt)
        assertTrue(engine.runDue(nine + 3 * 3_600_000, zone).isEmpty())
    }

    @Test fun nothingFiresBeforeNine() = runTest {
        assertTrue(ReminderEngine(db, setOf(source)).runDue(nine - 60_000, zone).isEmpty())
        assertEquals(null, db.reminderDao().all().single().lastFiredAt)
    }

    @Test fun aReminderNoLongerWantedIsTurnedOff() = runTest {
        val engine = ReminderEngine(db, setOf(source))
        engine.runDue(nine - 60_000, zone)
        wanted = emptyList()
        engine.runDue(nine + 60_000, zone)
        assertFalse(db.reminderDao().all().single().isEnabled)
    }

    @Test fun noSourcesMeansNoReminders() = runTest {
        assertTrue(ReminderEngine(db, emptySet()).runDue(nine, zone).isEmpty())
    }
}
