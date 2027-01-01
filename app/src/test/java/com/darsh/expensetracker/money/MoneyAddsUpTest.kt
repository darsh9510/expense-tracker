package com.darsh.expensetracker.money

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.common.UpcomingKind
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.testdata.TenYears
import com.darsh.expensetracker.feature.accounts.data.AccountRepository
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.data.GoalRepository
import com.darsh.expensetracker.feature.planning.data.UpcomingRepository
import com.darsh.expensetracker.feature.planning.domain.Goals
import com.darsh.expensetracker.feature.reports.data.NetWorthRepository
import com.darsh.expensetracker.feature.reports.data.ReportRepository
import com.darsh.expensetracker.feature.reports.domain.Breakdown
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.widget.WidgetData
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/**
 * Spec 10.2: the same money shows the same everywhere. Ten years of test data (9.5) plus a set of tricky
 * hand-made entries, then every screen's figure is compared, to the paisa. Each mismatch it ever finds becomes
 * a GitHub Issue and a fix. Runs on the test database in memory, never a real one.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [35])
class MoneyAddsUpTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var db: AppDatabase
    @Inject lateinit var entries: EntryRepository
    @Inject lateinit var accounts: AccountRepository
    @Inject lateinit var people: PeopleRepository
    @Inject lateinit var reports: ReportRepository
    @Inject lateinit var netWorth: NetWorthRepository
    @Inject lateinit var budgets: BudgetRepository
    @Inject lateinit var goals: GoalRepository
    @Inject lateinit var upcoming: UpcomingRepository
    @Inject lateinit var widget: WidgetData

    private val today = LocalDate.of(2026, 12, 11)
    private val thisMonth = YearMonth.from(today)
    private val problems = mutableListOf<String>()

    private fun check(what: String, expected: Long, actual: Long) {
        if (expected != actual) problems += "$what: expected $expected paise, got $actual (off by ${actual - expected})"
    }

    @Before fun fill() = runBlocking {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
        hilt.inject()
        TenYears.fill(db.openHelper.writableDatabase, today)
        tricky()
    }

    /** The hand-made cases that have tripped money apps before. */
    private suspend fun tricky() {
        fun form(type: EntryType, amount: String, date: String, account: String?, category: String? = "cat_food") =
            EntryForm(type = type, amountText = amount, categoryId = category, accountId = account, date = date)
        // A split bill with an odd total, and its refund in the same month.
        val split = entries.save(null, form(EntryType.EXPENSE, "1001", "2026-12-03", "acc_cash").copy(split = SplitForm(people = listOf("p_0", "p_1")))).getOrThrow().id
        entries.save(null, form(EntryType.REFUND, "333.67", "2026-12-04", "acc_cash", null).copy(refundOfId = split)).getOrThrow()
        // An expense late last month, refunded this month: the refund lowers last month (spec 2.6).
        val late = entries.save(null, form(EntryType.EXPENSE, "999.99", "2026-11-30", "acc_gpay")).getOrThrow().id
        entries.save(null, form(EntryType.REFUND, "250", "2026-12-02", "acc_gpay", null).copy(refundOfId = late)).getOrThrow()
        // A bill someone else paid: only your share, no account.
        entries.save(null, form(EntryType.EXPENSE, "1200", "2026-12-05", null).copy(split = SplitForm(people = listOf("p_2"), paidBy = "p_2"))).getOrThrow()
        // A transfer, a standalone cashback, a card spend across the statement date, and odd paise.
        entries.save(null, form(EntryType.TRANSFER, "5000", "2026-12-06", "acc_hdfc", null).copy(toAccountId = "acc_cash")).getOrThrow()
        // A transfer marked to send back, and part of it sent back (spec 21.2): plain transfers to every figure.
        val lent = entries.save(null, form(EntryType.TRANSFER, "3000", "2026-11-28", "acc_hdfc", null).copy(toAccountId = "acc_cash").withSendBack(true)).getOrThrow().id
        entries.save(null, form(EntryType.TRANSFER, "1250.50", "2026-12-06", "acc_cash", null).copy(toAccountId = "acc_hdfc", refundOfId = lent)).getOrThrow()
        entries.save(null, form(EntryType.REFUND, "49.50", "2026-12-06", "acc_card1", null)).getOrThrow()
        entries.save(null, form(EntryType.EXPENSE, "0.01", "2026-12-07", "acc_card1")).getOrThrow()
        entries.save(null, form(EntryType.EXPENSE, "99999.99", "2026-12-09", "acc_card2", "cat_shopping")).getOrThrow()
        // An entry in Trash counts nowhere.
        val gone = entries.save(null, form(EntryType.EXPENSE, "777", "2026-12-08", "acc_cash")).getOrThrow().id
        entries.moveToTrash(gone)
        // An account opened this month with an entry dated before it (spec 10.1).
        db.accountDao().upsert(
            AccountEntity(id = "acc_new", createdAt = 1, updatedAt = 1, name = "New wallet", type = "CASH", icon = "Cash", color = "#2E7D32",
                openingBalancePaise = 1_000_00, openingDate = "2026-12-08", includeInNetWorth = true, isArchived = false, sortOrder = 99),
        )
        entries.save(null, form(EntryType.EXPENSE, "300", "2026-12-01", "acc_new")).getOrThrow()
        entries.save(null, form(EntryType.EXPENSE, "120", "2026-12-09", "acc_new")).getOrThrow()
        // An account left out of net worth, and an archived one.
        db.accountDao().get("acc_sbi")?.let { db.accountDao().upsert(it.copy(includeInNetWorth = false)) }
        accounts.setArchived("acc_gpay", true)
        // A budget for every spending category, so budgets are compared too.
        listOf("cat_food", "cat_shopping", "cat_transport", "cat_fun").forEach { budgets.save(it, 10_000_00, thisMonth.minusMonths(24)) }
    }

    /** Each account's balance worked out here from the raw rows, the rules written out once more. */
    private fun scratchBalances(): Map<String, Long> {
        val opening = mutableMapOf<String, Pair<Long, String>>()
        db.query("SELECT id, opening_balance_paise, opening_date FROM accounts WHERE is_deleted = 0", null).use { c ->
            while (c.moveToNext()) opening[c.getString(0)] = c.getLong(1) to c.getString(2)
        }
        val balance = opening.mapValues { it.value.first }.toMutableMap()
        db.query("SELECT type, amount_paise, account_id, to_account_id, direction, date FROM transactions WHERE is_deleted = 0", null).use { c ->
            while (c.moveToNext()) {
                val type = c.getString(0)
                val paise = c.getLong(1)
                val from = c.getString(2)
                val to = c.getString(3)
                val direction = c.getString(4)
                val date = c.getString(5)
                fun counts(acc: String?) = acc != null && opening[acc]?.let { date >= it.second } == true
                if (counts(from)) {
                    balance[from!!] = balance.getValue(from) + when (type) {
                        "INCOME", "REFUND" -> paise
                        "EXPENSE", "TRANSFER" -> -paise
                        "DEBT" -> if (direction == "IN") paise else -paise
                        else -> 0
                    }
                }
                if (type == "TRANSFER" && to != from && counts(to)) balance[to!!] = balance.getValue(to) + paise
            }
        }
        return balance
    }

    @Test fun everyFigureAgreesToThePaisa() = runBlocking {
        val categories = reports.observeCategories().first()

        // 1 and 2. Each month of the last two years: spent, income and each category, Home against Reports.
        for (back in 0L..24L) {
            val month = thisMonth.minusMonths(back)
            val home = EntryList.summary(entries.observeMonth(month).first(), entries.observeRefundsOfMonth(month).first(), top = Int.MAX_VALUE)
            val rows = reports.observe(month.atDay(1), month.atEndOfMonth()).first()
            check("$month spent, Home vs Reports", home.spentPaise, ReportMath.spent(rows))
            check("$month income, Home vs Reports", home.incomePaise, ReportMath.income(rows))
            val byCategory = Breakdown.lines(rows, emptyList(), categories).associate { it.id to it.paise }
            home.topCategories.forEach { c -> check("$month ${c.name}, Home vs Reports", c.paise, byCategory[c.categoryId] ?: 0L) }
            // Budgets count the same spending per category.
            budgets.observeMonth(month).first().statuses.forEach { s ->
                check("$month budget ${s.categoryId}, Budgets vs Reports", byCategory[s.categoryId] ?: 0L, s.spentPaise.coerceAtLeast(0))
            }
        }

        // The widget shows this month's spending as Home does.
        val numbers = widget.load(today)
        val home = EntryList.summary(entries.observeMonth(thisMonth).first(), entries.observeRefundsOfMonth(thisMonth).first())
        check("This month spent, widget vs Home", home.spentPaise, numbers.monthPaise)

        // 3. Each account's balance, Accounts screen against the raw rows.
        val scratch = scratchBalances()
        val shown = db.accountDao().observeWithBalancesOnce()
        shown.forEach { a -> check("Balance of ${a.name}", scratch.getValue(a.id), a.balancePaise) }
        // The widget lists the same balances for the accounts it shows.
        numbers.accounts.forEach { w -> check("Widget balance of ${w.name}", shown.first { it.name == w.name }.balancePaise, w.balancePaise) }

        // 4. Net worth today: cash, bank and cards from the same balances.
        val included = db.query("SELECT id, type FROM accounts WHERE is_deleted = 0 AND include_in_net_worth = 1", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) }
        }
        val nw = netWorth.observeHistory(today).first().last().second
        val notInvested = included.filterValues { it != "INVESTMENT" }.keys.sumOf { scratch.getValue(it) }
        check("Net worth cash, bank and cards", notInvested, nw.cashAndBankPaise - nw.cardDuesPaise)

        // 5. What people owe, People against net worth.
        val everyone = people.observeAll().first()
        check("Owed to you, People vs net worth", everyone.filter { it.balancePaise > 0 }.sumOf { it.balancePaise }, nw.owedToYouPaise)
        check("You owe, People vs net worth", everyone.filter { it.balancePaise < 0 }.sumOf { -it.balancePaise }, nw.youOwePaise)

        // 6. Safe to spend, added up by hand from its parts.
        val live = shown.filter { it.id in included.keys && (!it.isArchived || it.balancePaise != 0L) }
        val money = live.filter { it.type in setOf("CASH", "BANK", "UPI_WALLET") }.sumOf { scratch.getValue(it.id) }
        val owed = live.filter { it.type == "CREDIT_CARD" && scratch.getValue(it.id) < 0 }.sumOf { -scratch.getValue(it.id) }
        // Bills still to pay this month: money going out, not card payments (those are already in "owed").
        val bills = upcoming.list(today)
            .filter { it.flow == MoneyFlow.OUT && it.kind != UpcomingKind.CARD && !it.date.isBefore(today) && YearMonth.from(it.date) == thisMonth }
            .sumOf { it.amountPaise }
        val goalsLeft = goals.observeGoals(thisMonth).first().sumOf { Goals.planLeftThisMonth(it) }
        check("Safe to spend, widget vs its parts", money - owed - bills - goalsLeft, numbers.safePaise ?: Long.MIN_VALUE)

        assertTrue("Money that doesn't add up:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun theCheckNoticesOnePaisa() = runBlocking {
        // Change one entry by one paisa behind the app's back: the raw rows and the screens must still agree, so this
        // proves the comparison really reads both sides rather than one.
        val before = scratchBalances().getValue("acc_cash")
        db.openHelper.writableDatabase.execSQL(
            "UPDATE transactions SET amount_paise = amount_paise + 1 WHERE id = (SELECT id FROM transactions WHERE account_id = 'acc_cash' AND type = 'EXPENSE' AND is_deleted = 0 LIMIT 1)",
        )
        assertEquals(before - 1, scratchBalances().getValue("acc_cash"))
        assertEquals(before - 1, db.accountDao().observeWithBalancesOnce().first { it.id == "acc_cash" }.balancePaise)
        check("deliberate", before, before - 1)
        assertEquals(1, problems.size)
    }

    /** Spec 21.1: planned entries of every kind move no figure today, and the figures still agree with each other. */
    @Test fun plannedEntriesMoveNothingUntilTheirDate() = runBlocking {
        val now = LocalDate.now()
        val due = now.plusDays(45).toString()
        suspend fun balances() = db.accountDao().observeWithBalancesOnce().associate { it.id to it.balancePaise }
        suspend fun owed() = people.observeAll().first().associate { it.id to it.balancePaise }
        suspend fun worth() = netWorth.observeHistory(now).first().last().second
        val before = Triple(balances(), owed(), worth())
        val widgetBefore = widget.load(now).accounts

        fun form(type: EntryType, amount: String, category: String? = null) =
            EntryForm(type = type, amountText = amount, categoryId = category, accountId = "acc_hdfc", date = due)
        entries.save(null, form(EntryType.EXPENSE, "5000", "cat_food")).getOrThrow()
        entries.save(null, form(EntryType.EXPENSE, "900", "cat_food").copy(split = SplitForm(people = listOf("p_0", "p_1")))).getOrThrow()
        entries.save(null, form(EntryType.TRANSFER, "3000").copy(toAccountId = "acc_cash")).getOrThrow()
        entries.save(null, form(EntryType.EXPENSE, "1200", "cat_food").copy(accountId = "acc_card1")).getOrThrow()

        assertEquals(before, Triple(balances(), owed(), worth()))
        assertEquals(widgetBefore, widget.load(now).accounts)

        // On the date they all count, and net worth drops by what left: your share of each bill.
        val then = db.accountDao().observeWithBalancesOn(due).first().associate { it.id to it.balancePaise }
        assertEquals(before.first.getValue("acc_hdfc") - 8_900_00, then.getValue("acc_hdfc"))
        assertEquals(before.first.getValue("acc_cash") + 3_000_00, then.getValue("acc_cash"))
        assertEquals(before.first.getValue("acc_card1") - 1_200_00, then.getValue("acc_card1"))
        assertEquals(before.third.totalPaise - 6_500_00, netWorth.observeHistory(LocalDate.parse(due)).first().last().second.totalPaise)
    }
}
