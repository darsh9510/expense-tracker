package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.SendBack
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.AddAgain
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntrySummaries
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Templates
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** Checks from specs/v1.11/21.2-transfers-to-send-back.md. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SendBackTransfersTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private val today = LocalDate.of(2027, 1, 20)
    private val names = mapOf("sav" to "Savings", "sbi" to "SBI")

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        names.forEach { (id, name) ->
            db.accountDao().upsert(
                AccountEntity(
                    id = id, createdAt = 1, updatedAt = 1, name = name, type = "BANK", icon = "Bank", color = "#1565C0",
                    openingBalancePaise = 50_000_00, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
                ),
            )
        }
    }

    @After
    fun close() = db.close()

    private fun transfer(amount: String, date: String, marked: Boolean = true) =
        EntryForm(type = EntryType.TRANSFER, amountText = amount, accountId = "sav", toAccountId = "sbi", date = date).withSendBack(marked)

    private suspend fun save(form: EntryForm, id: String? = null) = repo.save(id, form).getOrThrow().id
    private suspend fun sendBack(id: String, amount: String, date: String = "2027-01-15") =
        save(EntryForm(type = EntryType.TRANSFER, amountText = amount, accountId = "sbi", toAccountId = "sav", date = date, refundOfId = id))
    private suspend fun list() = repo.observeToSendBack { today }.first()
    private suspend fun left() = list().map { it.leftPaise }
    /** At the end of 2027, so every transfer here has happened (spec 21.1). */
    private suspend fun balances() = db.accountDao().observeWithBalancesOn("2027-12-31").first().associate { it.id to it.balancePaise }

    @Test fun marksFromEveryMonthAreInOneListOldestFirst() = runTest {
        val january = save(transfer("2500", "2027-01-05"))
        val november = save(transfer("10000", "2026-11-20"))
        save(transfer("700", "2026-12-01", marked = false))
        assertEquals(listOf(november, january), list().map { it.id })
        assertEquals(12_500_00L, left().sum())
        assertEquals("Savings" to "SBI", list().first().let { it.fromName to it.toName })
    }

    @Test fun aSavedTransferCanBeMarkedAndUnmarkedWithoutANewEntry() = runTest {
        val id = save(transfer("10000", "2026-11-20", marked = false))
        assertTrue(list().isEmpty())
        save(repo.load(id)!!.withSendBack(true), id)
        assertTrue(repo.load(id)!!.sendBackLater)
        assertEquals(listOf(id), list().map { it.id })
        save(repo.load(id)!!.withSendBack(false), id)
        assertTrue(list().isEmpty())
        assertEquals(1, repo.observeMonth(YearMonth.of(2026, 11)).first().size)
    }

    /** Darsh, 1 January 2027: entries made before this feature have to be easy to find and mark. */
    @Test fun earlierTransfersAreListedAndMarkedInOneTap() = runTest {
        val september = save(transfer("10000", "2026-09-03", marked = false))
        val january = save(transfer("2500", "2027-01-05", marked = false))
        suspend fun toMark() = repo.observeTransfersToMark { today }.first()
        assertEquals(listOf(january to false, september to false), toMark().map { it.id to it.marked })

        repo.markToSendBack(september, true)
        repo.markToSendBack(september, true)
        assertEquals(listOf(september), list().map { it.id })
        assertTrue(repo.load(september)!!.sendBackLater)
        // A return isn't a transfer to mark, and lowers what its own transfer has left.
        sendBack(september, "4000")
        assertEquals(listOf(january to null, september to 6_000_00L), toMark().map { it.id to it.leftPaise })

        repo.markToSendBack(september, false)
        assertTrue(list().isEmpty())
        repo.markToSendBack(september, true)
        assertEquals(listOf(6_000_00L), left())
        repo.moveToTrash(september)
        assertEquals(listOf(january), toMark().map { it.id })
    }

    /** Darsh's own case: a transfer dated a month ahead has to be reachable and markable now. */
    @Test fun aTransferDatedAheadIsListedAsPlannedUntilItsDate() = runTest {
        val ahead = save(transfer("10000", "2027-02-01", marked = false))
        val now = save(transfer("2500", "2027-01-05"))
        assertEquals(listOf(ahead to true, now to false), repo.observeTransfersToMark { today }.first().map { it.id to it.planned })
        repo.markToSendBack(ahead, true)
        assertEquals(listOf(now to false, ahead to true), list().map { it.id to it.planned })
        val onItsDate = repo.observeToSendBack { LocalDate.of(2027, 2, 1) }.first()
        assertTrue(onItsDate.none { it.planned })
        assertEquals(12_500_00L, onItsDate.sumOf { it.leftPaise })
    }

    @Test fun partLeavesTheRestAndTheRestEndsIt() = runTest {
        val id = save(transfer("10000", "2026-11-20"))
        sendBack(id, "4000")
        assertEquals(listOf(6_000_00L), left())
        assertEquals(6_000_00L, repo.leftToSendBack(id, today = today))
        val last = sendBack(id, "6000")
        assertTrue(list().isEmpty())
        // While the last return is being edited, its own amount isn't counted.
        assertEquals(6_000_00L, repo.leftToSendBack(id, exceptReturnId = last, today = today))
        assertEquals(mapOf("sav" to 50_000_00L, "sbi" to 50_000_00L), balances())
    }

    @Test fun sendingMoreThanIsLeftCountsAsAllSentBack() = runTest {
        val id = save(transfer("10000", "2026-11-20"))
        sendBack(id, "12000")
        assertTrue(list().isEmpty())
        assertEquals(0L, repo.leftToSendBack(id, today = today))
    }

    @Test fun trashingAReturnBringsTheAmountBackAndUndoTakesItAway() = runTest {
        val id = save(transfer("10000", "2026-11-20"))
        val back = sendBack(id, "10000")
        val undo = repo.moveToTrash(back)!!
        assertEquals(listOf(10_000_00L), left())
        repo.undo(undo)
        assertTrue(list().isEmpty())
    }

    @Test fun trashingTheTransferKeepsItsReturnsAndRestoringPicksUpWhereItWas() = runTest {
        val id = save(transfer("10000", "2026-11-20"))
        val back = sendBack(id, "4000")
        repo.moveToTrash(id)
        assertTrue(list().isEmpty())
        assertFalse(repo.get(back)!!.isDeleted)
        repo.restore(id)
        assertEquals(listOf(6_000_00L), left())
        // A return restored on its own doesn't bring the transfer with it.
        repo.moveToTrash(id)
        repo.moveToTrash(back)
        repo.restore(back)
        assertTrue(repo.get(id)!!.isDeleted)
        // Deleted for good: the return stays, linked to nothing.
        repo.deleteForever(id)
        assertNull(repo.get(back)!!.refundOfId)
        assertFalse(repo.get(back)!!.isDeleted)
    }

    @Test fun whatsLeftFollowsTheAmountAndAReturnCountsOnItsDate() = runTest {
        val id = save(transfer("10000", "2026-11-20"))
        sendBack(id, "4000", date = "2027-02-10")
        assertEquals(listOf(10_000_00L), left())
        assertEquals(listOf(6_000_00L), repo.observeToSendBack { LocalDate.of(2027, 2, 10) }.first().map { it.leftPaise })
        save(repo.load(id)!!.copy(amountText = "9000"), id)
        assertEquals(listOf(9_000_00L), left())
    }

    @Test fun anotherTypeAddAgainAndTemplatesDropTheMark() = runTest {
        val form = transfer("10000", "2026-11-20")
        assertTrue(form.withType(EntryType.EXPENSE).tags.isEmpty())
        assertFalse(AddAgain.form(form, "2027-01-20", null, names.keys, emptySet(), emptySet()).sendBackLater)
        assertTrue(Templates.draftOf(form).tags.isEmpty())
        // A return that becomes another type no longer counts.
        val id = save(form)
        val back = sendBack(id, "10000")
        save(repo.load(back)!!.withType(EntryType.EXPENSE).copy(categoryId = "cat_food"), back)
        assertEquals(listOf(10_000_00L), left())
    }

    @Test fun returnsNeverCountAsSpendingOrRefunds() = runTest {
        val id = save(transfer("10000", "2027-01-05"))
        sendBack(id, "4000")
        val month = YearMonth.of(2027, 1)
        val refunds = repo.observeRefundsOfMonth(month).first()
        assertTrue(refunds.isEmpty())
        val s = EntryList.summary(repo.observeMonth(month).first(), refunds)
        assertEquals(0L to 0L, s.spentPaise to s.incomePaise)
        assertEquals(mapOf("sav" to 44_000_00L, "sbi" to 56_000_00L), balances())
    }

    @Test fun thePagesOfBothLinkToEachOther() = runTest {
        // Dated in the past whatever day the tests run, because the page counts returns up to the phone's date.
        val id = save(transfer("10000", "2026-11-20"))
        val back = sendBack(id, "4000", date = "2026-11-25")
        val page = EntrySummaries.build(repo.summaryRows(id)!!, emptyList(), names, emptyMap())
        assertEquals(6_000_00L, page.sendBackLeftPaise)
        assertEquals(listOf(back), page.refunds.map { it.id })
        assertFalse("the mark has its own line", page.tags.any(SendBack::isTag))
        val other = EntrySummaries.build(repo.summaryRows(back)!!, emptyList(), names, emptyMap())
        assertEquals(id, other.refundOf?.id)
        assertNull(other.sendBackLeftPaise)
    }
}
