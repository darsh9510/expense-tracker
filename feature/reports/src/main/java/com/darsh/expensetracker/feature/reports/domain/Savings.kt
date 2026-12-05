package com.darsh.expensetracker.feature.reports.domain

import java.time.LocalDate

/** Income, spending, what's left and the savings rate for a period (spec 5.5). */
data class Savings(val incomePaise: Long, val spentPaise: Long) {
    val savedPaise: Long get() = incomePaise - spentPaise

    /** The savings rate in tenths of a percent (300 = 30.0%), rounded half away from zero; null with no income. */
    val rateTenths: Long? get() = if (incomePaise <= 0) null else {
        val r = (Math.abs(savedPaise) * 2000 + incomePaise) / (incomePaise * 2)
        if (savedPaise < 0) -r else r
    }

    /** "30.0%", "-25.0%", or "–" with no income. */
    val rateText: String get() = rateTenths?.let { t -> (if (t < 0) "-" else "") + "${Math.abs(t) / 10}.${Math.abs(t) % 10}%" } ?: "–"

    companion object {
        fun of(entries: List<ReportEntry>): Savings = Savings(ReportMath.income(entries), ReportMath.spent(entries))
    }
}

/** One pair of bars on the income vs expense chart. [savings] is null before your first entry. */
data class SavingsBar(val period: Period, val savings: Savings?, val isCurrent: Boolean)

object SavingsTrend {
    /** Income and spending for each of [bars] (the same periods as the trend chart, spec 5.3). */
    fun bars(entries: List<ReportEntry>, bars: List<Period>, firstEntry: LocalDate?, today: LocalDate): List<SavingsBar> =
        bars.map { p ->
            val known = firstEntry != null && !p.end.isBefore(firstEntry)
            SavingsBar(p, if (known) Savings.of(ReportMath.inPeriod(entries, p)) else null, p.isCurrent(today))
        }
}
