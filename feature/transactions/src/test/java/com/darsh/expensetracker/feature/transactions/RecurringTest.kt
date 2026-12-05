package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Frequency
import com.darsh.expensetracker.feature.transactions.domain.Recurring
import com.darsh.expensetracker.feature.transactions.domain.RecurringMode
import com.darsh.expensetracker.feature.transactions.domain.RecurringRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** The schedule rules from specs/v0.2/2.7-recurring.md that need no database. */
class RecurringTest {
    private val salary = EntryDraft(EntryType.INCOME, 50_000_00, "cat_salary", null, "hdfc", null, "Salary", emptyList())

    private fun rule(
        frequency: Frequency, start: String, interval: Int = 1, dayOfMonth: Int? = null,
        days: Set<DayOfWeek> = emptySet(), end: String? = null, paused: Boolean = false,
    ): RecurringRule {
        val r = RecurringRule("r", "Salary", salary, frequency, interval, days, dayOfMonth, start, end, start, RecurringMode.AUTO, paused)
        return r.copy(nextDate = Recurring.firstDate(r).toString())
    }

    /** Runs the job on each of [days], like the daily background job, and returns every entry date made. */
    private fun runDaily(r: RecurringRule, from: LocalDate, to: LocalDate): List<LocalDate> {
        var rule = r
        val made = mutableListOf<LocalDate>()
        var day = from
        while (!day.isAfter(to)) {
            val (dates, next) = Recurring.due(rule, day)
            made += dates
            rule = rule.copy(nextDate = next.toString())
            day = day.plusDays(1)
        }
        return made
    }

    @Test fun monthlyOnThe31stFallsOnTheLastDayOfShorterMonths() {
        val r = rule(Frequency.MONTHLY, "2027-01-31", dayOfMonth = 31)
        val made = runDaily(r, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 4, 30))
        assertEquals(listOf("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30"), made.map { it.toString() })
    }

    @Test fun februaryHas29DaysInALeapYear() {
        val r = rule(Frequency.MONTHLY, "2028-01-31", dayOfMonth = 31)
        val (dates, _) = Recurring.due(r, LocalDate.of(2028, 3, 1))
        assertEquals(listOf("2028-01-31", "2028-02-29"), dates.map { it.toString() })
    }

    @Test fun runningTheJobTwiceOnTheSameDayCreatesNothingExtra() {
        val r = rule(Frequency.DAILY, "2026-12-01")
        val today = LocalDate.of(2026, 12, 5)
        val (first, next) = Recurring.due(r, today)
        assertEquals(5, first.size)
        val (second, _) = Recurring.due(r.copy(nextDate = next.toString()), today)
        assertTrue(second.isEmpty())
    }

    @Test fun afterTenDaysOffADailyRuleCreatesExactlyTen() {
        val r = rule(Frequency.DAILY, "2026-12-01").copy(nextDate = "2026-12-06")
        val (dates, next) = Recurring.due(r, LocalDate.of(2026, 12, 15))
        assertEquals(10, dates.size)
        assertEquals(dates, dates.distinct())
        assertEquals("2026-12-16", next.toString())
    }

    @Test fun aPausedRuleCreatesNothing() {
        val r = rule(Frequency.DAILY, "2026-12-01", paused = true)
        assertTrue(Recurring.due(r, LocalDate.of(2026, 12, 31)).first.isEmpty())
    }

    @Test fun nothingIsMadeAfterTheEndDate() {
        val r = rule(Frequency.DAILY, "2026-12-01", end = "2026-12-03")
        assertEquals(3, Recurring.due(r, LocalDate.of(2026, 12, 31)).first.size)
    }

    @Test fun weeklyOnPickedDaysEveryTwoWeeks() {
        // 2026-12-02 is a Wednesday.
        val r = rule(Frequency.WEEKLY, "2026-12-02", interval = 2, days = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        assertEquals("2026-12-03", r.nextDate)
        val (dates, _) = Recurring.due(r, LocalDate.of(2026, 12, 31))
        assertEquals(listOf("2026-12-03", "2026-12-14", "2026-12-17", "2026-12-28", "2026-12-31"), dates.map { it.toString() })
    }

    @Test fun monthlyStartsNextMonthWhenTheDateHasPassed() {
        assertEquals("2027-01-01", rule(Frequency.MONTHLY, "2026-12-05", dayOfMonth = 1).nextDate)
        assertEquals("2026-12-05", rule(Frequency.MONTHLY, "2026-12-05", dayOfMonth = 5).nextDate)
    }

    @Test fun yearlyOnLeapDayFallsOnThe28thInOtherYears() {
        val r = rule(Frequency.YEARLY, "2028-02-29", dayOfMonth = 29)
        val (dates, _) = Recurring.due(r, LocalDate.of(2030, 3, 1))
        assertEquals(listOf("2028-02-29", "2029-02-28", "2030-02-28"), dates.map { it.toString() })
    }

    @Test fun weekDaysFitInOneNumberAndBack() {
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.SUNDAY)
        assertEquals(1 + 4 + 64, Recurring.encodeDays(days))
        assertEquals(days, Recurring.decodeDays(69))
        assertNull(Recurring.encodeDays(emptySet()))
    }

    @Test fun aRuleMadeFromASavedEntrySkipsThatEntrysDate() {
        val r = rule(Frequency.MONTHLY, "2026-12-01", dayOfMonth = 1)
        assertEquals(LocalDate.of(2027, 1, 1), Recurring.nextAfterExisting(r, LocalDate.of(2026, 12, 1)))
    }

    @Test fun schedulesReadInPlainEnglish() {
        assertEquals("Every month on the 1st", Recurring.describe(rule(Frequency.MONTHLY, "2026-12-01", dayOfMonth = 1)))
        assertEquals("Every day", Recurring.describe(rule(Frequency.DAILY, "2026-12-01")))
        assertEquals(
            "Every 2 weeks on Mon, Thu",
            Recurring.describe(rule(Frequency.WEEKLY, "2026-12-01", interval = 2, days = setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY))),
        )
        assertEquals("Every month on the 31st (or the last day)", Recurring.describe(rule(Frequency.MONTHLY, "2026-12-01", dayOfMonth = 31)))
    }

    @Test fun badSchedulesAreExplained() {
        assertEquals("Pick at least one day of the week.", Recurring.scheduleError(rule(Frequency.DAILY, "2026-12-01").copy(frequency = Frequency.WEEKLY)))
        assertEquals("The end date is before the start date.", Recurring.scheduleError(rule(Frequency.DAILY, "2026-12-05", end = "2026-12-01")))
        val noAmount = rule(Frequency.DAILY, "2026-12-01").let { it.copy(draft = it.draft.copy(amountPaise = null)) }
        assertTrue(Recurring.scheduleError(noAmount)!!.startsWith("Entries added by themselves need an amount"))
        assertNull(Recurring.scheduleError(noAmount.copy(mode = RecurringMode.REMIND)))
    }

    /** Spec 6.4: a weekly rule on Mondays shows each Monday of the next 30 days. */
    @Test fun weeklyMondaysInTheNext30Days() {
        val r = rule(Frequency.WEEKLY, "2026-12-07", days = setOf(DayOfWeek.MONDAY))
        val from = LocalDate.of(2026, 12, 5)
        val dates = Recurring.due(r, from.plusDays(30)).first.filter { it >= from }
        assertEquals(listOf("2026-12-07", "2026-12-14", "2026-12-21", "2026-12-28", "2027-01-04"), dates.map { it.toString() })
    }
}
