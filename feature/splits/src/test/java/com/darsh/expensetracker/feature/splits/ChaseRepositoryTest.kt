package com.darsh.expensetracker.feature.splits

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.Reminders
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.ReminderEngine
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.feature.splits.data.ChaseRepository
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.data.PersonForm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/** Spec 14.4 with a real database: the reminder shows once on its day, and settling up drops it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ChaseRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var people: PeopleRepository
    private lateinit var chase: ChaseRepository
    private lateinit var engine: ReminderEngine
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 12)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build()
        people = PeopleRepository(db.personDao())
        chase = ChaseRepository(SettingsStore(db.settingsDao()), people)
        engine = ReminderEngine(db, setOf(chase))
    }

    @After fun close() = db.close()

    private fun line(personId: String, paise: Long) {
        db.openHelper.writableDatabase.execSQL(
            "INSERT INTO ledger_entries (id, user_id, created_at, updated_at, is_deleted, sync_status, person_id, amount_paise, kind, date, transaction_id) " +
                "VALUES (?, 'local', 0, 0, 0, 'PENDING', ?, ?, 'LOAN', '2026-12-05', NULL)",
            arrayOf<Any?>(java.util.UUID.randomUUID().toString(), personId, paise),
        )
    }

    private fun at(day: LocalDate, hour: Int = 9) = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun showsOnceOnItsDay() = runTest {
        val id = people.save(PersonForm("Rahul")).getOrThrow()
        line(id, 1_500_00)
        chase.set(id, today.plusDays(7))
        assertTrue(engine.runDue(at(today.plusDays(6)), zone).isEmpty())
        val shown = engine.runDue(at(today.plusDays(7)), zone)
        assertEquals(listOf("Chase Rahul"), shown.map { it.title })
        assertEquals("Owes you ₹1,500", shown.single().text)
        assertTrue(engine.runDue(at(today.plusDays(7), 18), zone).isEmpty())
    }

    @Test fun settlingUpDropsIt() = runTest {
        val id = people.save(PersonForm("Rahul")).getOrThrow()
        line(id, 1_500_00)
        chase.set(id, today.plusDays(7))
        line(id, -1_500_00) // paid back in full
        assertTrue(engine.runDue(at(today.plusDays(7)), zone).isEmpty())
        assertTrue(chase.observe().first().isEmpty())
    }

    @Test fun laterAndReplace() = runTest {
        val id = people.save(PersonForm("Rahul")).getOrThrow()
        line(id, 1_500_00)
        chase.set(id, today.plusDays(3))
        chase.set(id, today.plusDays(14))
        assertEquals(mapOf(id to LocalDate.of(2026, 12, 26)), chase.observe().first())
        chase.later(id, today = LocalDate.of(2026, 12, 26))
        assertEquals(mapOf(id to LocalDate.of(2026, 12, 29)), chase.observe().first())
        chase.remove(id)
        assertTrue(chase.observe().first().isEmpty())
        assertEquals(Reminders.fireAt(today, zone), at(today))
    }
}
