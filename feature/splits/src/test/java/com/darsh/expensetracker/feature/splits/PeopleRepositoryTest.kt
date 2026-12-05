package com.darsh.expensetracker.feature.splits

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.data.PersonForm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Checks from specs/v0.3/3.1-people.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PeopleRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var people: PeopleRepository

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        people = PeopleRepository(db.personDao())
    }

    @After
    fun close() = db.close()

    /** A ledger line straight into the table (the ledger itself is spec 3.2). */
    private fun line(personId: String, paise: Long, transactionId: String? = null, deleted: Boolean = false) {
        db.openHelper.writableDatabase.execSQL(
            "INSERT INTO ledger_entries (id, user_id, created_at, updated_at, is_deleted, sync_status, person_id, amount_paise, kind, date, transaction_id) " +
                "VALUES (?, 'local', 0, 0, ?, 'PENDING', ?, ?, 'LOAN', '2026-12-05', ?)",
            arrayOf<Any?>(java.util.UUID.randomUUID().toString(), if (deleted) 1 else 0, personId, paise, transactionId),
        )
    }

    private suspend fun entry(id: String, deleted: Boolean = false) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 0, updatedAt = 0, isDeleted = deleted, type = "DEBT", amountPaise = 0, mySharePaise = 0,
            date = "2026-12-05", time = null, accountId = null, toAccountId = null, categoryId = null, subcategoryId = null,
            note = null, direction = null, personId = null, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
            subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    @Test
    fun aTenDigitNumberIsStoredWithTheIndianCode() = runTest {
        val id = people.save(PersonForm("Rahul", "98765 43210")).getOrThrow()
        assertEquals("+919876543210", db.personDao().get(id)!!.phone)
    }

    @Test
    fun aBrokenNumberOrEmptyNameIsRefused() = runTest {
        assertEquals("Enter a name.", people.save(PersonForm(" ")).exceptionOrNull()?.message)
        assertTrue(people.save(PersonForm("Rahul", "123")).isFailure)
    }

    @Test
    fun archivedPeopleLeaveThePickersButKeepTheirHistory() = runTest {
        val rahul = people.save(PersonForm("Rahul")).getOrThrow()
        val priya = people.save(PersonForm("Priya")).getOrThrow()
        line(rahul, 500_00)
        line(rahul, -500_00)
        people.archive(rahul).getOrThrow()

        assertEquals(listOf(priya), people.observePickable().first().map { it.id })
        val archived = people.get(rahul)!!
        assertTrue(archived.isArchived)
        assertEquals(2, archived.entryCount)
    }

    @Test
    fun aPersonWithEntriesCanOnlyBeArchived() = runTest {
        val rahul = people.save(PersonForm("Rahul")).getOrThrow()
        val amit = people.save(PersonForm("Amit")).getOrThrow()
        line(rahul, 0)

        assertEquals("Rahul has entries, so they can't be deleted. Archive them instead.", people.delete(rahul).exceptionOrNull()?.message)
        people.delete(amit).getOrThrow()
        assertEquals(listOf("Rahul"), people.observeAll().first().map { it.name })
    }

    @Test
    fun anEntryInTrashStillStopsADelete() = runTest {
        val rahul = people.save(PersonForm("Rahul")).getOrThrow()
        db.openHelper.writableDatabase.execSQL("INSERT INTO transactions (id, user_id, created_at, updated_at, is_deleted, sync_status, type, amount_paise, my_share_paise, date, person_id) VALUES ('t1', 'local', 0, 0, 1, 'PENDING', 'DEBT', 100, 0, '2026-12-05', ?)", arrayOf(rahul))
        assertTrue(people.delete(rahul).isFailure)
    }

    @Test
    fun archivingSomeoneWhoStillOwesIsRefusedWithTheReason() = runTest {
        val rahul = people.save(PersonForm("Rahul")).getOrThrow()
        line(rahul, 400_00)
        assertEquals("Rahul still owes you ₹400. Settle up first.", people.archive(rahul).exceptionOrNull()?.message)
        assertEquals(false, people.get(rahul)!!.isArchived)
    }

    @Test
    fun theBalanceSkipsRemovedLinesAndEntriesInTrash() = runTest {
        val rahul = people.save(PersonForm("Rahul")).getOrThrow()
        entry("live")
        entry("trashed", deleted = true)
        line(rahul, 400_00, "live")
        line(rahul, 250_00, "trashed")
        line(rahul, 999_00, deleted = true)
        line(rahul, -100_00)
        assertEquals(300_00L, people.get(rahul)!!.balancePaise)
    }

    @Test
    fun aSecondRahulGetsAWarningButIsAllowed() = runTest {
        people.save(PersonForm("Rahul")).getOrThrow()
        assertEquals("You already have a Rahul. Add another?", people.sameNameWarning("rahul"))
        people.save(PersonForm("Rahul")).getOrThrow()
        assertEquals(2, people.observeAll().first().size)
        assertNull(people.sameNameWarning("Priya"))
    }
}
