package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.OpeningDates
import com.darsh.expensetracker.core.database.accounts.openingClash
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.RecurringRepository
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Frequency
import com.darsh.expensetracker.feature.transactions.domain.RecurringMode
import com.darsh.expensetracker.feature.transactions.domain.RecurringRule
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Settings › Recurring and the rule editor (spec 2.7). */
@HiltViewModel
class RecurringViewModel @Inject constructor(
    private val repo: RecurringRepository,
    categories: CategoryRepository,
    private val entries: EntryRepository,
) : ViewModel() {

    val rules: StateFlow<List<RecurringRule>?> = repo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val categories: StateFlow<List<CategoryItem>> =
        categories.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    /** Account names by id, archived ones included, for the rule summaries. */
    val accountNames: StateFlow<Map<String, String>> =
        entries.observeAllAccountNames().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _editing = MutableStateFlow<RecurringRule?>(null)
    /** The rule being made or changed. Null while nothing is open. */
    val editing: StateFlow<RecurringRule?> = _editing.asStateFlow()

    /** Set when the schedule starts before its account's opening date (spec 10.1). */
    val openingClash: StateFlow<OpeningDates.Clash?> =
        combine(_editing, entries.observeAccounts()) { r, list ->
            r?.let { rule ->
                val to = if (rule.draft.type == EntryType.TRANSFER) rule.draft.toAccountId else null
                list.openingClash(rule.startDate, listOfNotNull(rule.draft.accountId, to))
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun useOpeningDate() {
        val c = openingClash.value ?: return
        update { it.copy(startDate = c.firstCountingDay.toString(), nextDate = maxOf(it.nextDate, c.firstCountingDay.toString())) }
    }

    fun countFromEntryDate() = viewModelScope.launch {
        val c = openingClash.value ?: return@launch
        entries.moveOpeningDate(c.accounts.map { it.id }, c.entryDate.toString())
    }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var madeFromEntryOn: LocalDate? = null

    /** A new rule from an entry: monthly on the entry's date to start with, adding entries by itself. */
    fun startNew(start: RecurringStart) {
        val date = LocalDate.parse(start.date)
        madeFromEntryOn = start.savedOn
        _message.value = null
        _editing.value = RecurringRule(
            id = "", name = start.name, draft = start.draft, frequency = Frequency.MONTHLY, interval = 1,
            weekDays = setOf(date.dayOfWeek), dayOfMonth = date.dayOfMonth, startDate = start.date, endDate = null,
            nextDate = start.date, mode = if (start.draft.amountPaise == null) RecurringMode.REMIND else RecurringMode.AUTO,
            isPaused = false,
        )
    }

    fun startEdit(id: String) = viewModelScope.launch {
        madeFromEntryOn = null
        _message.value = null
        _editing.value = repo.get(id)
    }

    fun update(change: (RecurringRule) -> RecurringRule) {
        _editing.value = _editing.value?.let(change)
        _message.value = null
    }

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        val rule = _editing.value ?: return@launch
        repo.save(rule, madeFromEntryOn).onSuccess { onDone() }.onFailure { _message.value = it.message }
    }

    fun setPaused(id: String, paused: Boolean) = viewModelScope.launch { repo.setPaused(id, paused) }

    fun delete(id: String, onDone: () -> Unit) = viewModelScope.launch { repo.delete(id); onDone() }

    /** "Income · ₹50,000 · Salary · HDFC Savings": what each entry will be. */
    fun summary(draft: EntryDraft): String {
        val cats = categories.value
        val names = accountNames.value
        val category = listOfNotNull(
            cats.firstOrNull { it.id == draft.categoryId }?.name, cats.firstOrNull { it.id == draft.subcategoryId }?.name,
        ).joinToString(" › ").ifEmpty { null }
        val account = draft.accountId?.let(names::get)
        val to = draft.toAccountId?.let(names::get)
        return listOfNotNull(
            draft.type.label,
            draft.amountPaise?.let(Money::formatList) ?: "amount typed each time",
            if (draft.type == EntryType.TRANSFER) null else category,
            if (draft.type == EntryType.TRANSFER && account != null && to != null) "$account to $to" else account,
            draft.note,
        ).joinToString(" · ")
    }

    /** Paid on Coming up (spec 14.3): moves a "Remind me" rule past the date just paid. */
    fun markPaid(ruleId: String, due: java.time.LocalDate) = viewModelScope.launch { repo.markPaid(ruleId, due) }
}
