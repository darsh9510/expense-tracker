package com.darsh.expensetracker.feature.reports.data

import com.darsh.expensetracker.core.database.dao.ReportDao
import com.darsh.expensetracker.core.database.dao.ReportEntryRow
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Entries for reports (v0.5). Reads only. */
@Singleton
class ReportRepository @Inject constructor(private val dao: ReportDao) {

    /** Entries counting on a day from [from] to [to]. */
    fun observe(from: LocalDate, to: LocalDate): Flow<List<ReportEntry>> =
        dao.observeBetween(from.toString(), to.toString()).map { rows -> rows.map { it.toEntry() } }

    /** Entries of [period] and the period before it, in one read, for the comparison (spec 5.1). */
    fun observeWithPrevious(period: Period): Flow<List<ReportEntry>> = observe(period.previous().start, period.end)
}

internal fun ReportEntryRow.toEntry() = ReportEntry(
    id = id, type = type, amountPaise = amountPaise, mySharePaise = mySharePaise, date = date, reportDate = reportDate,
    refundOfId = refundOfId, categoryId = categoryId, subcategoryId = subcategoryId, accountId = accountId,
    toAccountId = toAccountId, note = note,
)
