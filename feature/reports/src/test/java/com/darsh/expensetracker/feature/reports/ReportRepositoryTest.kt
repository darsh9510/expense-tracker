package com.darsh.expensetracker.feature.reports

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.reports.data.ReportRepository
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Spec 5.1 checks with a real database: which entries a period reads, and on which day they count. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ReportRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ReportRepository
    private val dec = Period.of(PeriodKind.MONTH, LocalDate.of(2026, 12, 5))

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = ReportRepository(db.reportDao())
    }

    @After fun close() = db.close()

    private suspend fun add(
        id: String, type: String, paise: Long, date: String, category: String? = "cat_food",
        refundOf: String? = null, share: Long = paise, deleted: Boolean = false, paidBy: String? = null,
    ) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 1, updatedAt = 1, type = type, amountPaise = paise, mySharePaise = share,
            date = date, time = null, accountId = "hdfc", toAccountId = null, categoryId = category,
            subcategoryId = null, note = null, direction = null, personId = null, paidByPersonId = paidBy, refundOfId = refundOf,
            recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null, isDeleted = deleted,
        ),
    )

    @Test fun refundCountsOnItsExpensesDayAndCategory() = runTest {
        add("e1", "EXPENSE", 1_000_00, "2026-11-20", category = "cat_shopping")
        add("r1", "REFUND", 200_00, "2026-12-02", category = null, refundOf = "e1")
        add("e2", "EXPENSE", 500_00, "2026-12-03")
        val rows = repo.observeWithPrevious(dec).first()
        val refund = rows.single { it.id == "r1" }
        assertEquals("2026-11-20", refund.reportDate)
        assertEquals("cat_shopping", refund.categoryId)
        assertEquals(500_00L, ReportMath.totals(rows, dec).spentPaise)
        assertEquals(800_00L, ReportMath.totals(rows, dec.previous()).spentPaise)
    }

    @Test fun trashIsLeftOut() = runTest {
        add("e1", "EXPENSE", 500_00, "2026-12-03")
        add("e2", "EXPENSE", 300_00, "2026-12-04", deleted = true)
        assertEquals(500_00L, ReportMath.totals(repo.observe(dec.start, dec.end).first(), dec).spentPaise)
    }

    @Test fun readsOnlyThePeriodAndTheOneBefore() = runTest {
        add("old", "EXPENSE", 100_00, "2026-10-31")
        add("nov", "EXPENSE", 200_00, "2026-11-01")
        add("dec", "EXPENSE", 300_00, "2026-12-31")
        add("jan", "EXPENSE", 400_00, "2027-01-01")
        assertEquals(setOf("nov", "dec"), repo.observeWithPrevious(dec).first().map { it.id }.toSet())
    }

    @Test fun aRefundCarriesItsExpensesPeople() = runTest {
        add("e1", "EXPENSE", 900_00, "2026-12-01", paidBy = "rahul", share = 300_00)
        add("r1", "REFUND", 90_00, "2026-12-09", refundOf = "e1", share = 30_00)
        val rows = repo.observe(dec.start, dec.end).first()
        assertEquals(setOf("rahul"), rows.single { it.id == "e1" }.personIds)
        assertEquals(setOf("rahul"), rows.single { it.id == "r1" }.personIds)
        val f = com.darsh.expensetracker.feature.reports.domain.ReportFilter(people = setOf("rahul"))
        assertEquals(270_00L, ReportMath.spent(f.apply(rows)))
    }
}
