package com.darsh.expensetracker.feature.reports.data

import com.darsh.expensetracker.core.database.dao.ReportDao
import com.darsh.expensetracker.core.database.dao.ReportEntryRow
import com.darsh.expensetracker.feature.reports.domain.CategoryInfo
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Entries for reports (v0.5). Reads only. */
@Singleton
class ReportRepository @Inject constructor(private val dao: ReportDao) {

    /**
     * Entries counting on a day from [from] to [to], with their tags and people (spec 5.8). A refund linked to an
     * expense carries the expense's tags and people, the same way it carries its category. With [byOwnDate], entries
     * are picked by their own date, as the transaction list shows them (for export, spec 5.9).
     */
    fun observe(from: LocalDate, to: LocalDate, byOwnDate: Boolean = false): Flow<List<ReportEntry>> {
        val f = from.toString()
        val t = to.toString()
        val entries = if (byOwnDate) dao.observeByOwnDate(f, t) else dao.observeBetween(f, t)
        return combine(entries, dao.observeTagLinks(f, t), dao.observePersonLinks(f, t)) { rows, tags, people ->
            val tagsBy = tags.groupBy({ it.entryId }, { it.otherId })
            val peopleBy = people.groupBy({ it.entryId }, { it.otherId })
            rows.map { row ->
                val key = row.refundOfId?.takeIf { row.type == ReportEntry.TYPE_REFUND } ?: row.id
                row.toEntry().copy(
                    tagIds = (tagsBy[key].orEmpty() + tagsBy[row.id].orEmpty()).toSet(),
                    personIds = (peopleBy[key].orEmpty() + peopleBy[row.id].orEmpty()).toSet(),
                )
            }
        }
    }

    /** What the filter sheet lists: accounts, tags and people, by id with their names. */
    data class Choices(val accounts: List<Pair<String, String>>, val tags: List<Pair<String, String>>, val people: List<Pair<String, String>>)

    fun observeChoices(): Flow<Choices> = combine(dao.observeAccounts(), dao.observeTags(), dao.observePeople()) { a, t, p ->
        Choices(a.map { it.id to it.name }, t.map { it.id to it.name }, p.map { it.id to it.name })
    }

    /** Entries of [period] and the period before it, in one read, for the comparison (spec 5.1). */
    fun observeWithPrevious(period: Period): Flow<List<ReportEntry>> = observe(period.previous().start, period.end)

    /** Every category by id, with its name, icon and colour. */
    fun observeCategories(): Flow<Map<String, CategoryInfo>> = dao.observeCategories().map { rows ->
        rows.associate { it.id to CategoryInfo(it.id, it.name, it.icon, it.color, it.parentId, it.isDeleted) }
    }

    /** The day of your first entry, so trend bars before it are left out (spec 5.3). */
    fun observeFirstDate(): Flow<LocalDate?> = dao.observeFirstDate().map { it?.let(LocalDate::parse) }
}

internal fun ReportEntryRow.toEntry() = ReportEntry(
    id = id, type = type, amountPaise = amountPaise, mySharePaise = mySharePaise, date = date, reportDate = reportDate,
    refundOfId = refundOfId, categoryId = categoryId, subcategoryId = subcategoryId, accountId = accountId,
    toAccountId = toAccountId, note = note,
)
