package com.darsh.expensetracker.core.database.accounts

import com.darsh.expensetracker.core.common.OpeningDates
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.SyncStatus
import java.time.LocalDate

/**
 * "Count it from" (spec 10.1): moves the opening date of each of [accountIds] back to [date].
 * Only the date changes; the opening balance stays the same number. Synced like any account edit.
 */
suspend fun AccountDao.moveOpeningDate(accountIds: List<String>, date: String, now: Long = System.currentTimeMillis()) {
    accountIds.distinct().forEach { id ->
        val a = get(id) ?: return@forEach
        if (a.openingDate != date) upsert(a.copy(openingDate = date, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }
}

/** The opening date clash for an entry on [date] using [accountIds], looked up in this list (spec 10.1). */
fun List<AccountWithBalance>.openingClash(date: String, accountIds: List<String?>): OpeningDates.Clash? {
    val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
    return OpeningDates.clash(day, accountIds.map { id ->
        firstOrNull { it.id == id }?.let { OpeningDates.Account(it.id, it.name, LocalDate.parse(it.openingDate), it.openingBalancePaise) }
    })
}
