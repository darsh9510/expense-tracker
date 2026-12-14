package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.OpeningDates
import com.darsh.expensetracker.core.database.accounts.DefaultAccount
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.QuickAdd
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

/** The quick add card (spec 9.1). Saves through the same code as the entry screen. */
@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val entries: EntryRepository,
    private val categoryRepo: CategoryRepository,
    private val defaultAccount: DefaultAccount,
    private val templates: com.darsh.expensetracker.feature.transactions.data.TemplateRepository,
) : ViewModel() {

    val categories: StateFlow<List<CategoryItem>> =
        categoryRepo.observe().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val accounts: StateFlow<List<AccountWithBalance>> =
        entries.observeAccounts().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _uses = MutableStateFlow<Map<EntryType, Map<String, Int>>>(emptyMap())
    /** How often each category was used in the last 90 days, by entry type. */
    val uses: StateFlow<Map<EntryType, Map<String, Int>>> = _uses.asStateFlow()

    private val _form = MutableStateFlow<EntryForm?>(null)
    /** Null until the default account has been looked up. */
    val form: StateFlow<EntryForm?> = _form.asStateFlow()

    /** Set when the date is before the account's opening date (spec 10.1). */
    val openingClash: StateFlow<OpeningDates.Clash?> =
        combine(_form, accounts) { f, list -> f?.let { openingClash(it, list) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Saved twice? (spec 15.5): the line, when this new entry repeats one already there. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val savedTwice: StateFlow<String?> =
        _form.map { f -> f?.let { com.darsh.expensetracker.feature.transactions.domain.SavedTwice.keyOf(it, editing = false) } }
            .distinctUntilChanged()
            .mapLatest { key ->
                if (key == null) return@mapLatest null
                val earlier = entries.sameAs(key).map { r ->
                    com.darsh.expensetracker.feature.transactions.domain.SavedTwice.Earlier(
                        r.id, r.amountPaise, r.subcategoryName ?: r.categoryName,
                        r.time?.let { t -> runCatching { com.darsh.expensetracker.core.common.ClockStyle.time(LocalTime.parse(t)) }.getOrNull() },
                    )
                }
                com.darsh.expensetracker.feature.transactions.domain.SavedTwice.line(earlier, java.time.LocalDate.parse(key.date), java.time.LocalDate.now())
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun useOpeningDate() {
        val c = openingClash.value ?: return
        update { it.copy(date = c.firstCountingDay.toString()) }
    }

    fun countFromEntryDate() = viewModelScope.launch {
        val c = openingClash.value ?: return@launch
        entries.moveOpeningDate(c.accounts.map { it.id }, c.entryDate.toString())
    }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Opens the card for [type]. Opening it again keeps what is already typed (spec 9.1: one card, not two). */
    fun start(type: EntryType) {
        val current = _form.value
        if (current != null) {
            if (!QuickAdd.asksToDiscard(current) && current.type != type) _form.value = current.withType(type)
            return
        }
        viewModelScope.launch {
            _uses.value = QuickAdd.types.associateWith { entries.categoryUse(it) }
            defaultAccount.ensureStarter()
            val account = defaultAccount.pick(entries.observeAccounts().first())
            _form.value = QuickAdd.blank(type, account, EntryViewModel.today()).copy(time = LocalTime.now().format(EntryViewModel.TIME))
        }
    }

    /**
     * A widget button whose template has no amount (spec 12.4): the card opens filled from it, dated now,
     * with the amount box ready. An archived account or category is left empty to pick again.
     */
    fun startFromTemplate(id: String) = viewModelScope.launch {
        _uses.value = QuickAdd.types.associateWith { entries.categoryUse(it) }
        val t = templates.get(id) ?: return@launch
        val liveAccounts = entries.observeAccounts().first().map { it.id }.toSet()
        val liveCategories = categoryRepo.observe().first().filter { !it.isArchived }.map { it.id }.toSet()
        _form.value = com.darsh.expensetracker.feature.transactions.domain.Templates.fill(
            t.draft, EntryViewModel.today(), LocalTime.now().format(EntryViewModel.TIME), liveAccounts, liveCategories,
        )
        templates.countUse(id)
    }

    private val _line = MutableStateFlow("")
    /** What's typed in "Type it" (spec 15.2). */
    val line: StateFlow<String> = _line.asStateFlow()
    /** The form as it was before the first letter of the line, so each change of the line starts from it again. */
    private var beforeLine: EntryForm? = null

    /** One line, such as "120 chai cash", fills in the card live (spec 15.2). Nothing is saved until Save. */
    fun typeLine(text: String) {
        val base = beforeLine ?: _form.value ?: return
        if (beforeLine == null) beforeLine = base
        _line.value = text
        if (text.isBlank()) { _form.value = base; beforeLine = null; return }
        val read = com.darsh.expensetracker.feature.transactions.domain.OneLine.read(
            text, categories.value, accounts.value.filter { !it.isArchived }.map { it.id to it.name },
        )
        _form.value = com.darsh.expensetracker.feature.transactions.domain.OneLine.apply(base, read)
        _message.value = null
    }

    fun update(change: (EntryForm) -> EntryForm) {
        _form.value = _form.value?.let(change)
        _message.value = null
    }

    fun clearMessage() { _message.value = null }

    /** "+ New account" (spec 9.8): the new account is picked. Hands back an error to show, or null. */
    fun addAccount(name: String, type: DefaultAccount.Type, openingText: String, onDone: (String?) -> Unit) = viewModelScope.launch {
        val opening = if (openingText.isBlank()) 0L else Money.parse(openingText.trim())
        if (opening == null) { onDone("Check the opening balance."); return@launch }
        when (val r = defaultAccount.add(name, type, opening)) {
            is DefaultAccount.Added.Invalid -> onDone(r.message)
            is DefaultAccount.Added.Ok -> { update { it.copy(accountId = r.id) }; onDone(null) }
        }
    }

    /** A new category from inside quick add (D-42). On success it is picked. */
    fun addCategory(name: String, icon: String, color: String, onDone: (String?) -> Unit) = viewModelScope.launch {
        val kind = _form.value?.type?.categoryKind ?: return@launch
        categoryRepo.create(name, kind, null, icon, color)
            .onSuccess { id -> update { it.withCategory(id) }; onDone(null) }
            .onFailure { onDone(it.message) }
    }

    /** Saves, then hands back the line to show, such as "Added ₹250 to Food". */
    fun save(onSaved: (String) -> Unit) = viewModelScope.launch {
        val f = _form.value ?: return@launch
        if (!QuickAdd.canSave(f)) return@launch
        entries.save(null, f)
            .onSuccess { saved ->
                // It glows the next time you look at a list it's in (spec 12.10).
                com.darsh.expensetracker.core.designsystem.SavedGlow.mark(saved.id, f.date, com.darsh.expensetracker.core.designsystem.SavedGlow.LONG_MS)
                val name = categories.value.firstOrNull { it.id == f.categoryId }?.name
                onSaved(QuickAdd.savedText(com.darsh.expensetracker.core.common.AmountSum.paise(f.amountText) ?: 0, name))
            }
            .onFailure { _message.value = it.message }
    }
}
