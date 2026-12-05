package com.darsh.expensetracker.feature.reports

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.reports.data.NetWorthRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Spec 5.7 checks with a real database: month-end snapshots fill in and follow edits. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class NetWorthRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: NetWorthRepository
    private val today = LocalDate.of(2026, 12, 5)

    @Before fun open() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = NetWorthRepository(db.reportDao())
        db.accountDao().upsert(
            AccountEntity(
                id = "bank", createdAt = 1, updatedAt = 1, name = "HDFC", type = "BANK", icon = "Bank", color = "#2E7D32",
                openingBalancePaise = 10_000_00, openingDate = "2026-10-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
    }

    @After fun close() = db.close()

    private suspend fun spend(id: String, paise: Long, date: String) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 1, updatedAt = 1, type = "EXPENSE", amountPaise = paise, mySharePaise = paise,
            date = date, time = null, accountId = "bank", toAccountId = null, categoryId = "cat_food",
            subcategoryId = null, note = null, direction = null, personId = null, paidByPersonId = null, refundOfId = null,
            recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    private suspend fun saved() = db.reportDao().snapshots().associate { it.month to it.netWorthPaise }

    @Test fun pastMonthsAreSavedOnceAndFollowEdits() = runTest {
        spend("a", 1_000_00, "2026-10-15")
        repo.refreshSnapshots(today)
        val first = saved()
        assertEquals(9_000_00L, first["2026-10"])
        assertEquals(9_000_00L, first["2026-11"])
        assertEquals(null, first["2026-12"]) // the current month isn't finished
        assertEquals(11, first.size)
        repo.refreshSnapshots(today)
        assertEquals(11, db.reportDao().snapshots().size)

        spend("a", 3_000_00, "2026-10-15") // edited
        repo.refreshSnapshots(today)
        assertEquals(7_000_00L, saved()["2026-10"])
        assertEquals(7_000_00L, saved()["2026-11"])
        assertEquals(7_000_00L, repo.observeHistory(today).first().last().second.totalPaise)
    }
}
