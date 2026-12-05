package com.darsh.expensetracker.feature.investments.domain

import java.time.LocalDate
import java.time.YearMonth

/** One version of a SIP (spec 6.6): its total from [effectiveFrom], split across funds. */
data class SipVersion(val id: String, val effectiveFrom: LocalDate, val totalPaise: Long, val note: String?, val split: List<FundShare>)

/** How much of a version goes to one fund. */
data class FundShare(val fundId: String, val amountPaise: Long)

/** The SIP rules of specs 6.5 and 6.6. Pure, so they are tested without a phone. */
object Sips {
    const val AUTO = "AUTO"
    const val REMIND = "REMIND"
    const val ACTIVE = "ACTIVE"
    const val PAUSED = "PAUSED"
    const val STOPPED = "STOPPED"

    /** The debit date in [month]: day 31 in a 30 day month is the last day (same as recurring rules). */
    fun dateIn(month: YearMonth, dayOfMonth: Int): LocalDate = month.atDay(minOf(dayOfMonth, month.lengthOfMonth()))

    /** The first debit date on or after [from]. */
    fun firstOnOrAfter(from: LocalDate, dayOfMonth: Int): LocalDate {
        val inMonth = dateIn(YearMonth.from(from), dayOfMonth)
        return if (inMonth >= from) inMonth else dateIn(YearMonth.from(from).plusMonths(1), dayOfMonth)
    }

    /** The debit date after [date]. */
    fun next(date: LocalDate, dayOfMonth: Int): LocalDate = dateIn(YearMonth.from(date).plusMonths(1), dayOfMonth)

    /**
     * Instalments due by [today], from [nextDate] on, each once. Stops at [endDate].
     * A phone that was off for three months gets three, never more.
     */
    fun dueDates(nextDate: LocalDate, dayOfMonth: Int, endDate: LocalDate?, today: LocalDate): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        var d = nextDate
        while (d <= today && (endDate == null || d <= endDate) && out.size < 120) {
            out += d
            d = next(d, dayOfMonth)
        }
        return out
    }

    /** The version that applies on [date]: the newest that started on or before it. */
    fun versionOn(date: LocalDate, versions: List<SipVersion>): SipVersion? =
        versions.filter { it.effectiveFrom <= date }.maxByOrNull { it.effectiveFrom }

    /** Checks a split: at least one fund, each above ₹0, no fund twice, and adding up to the total. Returns a message, or null when fine. */
    fun checkSplit(totalPaise: Long, split: List<FundShare>): String? = when {
        totalPaise <= 0 -> "Enter the monthly amount"
        split.isEmpty() -> "Pick at least one fund"
        split.any { it.amountPaise <= 0 } -> "Each fund needs an amount above ₹0"
        split.map { it.fundId }.toSet().size != split.size -> "A fund is listed twice"
        split.sumOf { it.amountPaise } != totalPaise -> "The funds add up to " +
            com.darsh.expensetracker.core.common.Money.formatList(split.sumOf { it.amountPaise }) + ", not " +
            com.darsh.expensetracker.core.common.Money.formatList(totalPaise)
        else -> null
    }

    /** Whether an edit changes the amount or the split, which adds a version (spec 6.6). Name, day or account changes don't. */
    fun changesVersion(current: SipVersion?, totalPaise: Long, split: List<FundShare>): Boolean =
        current == null || current.totalPaise != totalPaise ||
            current.split.map { it.fundId to it.amountPaise }.toSet() != split.map { it.fundId to it.amountPaise }.toSet()
}
