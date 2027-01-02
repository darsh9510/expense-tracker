package com.darsh.expensetracker.screens

import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.LedgerEntryEntity
import com.darsh.expensetracker.core.database.entity.PersonEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import java.time.LocalDate

/** A small, believable month of data for the screen pictures: three accounts, two people, a dozen entries. */
object SampleData {
    suspend fun fill(db: AppDatabase, today: LocalDate = LocalDate.now()) {
        val start = today.minusMonths(2).withDayOfMonth(1).toString()
        db.accountDao().upsertAll(
            listOf(
                account("acc_cash", "Cash", "CASH", "Cash", "#2E7D32", 2_000_00, start, 0),
                account("acc_hdfc", "HDFC Savings", "BANK", "Bank", "#1565C0", 85_000_00, start, 1),
                account("acc_gpay", "GPay", "UPI_WALLET", "Wallet", "#00838F", 0, start, 2),
            ),
        )
        db.personDao().upsert(PersonEntity("p_rahul", createdAt = 1, updatedAt = 1, name = "Rahul", phone = null, contactKey = null, note = null, isArchived = false))
        db.personDao().upsert(PersonEntity("p_priya", createdAt = 1, updatedAt = 1, name = "Priya", phone = null, contactKey = null, note = null, isArchived = false))
        db.ledgerDao().upsert(
            listOf(
                LedgerEntryEntity("l_1", createdAt = 1, updatedAt = 1, personId = "p_rahul", amountPaise = 1_500_00, kind = "LOAN",
                    date = today.toString(), transactionId = null, splitId = null, eventId = null, note = null),
            ),
        )
        val day = { n: Long -> today.minusDays(n).toString() }
        listOf(
            entry("t01", "INCOME", 65_000_00, today.withDayOfMonth(1).toString(), "acc_hdfc", "cat_salary", "Salary"),
            entry("t02", "EXPENSE", 18_000_00, today.withDayOfMonth(1).toString(), "acc_hdfc", "cat_bills", "Rent", sub = "cat_bills_rent"),
            entry("t03", "EXPENSE", 250_00, day(0), "acc_gpay", "cat_food", "Lunch", sub = "cat_food_eating_out"),
            entry("t04", "EXPENSE", 1_240_50, day(1), "acc_hdfc", "cat_food", "Groceries", sub = "cat_food_groceries"),
            entry("t05", "EXPENSE", 180_00, day(1), "acc_cash", "cat_transport", "Auto", sub = "cat_transport_cab_and_auto"),
            entry("t06", "EXPENSE", 2_499_00, day(2), "acc_hdfc", "cat_shopping", "Shoes", sub = "cat_shopping_clothes"),
            entry("t07", "EXPENSE", 649_00, day(3), "acc_hdfc", "cat_entertainment", "Netflix", sub = "cat_entertainment_subscriptions"),
            entry("t08", "EXPENSE", 399_00, day(4), "acc_gpay", "cat_bills", "Mobile recharge", sub = "cat_bills_mobile"),
            entry("t09", "EXPENSE", 1_100_00, day(5), "acc_cash", "cat_health", "Medicines", sub = "cat_health_medicines"),
            entry("t10", "EXPENSE", 3_200_00, day(6), "acc_hdfc", "cat_transport", "Fuel", sub = "cat_transport_fuel"),
            entry("t11", "EXPENSE", 540_00, day(7), "acc_gpay", "cat_food", "Dinner with friends", sub = "cat_food_eating_out"),
            entry("t12", "EXPENSE", 15_000_00, today.minusMonths(1).withDayOfMonth(10).toString(), "acc_hdfc", "cat_travel", "Goa trip"),
        ).forEach { db.transactionDao().upsert(it) }
    }

    /** Twelve more entries on the 1st of this month, so Entries is long enough to scroll even on the first days of a month. */
    suspend fun fillLongMonth(db: AppDatabase, today: LocalDate = LocalDate.now()) {
        val first = today.withDayOfMonth(1).toString()
        (1..12).forEach { n -> db.transactionDao().upsert(entry("long$n", "EXPENSE", n * 10_00L, first, "acc_cash", "cat_food", "Snack $n")) }
    }

    /** A transfer planned for [date] (spec 21.1). */
    suspend fun planTransfer(db: AppDatabase, date: LocalDate) = db.transactionDao().upsert(
        entry("planned", "TRANSFER", 5_000_00, date.toString(), "acc_hdfc", "cat_food", "Back to Cash").copy(toAccountId = "acc_cash", categoryId = null),
    )

    private fun account(id: String, name: String, type: String, icon: String, color: String, opening: Long, date: String, order: Int) =
        AccountEntity(id, createdAt = 1, updatedAt = 1, name = name, type = type, icon = icon, color = color, openingBalancePaise = opening,
            openingDate = date, includeInNetWorth = true, isArchived = false, sortOrder = order)

    private fun entry(id: String, type: String, paise: Long, date: String, account: String, category: String, note: String, sub: String? = null) =
        TransactionEntity(
            id = id, createdAt = 1, updatedAt = 1, type = type, amountPaise = paise, mySharePaise = paise,
            date = date, time = "12:30", accountId = account, toAccountId = null, categoryId = category,
            subcategoryId = sub, note = note, direction = null, personId = null, paidByPersonId = null, refundOfId = null,
            recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        )
}
