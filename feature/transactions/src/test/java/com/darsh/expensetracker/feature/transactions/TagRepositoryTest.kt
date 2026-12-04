package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.UUID

/** Checks from specs/v0.2/2.3-tags.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class TagRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TagRepository

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TagRepository(db.tagDao())
    }

    @After
    fun close() = db.close()

    private suspend fun entry(): String {
        val id = UUID.randomUUID().toString()
        db.transactionDao().upsert(
            TransactionEntity(
                id = id, createdAt = 1, updatedAt = 1, type = "EXPENSE", amountPaise = 100_00,
                mySharePaise = 100_00, date = "2026-06-01", time = null, accountId = null, toAccountId = null,
                categoryId = null, subcategoryId = null, note = null, direction = null, personId = null,
                paidByPersonId = null, refundOfId = null, recurringRuleId = null, subscriptionId = null,
                incomeSourceId = null, sipId = null,
            ),
        )
        return id
    }

    @Test fun typingGoaWhenGoaExistsPicksTheExistingTag() = runTest {
        val goa = repo.findOrCreate("Goa")
        assertEquals(goa, repo.findOrCreate("goa"))
        assertEquals(goa, repo.findOrCreate("Goa "))
        assertEquals(1, repo.observe().first().size)
        assertEquals("Goa", repo.observe().first().single().name)
    }

    @Test fun deletingATagLeavesItsEntriesUntouched() = runTest {
        val e = entry()
        val goa = repo.findOrCreate("goa")!!
        repo.tagEntry(e, goa)
        repo.delete(goa)
        val stillThere = db.transactionDao().get(e)
        assertNotNull(stillThere)
        assertFalse(stillThere!!.isDeleted)
        assertEquals(emptyList<String>(), repo.tagIdsOf(e))
        assertTrue(repo.observe().first().isEmpty())
    }

    @Test fun mergingMovesEveryEntryAndLeavesNoDuplicates() = runTest {
        val a = repo.findOrCreate("trip")!!
        val b = repo.findOrCreate("goa")!!
        val onlyA = entry()
        val both = entry()
        repo.tagEntry(onlyA, a)
        repo.tagEntry(both, a)
        repo.tagEntry(both, b)
        repo.merge(a, b)
        assertEquals(listOf(b), repo.tagIdsOf(onlyA))
        assertEquals(listOf(b), repo.tagIdsOf(both))
        val tags = repo.observe().first()
        assertEquals(listOf("goa"), tags.map { it.name })
        assertEquals(2, tags.single().entryCount)
    }

    @Test fun renamingToAnExistingNameIsRefusedAndMarking80CSticks() = runTest {
        val a = repo.findOrCreate("ppf")!!
        repo.findOrCreate("elss")
        assertNotNull(repo.update(a, "ELSS", null, false))
        assertEquals(null, repo.update(a, "PPF", "#1565C0", true))
        val saved = repo.observe().first().single { it.id == a }
        assertEquals("PPF", saved.name)
        assertTrue(saved.is80C)
    }

    @Test fun taggingTheSameEntryTwiceAddsItOnce() = runTest {
        val e = entry()
        val t = repo.findOrCreate("office")!!
        repo.tagEntry(e, t)
        repo.tagEntry(e, t)
        assertEquals(listOf(t), repo.tagIdsOf(e))
    }

    // Issue #17: transaction_tags allows one row per entry and tag, so re-adding or merging must reuse removed rows.

    @Test fun takingATagOffAndPuttingItBackWorks() = runTest {
        val e = entry()
        val goa = repo.findOrCreate("goa")!!
        repo.tagEntry(e, goa)
        repo.untagEntry(e, goa)
        assertEquals(emptyList<String>(), repo.tagIdsOf(e))
        repo.tagEntry(e, goa)
        assertEquals(listOf(goa), repo.tagIdsOf(e))
    }

    @Test fun mergingIntoATagThatWasTakenOffTheSameEntryWorks() = runTest {
        val e = entry()
        val a = repo.findOrCreate("a")!!
        val b = repo.findOrCreate("b")!!
        repo.tagEntry(e, b)
        repo.untagEntry(e, b)
        repo.tagEntry(e, a)
        repo.merge(a, b)
        assertEquals(listOf(b), repo.tagIdsOf(e))
        assertEquals(listOf("b"), repo.observe().first().map { it.name })
    }
}
