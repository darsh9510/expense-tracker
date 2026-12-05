package com.darsh.expensetracker.feature.reports.data

import com.darsh.expensetracker.core.database.dao.ReportDao
import com.darsh.expensetracker.core.database.dao.ReportEntryRow
import com.darsh.expensetracker.feature.reports.domain.CategoryInfo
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

    /** Every category by id, with its name, icon and colour. */
    fun observeCategories(): Flow<Map<String, CategoryInfo>> = dao.observeCategories().map { rows ->
        rows.associate { it.id to CategoryInfo(it.id, it.name, it.icon, it.color, it.parentId) }
    }

    /** The day of your first entry, so trend bars before it are left out (spec 5.3). */
    fun observeFirstDate(): Flow<LocalDate?> = dao.observeFirstDate().map { it?.let(LocalDate::parse) }
}

internal fun ReportEntryRow.toEntry() = ReportEntry(
    id = id, type = type, amountPaise = amountPaise, mySharePaise = mySharePaise, date = date, reportDate = reportDate,
    refundOfId = refundOfId, categoryId = categoryId, subcategoryId = subcategoryId, accountId = accountId,
    toAccountId = toAccountId, note = note,
)
