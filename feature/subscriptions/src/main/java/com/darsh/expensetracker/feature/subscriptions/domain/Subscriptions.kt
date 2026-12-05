package com.darsh.expensetracker.feature.subscriptions.domain

import com.darsh.expensetracker.core.common.Money
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How often a subscription renews (spec 4.4). [perYear] is how many times a year it charges. */
enum class BillingCycle(val label: String, val perYear: Int) {
    WEEKLY("Weekly", 52),
    MONTHLY("Monthly", 12),
    QUARTERLY("Every 3 months", 4),
    YEARLY("Yearly", 1);

    /** "a week", "a month"... for "₹649 a month". */
    val per: String get() = when (this) {
        WEEKLY -> "a week"
        MONTHLY -> "a month"
        QUARTERLY -> "every 3 months"
        YEARLY -> "a year"
    }

    /** The [k]th renewal after [start]. Months are counted from [start], so the 31st comes back after February. */
    fun step(start: LocalDate, k: Long): LocalDate = when (this) {
        WEEKLY -> start.plusWeeks(k)
        MONTHLY -> start.plusMonths(k)
        QUARTERLY -> start.plusMonths(3 * k)
        YEARLY -> start.plusYears(k)
    }

    companion object {
        fun from(text: String): BillingCycle = entries.firstOrNull { it.name == text } ?: MONTHLY
    }
}

/** The pure rules for subscriptions (specs 4.4 and 4.6). Tested without a phone. */
object Subscriptions {
    /** At most this many missed renewals are added in one go (a phone left off for years). */
    const val MAX_CATCH_UP = 60

    /**
     * The renewal after [due]. [origin] is the first renewal we know of (its earliest payment), so a subscription
     * on the 31st goes 31 Jan, 28 Feb, 31 Mar. If [due] isn't on [origin]'s schedule (the date was edited), [due] starts a new one.
     */
    fun nextAfter(due: LocalDate, cycle: BillingCycle, origin: LocalDate? = null): LocalDate {
        val start = origin?.takeIf { it <= due } ?: due
        val approx = when (cycle) {
            BillingCycle.WEEKLY -> ChronoUnit.WEEKS.between(start, due)
            BillingCycle.MONTHLY -> ChronoUnit.MONTHS.between(start, due)
            BillingCycle.QUARTERLY -> ChronoUnit.MONTHS.between(start, due) / 3
            BillingCycle.YEARLY -> ChronoUnit.YEARS.between(start, due)
        }
        val k = (maxOf(0, approx - 1)..approx + 1).firstOrNull { cycle.step(start, it) == due }
        return if (k != null) cycle.step(start, k + 1) else cycle.step(due, 1)
    }

    /** Every renewal date from [due] up to and including [today]: the ones to add now. */
    fun dueDates(due: LocalDate, cycle: BillingCycle, origin: LocalDate?, today: LocalDate): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        var d = due
        while (d <= today && out.size < MAX_CATCH_UP) {
            out += d
            d = nextAfter(d, cycle, origin ?: out.first())
        }
        return out
    }

    /** The first renewal after the dates in [dueDates] were added. */
    fun nextAfterAll(due: LocalDate, cycle: BillingCycle, origin: LocalDate?, added: List<LocalDate>): LocalDate =
        if (added.isEmpty()) due else nextAfter(added.last(), cycle, origin ?: added.first())

    /** One subscription's cost a month, in paise, rounded to the paisa (spec 4.6). */
    fun monthlyPaise(amountPaise: Long, cycle: BillingCycle): Long = divideBy12(amountPaise * cycle.perYear)

    data class Totals(val monthlyPaise: Long, val yearlyPaise: Long)

    /** The total of active subscriptions. Rounded once, on the total, so it doesn't drift. */
    fun totals(active: List<Pair<Long, BillingCycle>>): Totals {
        val yearly = active.sumOf { (amount, cycle) -> amount * cycle.perYear }
        return Totals(divideBy12(yearly), yearly)
    }

    private fun divideBy12(paise: Long): Long =
        BigDecimal.valueOf(paise).divide(BigDecimal.valueOf(12), 0, RoundingMode.HALF_UP).toLong()

    /** "₹649 a month", or "₹1,499 a year · ₹124.92 a month". */
    fun priceText(amountPaise: Long, cycle: BillingCycle): String {
        val main = Money.formatList(amountPaise) + " " + cycle.per
        return if (cycle == BillingCycle.MONTHLY) main else main + " · " + Money.formatList(monthlyPaise(amountPaise, cycle)) + " a month"
    }

    /** What the user typed on the add or edit screen. */
    data class Form(
        val name: String = "",
        val amountText: String = "",
        val cycle: BillingCycle = BillingCycle.MONTHLY,
        val nextDue: String,
        val accountId: String? = null,
        val categoryId: String? = null,
        val subcategoryId: String? = null,
        val note: String = "",
        val autoCreate: Boolean = true,
        /** Days before the renewal to remind you, or null for no reminder (spec 4.5). */
        val remindDays: Int? = null,
    )

    sealed interface Check {
        data class Valid(val name: String, val amountPaise: Long, val note: String?) : Check
        data class Invalid(val message: String) : Check
    }

    fun validate(f: Form): Check {
        val name = f.name.trim()
        if (name.isEmpty()) return Check.Invalid("Give the subscription a name, like Netflix.")
        val amount = Money.parse(f.amountText)?.takeIf { it > 0 } ?: return Check.Invalid("Enter the price, more than ₹0.")
        if (f.accountId == null) return Check.Invalid("Pick the account it is charged to.")
        return Check.Valid(name, amount, f.note.trim().ifEmpty { null })
    }
}
