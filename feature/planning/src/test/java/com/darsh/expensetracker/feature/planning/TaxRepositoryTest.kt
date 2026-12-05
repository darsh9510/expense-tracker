package com.darsh.expensetracker.feature.planning

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.FundEntity
import com.darsh.expensetracker.core.database.entity.FundTransactionEntity
import com.darsh.expensetracker.core.database.entity.TagEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.core.database.entity.TransactionTagEntity
import com.darsh.expensetracker.feature.planning.data.TaxRepository
import com.darsh.expensetracker.feature.planning.domain.Tax80C
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Spec 6.8 checks with a real database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class TaxRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TaxRepository

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = TaxRepository(db)
    }

    @After fun close() = db.close()

    private suspend fun entry(id: String, type: String, paise: Long, date: String, refundOf: String? = null, share: Long = paise) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 1, updatedAt = 1, type = type, amountPaise = paise, mySharePaise = share,
            date = date, time = null, accountId = "hdfc", toAccountId = if (type == "TRANSFER") "ppf" else null, categoryId = null,
            subcategoryId = null, note = id, direction = null, personId = null, paidByPersonId = null, refundOfId = refundOf,
            recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    private suspend fun tag(id: String, is80C: Boolean) = db.tagDao().upsert(TagEntity(id, createdAt = 1, updatedAt = 1, name = id, color = null, taxSection = if (is80C) "80C" else null))
    private suspend fun link(tx: String, tag: String) = db.tagDao().upsertLink(TransactionTagEntity("$tx-$tag", createdAt = 1, updatedAt = 1, transactionId = tx, tagId = tag))

    @Test fun taggedEntriesAndElssCountOnceInTheYear() = runTest {
        tag("ppf", true); tag("insurance", true); tag("food", false)
        entry("ppf-deposit", "TRANSFER", 50_000_00, "2026-06-01"); link("ppf-deposit", "ppf"); link("ppf-deposit", "insurance") // two 80C tags: once
        entry("lunch", "EXPENSE", 500_00, "2026-06-02"); link("lunch", "food")
        entry("old", "TRANSFER", 10_000_00, "2026-03-31"); link("old", "ppf") // last financial year
        entry("premium", "EXPENSE", 6_000_00, "2026-07-01", share = 3_000_00); link("premium", "insurance") // your share only
        entry("premium-refund", "REFUND", 1_000_00, "2026-08-01", refundOf = "premium")
        db.investmentDao().upsertFund(FundEntity("elss", createdAt = 1, updatedAt = 1, amfiCode = "1", name = "Tax Saver", fundHouse = null, isElss = true))
        db.investmentDao().upsertFundTransaction(
            FundTransactionEntity("b1", createdAt = 1, updatedAt = 1, fundId = "elss", transactionId = null, sipId = null, kind = "BUY", date = "2026-09-05", amountPaise = 12_000_00, unitsX10000 = 1, navX10000 = 1),
        )
        val items = repo.observeYear(LocalDate.of(2026, 12, 5)).first()
        assertEquals(50_000_00L + 3_000_00L - 1_000_00L + 12_000_00L, Tax80C.total(items))
        assertEquals(4, items.size)
    }
}
