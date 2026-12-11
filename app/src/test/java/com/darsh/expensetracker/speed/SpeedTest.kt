package com.darsh.expensetracker.speed

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummaryKind
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.testdata.TenYears
import com.darsh.expensetracker.feature.ai.data.AiSummaryRepository
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.reports.data.NetWorthRepository
import com.darsh.expensetracker.feature.reports.data.ReportRepository
import com.darsh.expensetracker.feature.reports.domain.Breakdown
import com.darsh.expensetracker.feature.reports.domain.SpendingCalendar
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.Search
import com.darsh.expensetracker.feature.transactions.domain.SearchForm
import com.darsh.expensetracker.widget.WidgetData
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/**
 * Spec 9.5: ten years of made-up data, and the work behind each main screen timed against a limit.
 * Each piece runs once to warm up, then three times; the middle time counts. The times are written to
 * build/speed.txt so CI can show them.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [35])
class SpeedTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var db: AppDatabase
    @Inject lateinit var entries: EntryRepository
    @Inject lateinit var people: PeopleRepository
    @Inject lateinit var ledger: LedgerRepository
    @Inject lateinit var reports: ReportRepository
    @Inject lateinit var netWorth: NetWorthRepository
    @Inject lateinit var budgets: BudgetRepository
    @Inject lateinit var widget: WidgetData
    @Inject lateinit var ai: AiSummaryRepository
    @Inject lateinit var upcoming: com.darsh.expensetracker.feature.planning.data.UpcomingRepository
    @Inject lateinit var goals: com.darsh.expensetracker.feature.planning.data.GoalRepository

    private val today = LocalDate.of(2026, 12, 11)
    private val results = mutableListOf<String>()
    private val slow = mutableListOf<String>()

    private fun time(name: String, limitMs: Long, work: suspend () -> Unit) {
        runBlocking { work() }
        val runs = (1..3).map {
            val start = System.nanoTime()
            runBlocking { work() }
            (System.nanoTime() - start) / 1_000_000
        }.sorted()
        val ms = runs[1]
        val line = "%-46s %5d ms  (limit %d ms)%s".format(name, ms, limitMs, if (ms > limitMs) "  TOO SLOW" else "")
        results += line
        println(line)
        if (ms > limitMs) slow += line
    }

    /** A part of a timed piece, shown under it to find what is slow. No limit of its own. */
    private fun part(name: String, work: suspend () -> Unit) {
        runBlocking { work() }
        val ms = (1..3).map {
            val start = System.nanoTime()
            runBlocking { work() }
            (System.nanoTime() - start) / 1_000_000
        }.sorted()[1]
        val line = "  - %-42s %5d ms".format(name, ms)
        results += line
        println(line)
    }

    @Test fun everyScreenIsQuickWithTenYearsOfData() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
        hilt.inject()
        val started = System.nanoTime()
        val made = TenYears.fill(db.openHelper.writableDatabase, today)
        println("Test data: $made in ${(System.nanoTime() - started) / 1_000_000} ms")
        assertTrue("about 40,000 entries, made $made", made.entries in 36_000..48_000)
        assertEquals(1_500, made.splits)
        assertEquals(200, made.debts)

        val month = YearMonth.from(today)
        time("Home totals and the first 50 entries", 100) {
            EntryList.summary(entries.observeMonth(month).first(), entries.observeRefundsOfMonth(month).first())
            entries.observeRecent(50, today.toString()).first()
            entries.observeAccounts().first()
        }
        time("Next 50 entries when scrolling", 50) { entries.observeMonth(month.minusMonths(1)).first() }
        time("Search for a word in notes", 150) { entries.search(Search.request(SearchForm(text = "Toit"))!!).first() }
        time("A person's balance and list", 100) {
            people.observeAll().first()
            ledger.observeHistory("p_1").first()
        }
        val categories = runBlocking { reports.observeCategories().first() }
        fun report(from: LocalDate, to: LocalDate, before: LocalDate): suspend () -> Unit = {
            val now = reports.observe(from, to).first()
            val earlier = reports.observe(before, from.minusDays(1)).first()
            Breakdown.lines(now, earlier, categories)
            Breakdown.topSpends(now, 10)
        }
        time("Reports for one month", 150, report(month.atDay(1), today, month.minusMonths(1).atDay(1)))
        time("Reports for one year", 300, report(LocalDate.of(2026, 1, 1), today, LocalDate.of(2025, 1, 1)))
        time("Reports for all 10 years", 800, report(today.minusYears(10), today, today.minusYears(10)))
        time("Calendar month", 100) { SpendingCalendar.month(reports.observe(month.atDay(1), month.atEndOfMonth()).first(), month, today) }
        time("Net worth, 10 years month by month", 300) { netWorth.observeHistory(today).first() }
        time("Safe to spend, budgets and widget numbers", 100) {
            widget.load(today)
            budgets.observeMonth(month).first()
        }
        part("account balances") { budgets.balancesAndSpendAccounts() }
        part("bills due this month") { upcoming.list(today) }
        part("goal plans") { goals.observeGoals(month).first() }
        part("this month's entries and refunds") { entries.observeMonth(month).first(); entries.observeRefundsOfMonth(month).first() }
        part("budgets") { budgets.observeMonth(month).first() }
        time("AI summary for 12 months", 500) {
            val start = month.minusMonths(12).atDay(1)
            ai.build(AiScope(AiSummaryKind.CHAT, start, today, start, today, today, "Last 12 months", ""))
        }

        File("build").mkdirs()
        File("build/speed.txt").writeText(results.joinToString("\n") + "\n")
        assertTrue("Too slow:\n" + slow.joinToString("\n"), slow.isEmpty())
    }

    @Test fun theSameDataEveryRun() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fun fresh() = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        fun totals(d: AppDatabase) = d.query("SELECT SUM(amount_paise), COUNT(*), SUM(LENGTH(note)) FROM transactions", null).use {
            it.moveToFirst(); Triple(it.getLong(0), it.getLong(1), it.getLong(2))
        }
        val one = fresh()
        val two = fresh()
        assertEquals(TenYears.fill(one.openHelper.writableDatabase, today), TenYears.fill(two.openHelper.writableDatabase, today))
        assertEquals(totals(one), totals(two))
        one.close()
        two.close()
    }
}
