package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.feature.transactions.domain.AddAgain
import com.darsh.expensetracker.feature.transactions.domain.AddAnother

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.OpeningDates
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.accounts.DefaultAccount
import com.darsh.expensetracker.core.database.accounts.openingClash
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.splits.data.EventRepository
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.domain.EventItem
import com.darsh.expensetracker.feature.splits.domain.Events
import com.darsh.expensetracker.feature.splits.data.PersonForm
import com.darsh.expensetracker.feature.splits.domain.PersonItem
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.SavedEntry
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.data.TemplateRepository
import com.darsh.expensetracker.feature.transactions.data.RecurringRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.TemplateItem
import com.darsh.expensetracker.feature.transactions.domain.Templates
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.TagItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** The add / edit entry screen (spec 2.4). */
@HiltViewModel
class EntryViewModel @Inject constructor(
    private val entries: EntryRepository,
    private val categoryRepo: CategoryRepository,
    tags: TagRepository,
    private val templateRepo: TemplateRepository,
    private val recurringRepo: RecurringRepository,
    private val peopleRepo: PeopleRepository,
    private val eventRepo: EventRepository,
    private val defaultAccount: DefaultAccount,
    private val settings: SettingsStore,
) : ViewModel() {

    /** How often each category was used lately, by entry type: the category grid shows the most used first (spec 9.8). */
    private val _categoryUse = MutableStateFlow<Map<EntryType, Map<String, Int>>>(emptyMap())
    val categoryUse: StateFlow<Map<EntryType, Map<String, Int>>> = _categoryUse.asStateFlow()

    /** "More options" was open last time (spec 9.8). */
    val moreOpen: StateFlow<Boolean> =
        settings.observeBoolean(SettingsStore.Key.EntryMoreOpen).stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setMoreOpen(open: Boolean) = viewModelScope.launch { settings.set(SettingsStore.Key.EntryMoreOpen, open.toString()) }

    /**
     * "+ New account" inside an entry (spec 9.8). On success the new account is picked: as To for a transfer
     * when [asTo], otherwise as the entry's account. Hands back an error to show, or null.
     */
    fun addAccount(name: String, type: DefaultAccount.Type, openingText: String, asTo: Boolean, onDone: (String?) -> Unit) = viewModelScope.launch {
        val opening = if (openingText.isBlank()) 0L else Money.parse(openingText.trim())
        if (opening == null) { onDone("Check the opening balance."); return@launch }
        when (val r = defaultAccount.add(name, type, opening)) {
            is DefaultAccount.Added.Invalid -> onDone(r.message)
            is DefaultAccount.Added.Ok -> {
                update { if (asTo) it.copy(toAccountId = r.id) else it.copy(accountId = r.id) }
                onDone(null)
            }
        }
    }

    /**
     * A new category (or a subcategory of [parentId]) from inside the entry (D-42). On success it is picked.
     * Hands back an error to show, or null.
     */
    fun addCategory(name: String, icon: String, color: String, parentId: String?, onDone: (String?) -> Unit) = viewModelScope.launch {
        val kind = _form.value.type.categoryKind ?: return@launch onDone("This kind of entry has no category.")
        categoryRepo.create(name, kind, parentId, icon, color)
            .onSuccess { id ->
                update { if (parentId == null) it.withCategory(id) else it.copy(categoryId = parentId, subcategoryId = id) }
                onDone(null)
            }
            .onFailure { onDone(it.message) }
    }

    /** Events a split bill can belong to (spec 3.5). */
    val events: StateFlow<List<EventItem>> =
        eventRepo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())


    /** Set when the form was opened from a "Remind me" notification: saving links the entry to its rule (spec 2.7). */
    private var fromRuleId: String? = null

    val categories: StateFlow<List<CategoryItem>> =
        categoryRepo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val accounts: StateFlow<List<AccountWithBalance>> =
        entries.observeAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val allTags: StateFlow<List<TagItem>> =
        tags.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Everyone, archived included (an old split may name someone archived since), for the split (spec 3.3). */
    val people: StateFlow<List<PersonItem>> =
        peopleRepo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Quick templates, most used first (spec 2.8). */
    val templates: StateFlow<List<TemplateItem>> =
        templateRepo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _form = MutableStateFlow(EntryForm(date = today()))
    val form: StateFlow<EntryForm> = _form.asStateFlow()

    /** Set when the date is before the opening date of an account this entry uses (spec 10.1). */
    val openingClash: StateFlow<OpeningDates.Clash?> =
        combine(_form, accounts) { f, list -> openingClash(f, list) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Use 5 Dec": moves this entry to the first day it counts on (spec 10.1). */
    fun useOpeningDate() {
        val c = openingClash.value ?: return
        update { it.copy(date = c.firstCountingDay.toString()) }
    }

    /** "Count it from 1 Dec": moves the account's opening date back to this entry's date (spec 10.1). */
    fun countFromEntryDate() = viewModelScope.launch {
        val c = openingClash.value ?: return@launch
        entries.moveOpeningDate(c.accounts.map { it.id }, c.entryDate.toString())
    }

    /** The form as it was opened, to tell whether there are unsaved changes. */
    private var opened: EntryForm = _form.value

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _loadedId = MutableStateFlow<String?>(LOADING)
    /** Which entry the form holds: null for a new one. Screens wait for this before showing the form. */
    val loadedId: StateFlow<String?> = _loadedId.asStateFlow()

    /**
     * Saved twice? (spec 15.5): the line for a new entry that repeats one already there, and that entry's id when
     * there's just one (tapping the line opens it). Null when nothing matches.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val savedTwice: StateFlow<Pair<String, String?>?> =
        combine(_form, _loadedId) { f, loaded -> com.darsh.expensetracker.feature.transactions.domain.SavedTwice.keyOf(f, editing = loaded != null) }
            .distinctUntilChanged()
            .mapLatest { key ->
                if (key == null) return@mapLatest null
                val rows = entries.sameAs(key)
                val earlier = rows.map { r ->
                    com.darsh.expensetracker.feature.transactions.domain.SavedTwice.Earlier(
                        r.id, r.amountPaise, r.subcategoryName ?: r.categoryName,
                        r.time?.let { t -> runCatching { com.darsh.expensetracker.core.common.ClockStyle.time(LocalTime.parse(t)) }.getOrNull() },
                    )
                }
                com.darsh.expensetracker.feature.transactions.domain.SavedTwice.line(earlier, java.time.LocalDate.parse(key.date), java.time.LocalDate.now())
                    ?.let { it to rows.singleOrNull()?.id }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)


    val hasChanges: Boolean get() = _form.value != opened

    private val _recentExpenses = MutableStateFlow<List<TransactionEntity>>(emptyList())
    /** Expenses a refund can be linked to (spec 2.6). */
    val recentExpenses: StateFlow<List<TransactionEntity>> = _recentExpenses.asStateFlow()

    /** For an expense being edited: (refunded so far, expense amount), to show "Refunded ₹499 of ₹1,999". */
    private val _refundInfo = MutableStateFlow<Pair<Long, Long>?>(null)
    val refundInfo: StateFlow<Pair<Long, Long>?> = _refundInfo.asStateFlow()

    /** Opens a new entry ([id] null) or an existing one. [refundOf] starts a refund of that expense. */
    fun start(
        id: String?,
        refundOf: String? = null,
        fromRule: Pair<String, String>? = null,
        payCard: Pair<String, Long>? = null,
        prefill: com.darsh.expensetracker.feature.transactions.domain.EntryPrefill? = null,
        /** A widget button whose template needs details (spec 12.4): the new entry is filled from it. */
        fromTemplate: String? = null,
        /** Add again (spec 12.7): the new entry is filled from this one, dated now. */
        copyOf: String? = null,
        /** Send back (spec 21.2): a transfer the other way round for what is left of this one. */
        sendBack: String? = null,
    ) {
        fromRuleId = null
        _message.value = null
        _addedLine.value = null
        addedCount = 0
        _loadedId.value = LOADING
        _refundInfo.value = null
        _sendBackLeft.value = null
        viewModelScope.launch {
            _recentExpenses.value = entries.recentExpenses()
            _categoryUse.value = listOf(EntryType.EXPENSE, EntryType.INCOME).associateWith { entries.categoryUse(it) }
            val f = if (id == null) {
                // Opening Add entry means a fresh install's first question is answered: the Cash account can be made (spec 9.8).
                defaultAccount.ensureStarter()
                val active = entries.observeAccounts().first()
                val blank = EntryForm(date = today(), time = LocalTime.now().format(TIME), accountId = defaultAccount.pick(active))
                val rule = fromRule?.let { (ruleId, _) -> recurringRepo.get(ruleId) }
                when {
                    rule != null -> recurringRepo.formFor(rule, fromRule!!.second).also { fromRuleId = rule.id }
                    fromTemplate != null -> templateRepo.get(fromTemplate)?.let { formFrom(it, blank.date, blank.time) } ?: blank
                    copyOf != null -> entries.load(copyOf)?.let { original ->
                        AddAgain.form(
                            original, blank.date, blank.time,
                            liveAccountIds = active.map { it.id }.toSet(),
                            liveCategoryIds = categoryRepo.observe().first().filter { !it.isArchived }.map { it.id }.toSet(),
                            activeEventIds = eventRepo.observeAll().first().filter { !it.isArchived }.map { it.id }.toSet(),
                        )
                    } ?: blank
                    refundOf != null -> refundFormFor(blank, refundOf)
                    sendBack != null -> sendBackForm(blank, sendBack, active)
                    payCard != null -> payCardForm(blank, payCard.first, payCard.second, active)
                    prefill != null -> blank.withType(prefill.type).copy(
                        amountText = if (prefill.amountPaise > 0) EntryForm.amountText(prefill.amountPaise) else "",
                        accountId = prefill.accountId?.takeIf { a -> active.any { it.id == a } } ?: blank.accountId,
                        categoryId = prefill.categoryId, subcategoryId = prefill.subcategoryId,
                        note = prefill.note, date = prefill.date,
                        split = prefill.eventId?.let { SplitForm(eventId = it) },
                    )
                    else -> blank
                }
            } else {
                entries.load(id) ?: EntryForm(date = today())
            }
            if (id != null && f.type == EntryType.EXPENSE) {
                entries.get(id)?.let { _refundInfo.value = entries.refundedSoFar(id) to it.amountPaise }
            }
            _sendBackLeft.value = f.refundOfId?.takeIf { f.type == EntryType.TRANSFER }?.let { entries.leftToSendBack(it, exceptReturnId = id) }
            opened = f
            _form.value = f
            _loadedId.value = id
        }
    }

    /** Paying a card's bill (spec 4.3): a transfer into the card, from your last-used account that isn't a card. */
    private fun payCardForm(base: EntryForm, cardId: String, paise: Long, active: List<com.darsh.expensetracker.core.database.dao.AccountWithBalance>): EntryForm {
        val from = base.accountId?.takeIf { id -> active.any { it.id == id && it.type != "CREDIT_CARD" } }
            ?: active.firstOrNull { it.type != "CREDIT_CARD" }?.id
        return base.withType(EntryType.TRANSFER).copy(
            accountId = from, toAccountId = cardId, amountText = EntryForm.amountText(paise), note = "Card bill",
        )
    }

    private val _sendBackLeft = MutableStateFlow<Long?>(null)
    /** While the form sends a transfer back: how much of it is left, without this entry (spec 21.2). */
    val sendBackLeft: StateFlow<Long?> = _sendBackLeft.asStateFlow()

    /** Sending transfer [id] back (spec 21.2): its accounts swapped and what is left. An archived account is left to pick again. */
    private suspend fun sendBackForm(base: EntryForm, id: String, active: List<AccountWithBalance>): EntryForm {
        val t = entries.load(id)?.takeIf { it.type == EntryType.TRANSFER } ?: return base.withType(EntryType.TRANSFER)
        val live = active.map { it.id }.toSet()
        val left = entries.leftToSendBack(id) ?: 0
        return base.withType(EntryType.TRANSFER).copy(
            accountId = t.toAccountId?.takeIf { it in live }, toAccountId = t.accountId?.takeIf { it in live },
            amountText = if (left > 0) EntryForm.amountText(left) else "", refundOfId = id,
        )
    }

    /** A refund of [expenseId]: the amount starts at what is left to refund, and it can be lowered (spec 2.6). */
    private suspend fun refundFormFor(base: EntryForm, expenseId: String): EntryForm {
        val e = entries.get(expenseId) ?: return base.withType(EntryType.REFUND)
        if (_recentExpenses.value.none { it.id == e.id }) _recentExpenses.value = listOf(e) + _recentExpenses.value
        val left = e.amountPaise - entries.refundedSoFar(expenseId)
        return base.withType(EntryType.REFUND).copy(refundOfId = e.id, amountText = EntryForm.amountText(left.coerceAtLeast(0)))
    }

    /** Links the refund being written to an expense, or to none (cashback). */
    fun pickRefundOf(expenseId: String?) = viewModelScope.launch {
        val f = _form.value
        _form.value = if (expenseId == null) f.copy(refundOfId = null)
        else if (f.amountText.isBlank()) refundFormFor(f, expenseId).copy(note = f.note, tags = f.tags, date = f.date, time = f.time)
        else f.copy(refundOfId = expenseId)
    }

    fun update(change: (EntryForm) -> EntryForm) {
        _form.value = change(_form.value)
        _message.value = null
    }

    /** Turning the split on during an event's dates picks that event (spec 3.5). */
    fun updateSplit(split: SplitForm?) = update { f ->
        val suggested = if (f.split == null && split != null && split.eventId == null) Events.suggestFor(f.date, events.value)?.id else null
        f.copy(split = suggested?.let { split?.copy(eventId = it) } ?: split)
    }

    /** "New person" from the split: adds them and hands back their id (spec 3.1). */
    fun addPerson(name: String, added: (String) -> Unit) = viewModelScope.launch {
        peopleRepo.save(PersonForm(name)).onSuccess(added).onFailure { _message.value = it.message }
    }

    /** Saves. Calls [onSaved] with what changed (for Undo) only when the form was valid. */
    /** The "Can't save yet" pop-up was closed. */
    fun clearMessage() { _message.value = null }

    private val _addedLine = MutableStateFlow<String?>(null)
    /** "Saved Lunch ₹220 · 3 added" after Save and add another (spec 12.8): a line on the form, not a pop-up. */
    val addedLine: StateFlow<String?> = _addedLine.asStateFlow()
    private var addedCount = 0

    /**
     * Save and add another (spec 12.8): saves a new entry, then clears the form for the next one, keeping the type,
     * date and account. With details missing it says "Can't save yet" like Save, and nothing is cleared.
     */
    fun saveAndAddAnother(onSaved: (SavedEntry) -> Unit) = viewModelScope.launch {
        val f = _form.value
        entries.save(null, f, recurringRuleId = fromRuleId)
            .onSuccess { saved ->
                addedCount++
                val name = AddAnother.name(f, categories.value.associate { it.id to it.name })
                _addedLine.value = AddAnother.line(name, com.darsh.expensetracker.core.common.AmountSum.paise(f.amountText) ?: 0, addedCount)
                val next = AddAnother.next(f, LocalTime.now().format(TIME))
                fromRuleId = null
                opened = next
                _form.value = next
                onSaved(saved)
            }
            .onFailure { _message.value = it.message }
    }

    fun save(id: String?, onSaved: (SavedEntry) -> Unit) = viewModelScope.launch {
        entries.save(id, _form.value, recurringRuleId = if (id == null) fromRuleId else null)
            .onSuccess { opened = _form.value; onSaved(it) }
            .onFailure { _message.value = it.message }
    }

    /** The form a template fills in today. An archived account or category is left empty to pick again. */
    private suspend fun formFrom(t: TemplateItem, date: String, time: String?): EntryForm {
        val liveAccounts = entries.observeAccounts().first().map { it.id }.toSet()
        val liveCategories = categoryRepo.observe().first().filter { !it.isArchived }.map { it.id }.toSet()
        return Templates.fill(t.draft, date, time, liveAccounts, liveCategories)
    }

    /** Tap on a template: fills the form, keeping the date and time already chosen. */
    fun useTemplate(t: TemplateItem) = viewModelScope.launch {
        val f = _form.value
        _form.value = formFrom(t, f.date, f.time)
        _message.value = null
        templateRepo.countUse(t.id)
    }

    /**
     * Long press on a template: saves it straight away for today (spec 2.8).
     * If something is missing (no amount, or an archived account), the form opens instead to finish it.
     */
    fun quickAdd(t: TemplateItem, onSaved: (SavedEntry) -> Unit) = viewModelScope.launch {
        val f = formFrom(t, today(), LocalTime.now().format(TIME))
        templateRepo.countUse(t.id)
        if (f.validate() is EntryForm.Result.Valid) {
            entries.save(null, f).onSuccess { opened = f; onSaved(it) }.onFailure { _form.value = f; _message.value = it.message }
        } else {
            _form.value = f
            _message.value = "\"${t.name}\" needs a few details first. Fill them in and tap Save."
        }
    }

    /** A name to suggest when saving the form as a template, such as "Metro and bus ₹40". */
    fun suggestedTemplateName(): String {
        val f = _form.value
        val cats = categories.value
        return Templates.suggestedName(
            Templates.draftOf(f), cats.firstOrNull { it.id == f.categoryId }?.name, cats.firstOrNull { it.id == f.subcategoryId }?.name,
        )
    }

    /** Saves the form as a template. [onDone] gets null when saved, or why it couldn't be. */
    // ----- A template made or changed on its own (spec 12.4) -----

    private val _templateName = MutableStateFlow("")
    /** The Name field when the form is a template. */
    val templateName: StateFlow<String> = _templateName.asStateFlow()

    fun setTemplateName(name: String) { _templateName.value = name; _message.value = null }

    /** Opens the form as a template: [id] to change one, null for a new one. Nothing is dated. */
    fun startTemplate(id: String?) {
        fromRuleId = null
        _message.value = null
        _addedLine.value = null
        addedCount = 0
        _loadedId.value = LOADING
        _refundInfo.value = null
        _sendBackLeft.value = null
        viewModelScope.launch {
            _categoryUse.value = listOf(EntryType.EXPENSE, EntryType.INCOME).associateWith { entries.categoryUse(it) }
            val t = id?.let { templateRepo.get(it) }
            val f = if (t != null) formFrom(t, today(), null)
            else EntryForm(date = today(), time = null, accountId = defaultAccount.pick(entries.observeAccounts().first()))
            _templateName.value = t?.name.orEmpty()
            opened = f
            _form.value = f
            _loadedId.value = null
        }
    }

    /** Saves only the template; no entry is added. An empty amount is typed each time. */
    fun saveTemplate(id: String?, onDone: () -> Unit) = viewModelScope.launch {
        val draft = Templates.draftOf(_form.value)
        val r = if (id == null) templateRepo.create(_templateName.value, draft).map { } else templateRepo.update(id, _templateName.value, draft)
        r.onSuccess { opened = _form.value; onDone() }.onFailure { _message.value = it.message }
    }

    fun saveAsTemplate(name: String, onDone: (String?) -> Unit) = viewModelScope.launch {
        templateRepo.create(name, Templates.draftOf(_form.value)).onSuccess { onDone(null) }.onFailure { onDone(it.message) }
    }

    /** What "Make recurring" starts from: this entry without its date, a name, and its date (spec 2.7). */
    fun recurringStart(savedEntry: Boolean): RecurringStart {
        val f = _form.value
        val cats = categories.value
        val draft = Templates.draftOf(f)
        val name = Templates.suggestedName(
            draft.copy(amountPaise = null), cats.firstOrNull { it.id == f.categoryId }?.name, cats.firstOrNull { it.id == f.subcategoryId }?.name,
        )
        return RecurringStart(draft, name, f.date, savedOn = if (savedEntry) LocalDate.parse(opened.date) else null)
    }

    fun undo(saved: SavedEntry) = viewModelScope.launch { entries.undo(saved) }

    /** Moves the entry to Trash and hands back what happened, so the bar can offer Undo (spec 2.10). */
    fun moveToTrash(id: String, onDone: (SavedEntry?) -> Unit) = viewModelScope.launch {
        onDone(entries.moveToTrash(id))
    }

    companion object {
        private const val LOADING = "loading"
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        fun today(): String = LocalDate.now().toString()
    }
}

/** A rule about to be made from an entry. [savedOn] is the saved entry's date, so the rule doesn't make it again. */
data class RecurringStart(val draft: EntryDraft, val name: String, val date: String, val savedOn: LocalDate?)

/** The opening date clash for [form], using the accounts as listed (spec 10.1). Shared with quick add. */
internal fun openingClash(form: EntryForm, accounts: List<AccountWithBalance>): OpeningDates.Clash? =
    accounts.openingClash(form.date, form.balanceAccountIds())
