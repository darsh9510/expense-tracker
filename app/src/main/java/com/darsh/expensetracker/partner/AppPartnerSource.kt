package com.darsh.expensetracker.partner

import com.darsh.expensetracker.core.common.PayMonth
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.domain.BudgetPace
import com.darsh.expensetracker.feature.sync.data.PartnerSnapshotSource
import com.darsh.expensetracker.feature.sync.domain.PartnerRules
import com.darsh.expensetracker.feature.sync.domain.PartnerShares
import com.darsh.expensetracker.feature.sync.domain.PartnerSnapshot
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds your shared copy for your partner (spec 19.2) from your own data, with the same rules as your own screens:
 * balances as on Accounts, entries as on an account's page, budgets as on Plan. Only what's ticked goes in, notes only
 * with Share notes on, and people are never named.
 */
@Singleton
class AppPartnerSource @Inject constructor(
    private val budgets: BudgetRepository,
    private val entries: EntryRepository,
) : PartnerSnapshotSource {

    override suspend fun build(shares: PartnerShares, name: String, now: Long): PartnerSnapshot {
        val today = LocalDate.now()
        val thisMonth = PayMonth.now(today)
        val (balances, _) = budgets.balancesAndSpendAccounts()
        val shared = balances.filter { it.id in shares.accounts && !it.isArchived }.sortedBy { it.sortOrder }
        val sharedNames = shared.map { it.name }.toSet()

        val list = shared.flatMap { a ->
            (0..PartnerRules.MONTHS).flatMap { back -> entries.observeAccountMonth(a.id, a.openingDate, thisMonth.minusMonths(back)).first() }
                .distinctBy { it.row.id }
                .map { e ->
                    val into = e.changePaise > 0
                    val other = if (into) e.row.accountName else e.row.toAccountName
                    Triple(a.id, e, PartnerSnapshot.Entry(
                        id = e.row.id,
                        accountId = a.id,
                        date = e.row.date,
                        title = PartnerRules.entryTitle(e.row.type, into, e.row.categoryName, e.row.subcategoryName, other, other != null && other != a.name && other in sharedNames),
                        note = if (shares.notes) e.row.note?.takeIf { it.isNotBlank() } else null,
                        changePaise = e.changePaise,
                    ))
                }
        }

        // This month on the shared accounts: money that left them for spending, less refunds back.
        val (from, to) = PayMonth.range(thisMonth)
        val monthRows = list.filter { (_, e, _) -> e.row.date >= from && e.row.date <= to && (e.row.type == "EXPENSE" || e.row.type == "REFUND") }
        val byCategory = monthRows.groupBy { (_, e, _) -> e.row.categoryName ?: "Other" }.mapValues { (_, v) -> v.sumOf { -it.second.changePaise } }
        val month = PartnerSnapshot.Month(
            label = thisMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
            dates = PayMonth.dates(thisMonth, PayMonth.day.value),
            spentPaise = byCategory.values.sum(),
            top = byCategory.filter { it.value > 0 }.entries.sortedByDescending { it.value }.take(3).map { PartnerSnapshot.Line(it.key, it.value) },
        )

        val budgetMonth = budgets.observeMonth(thisMonth).first()
        val sharedBudgets = budgetMonth.statuses.filter { (it.categoryId ?: BudgetRepository.ALL) in shares.budgets }.map { s ->
            PartnerSnapshot.Budget(
                name = budgetMonth.categories.firstOrNull { it.id == s.categoryId }?.name ?: BudgetRepository.ALL_NAME,
                spentPaise = s.spentPaise,
                limitPaise = s.limitPaise,
                paceText = BudgetPace.line(s.limitPaise, s.spentPaise, today)?.text,
            )
        }

        return PartnerSnapshot(
            name = name,
            updatedAt = now,
            accounts = shared.map { PartnerSnapshot.Account(it.id, it.name, it.type, it.icon, it.color, it.balancePaise) },
            entries = list.map { it.third }.sortedByDescending { it.date },
            month = month,
            budgets = sharedBudgets,
        )
    }
}
