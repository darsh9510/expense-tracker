package com.darsh.expensetracker.feature.transactions.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.transactions.data.BulkEditor
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.StatementImporter
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.StatementBank
import com.darsh.expensetracker.feature.transactions.domain.StatementChoice
import com.darsh.expensetracker.feature.transactions.domain.StatementColumns
import com.darsh.expensetracker.feature.transactions.domain.StatementLayout
import com.darsh.expensetracker.feature.transactions.domain.StatementLine
import com.darsh.expensetracker.feature.transactions.domain.StatementMemory
import com.darsh.expensetracker.feature.transactions.domain.StatementRead
import com.darsh.expensetracker.feature.transactions.domain.StatementRow
import com.darsh.expensetracker.feature.transactions.domain.StatementRows
import com.darsh.expensetracker.feature.transactions.domain.StatementTable
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The steps of Add from a statement (spec 16.1). */
enum class StatementStep { PICK, BANK_ACCOUNT, PASSWORD, READING, COLUMNS, VALUES, LIST, ADDING, DONE }

/** Where the file comes from (spec 16.3): a bank built in, one of the user's saved formats, or any file. */
sealed interface StatementSource {
    data class Bank(val bank: StatementBank) : StatementSource
    data class Format(val key: String, val name: String) : StatementSource
    data object Any : StatementSource
}

/** A change made to one row in its sheet: only for this row. */
data class StatementRowEdit(val choice: StatementChoice? = null, val accountId: String? = null, val note: String? = null)

data class StatementState(
    val step: StatementStep = StatementStep.PICK,
    val source: StatementSource = StatementSource.Any,
    val fileName: String = "",
    /** The file didn't match the bank or format picked; it can still be matched by hand. */
    val mismatch: Boolean = false,
    /** Saving the matching as the user's own format, with this name (spec 16.3); null means not saving. */
    val saveAs: String? = null,
    /** The line under the button on the first page: why a file couldn't be read. */
    val message: String? = null,
    val table: StatementTable? = null,
    val memory: StatementMemory = StatementMemory(StatementLayout()),
    val lines: List<StatementLine> = emptyList(),
    /** The rows as they will be added, with "already in the app" marked. */
    val rows: List<StatementRow> = emptyList(),
    val ticked: Set<Int> = emptySet(),
    val edits: Map<Int, StatementRowEdit> = emptyMap(),
    /** The entries just added, for Undo. */
    val added: List<String> = emptyList(),
    val undone: Boolean = false,
    val error: String? = null,
) {
    fun row(index: Int): StatementRow? = rows.firstOrNull { it.line.index == index }
    val tickedRows: List<StatementRow> get() = rows.filter { it.line.index in ticked }
    /** Add is on when something is ticked and every ticked row has what it needs. */
    val canAdd: Boolean get() = tickedRows.isNotEmpty() && tickedRows.all { it.ready }
    val needCategory: Int get() = tickedRows.count { !it.ready && it.line.readable && it.choice == null }
    val skippedCount: Int get() = rows.count { it.skipped }
    val skippedNames: List<String> get() = rows.filter { it.skipped }.map { it.line.category }.filter { it.isNotBlank() }.distinct()
}

@HiltViewModel
class StatementViewModel @Inject constructor(
    private val importer: StatementImporter,
    private val bulk: BulkEditor,
    private val categoryRepo: CategoryRepository,
    private val entryRepo: EntryRepository,
) : ViewModel() {
    /** Accounts that aren't archived, read when a file is matched. */
    private var liveAccounts: Set<String> = emptySet()

    private val _state = MutableStateFlow(StatementState())
    val state: StateFlow<StatementState> = _state.asStateFlow()

    val categories: StateFlow<List<CategoryItem>> = categoryRepo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val accounts: StateFlow<List<AccountWithBalance>> = entryRepo.observeAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val memories: StateFlow<Map<String, StatementMemory>> = importer.observeMemories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The file being opened, kept while its password is asked for. Never the password itself. */
    private var pendingUri: Uri? = null

    /** Back to the first page, for a new file. */
    fun reset() { pendingUri = null; _state.value = StatementState() }

    /** The account a bank's statements belong to, or null (spec 16.3). */
    fun bankAccount(bank: StatementBank): String? =
        memories.value[StatementRows.bankKey(bank)]?.oneAccount?.takeIf { id -> accounts.value.any { it.id == id } }

    /** Picked a bank, format or Another file: remembered until the file comes back from the picker. */
    fun begin(source: StatementSource) = _state.update { StatementState(source = source) }

    /** A bank without an account yet: ask which account first. */
    fun askBankAccount(bank: StatementBank) = _state.update { StatementState(step = StatementStep.BANK_ACCOUNT, source = StatementSource.Bank(bank)) }

    fun setBankAccount(bank: StatementBank, accountId: String) {
        viewModelScope.launch { importer.change { it[StatementRows.bankKey(bank)] = StatementMemory(StatementLayout(), oneAccount = accountId) } }
        _state.update { it.copy(step = StatementStep.PICK) }
    }

    fun renameFormat(key: String, name: String) = viewModelScope.launch {
        importer.change { all -> all[key]?.let { all[key] = it.copy(name = name.trim().ifEmpty { null }) } }
    }

    fun deleteFormat(key: String) = viewModelScope.launch { importer.change { it.remove(key) } }

    fun open(uri: Uri, password: String? = null) {
        pendingUri = uri
        val source = _state.value.source
        _state.value = StatementState(step = StatementStep.READING, source = source, fileName = importer.name(uri))
        viewModelScope.launch {
            when (val r = importer.read(uri, password)) {
                is StatementRead.Unsupported -> _state.value = StatementState(source = source, message = "This is ${r.kind}. Download the Excel or CSV statement instead, then pick it here.")
                StatementRead.Unreadable -> _state.value = StatementState(source = source, message = "This file couldn't be read. It needs a date column and an amount column.")
                StatementRead.Locked -> _state.update { it.copy(step = StatementStep.PASSWORD) }
                StatementRead.WrongPassword -> _state.update { it.copy(step = StatementStep.PASSWORD, message = "That password didn't open the file.") }
                is StatementRead.Read -> { pendingUri = null; fromSource(source, r.table) }
            }
        }
    }

    /** The password for a locked file (SBI). Used once to open it, never saved. */
    fun unlock(password: String) { pendingUri?.let { open(it, password) } }

    private suspend fun fromSource(source: StatementSource, table: StatementTable) {
        when (source) {
            is StatementSource.Bank -> {
                val layout = source.bank.layout(table)
                if (layout == null) { mismatch(table, "This doesn't look like a ${source.bank.label} statement."); return }
                val saved = importer.memories()
                val account = saved[StatementRows.bankKey(source.bank)]?.oneAccount
                val categories = saved[StatementRows.memoryKey(table.header)]?.categories.orEmpty()
                _state.update { it.copy(table = table, memory = StatementMemory(layout, oneAccount = account, categories = categories)) }
                toValues(skipIfMatched = true)
            }
            is StatementSource.Format ->
                if (StatementRows.memoryKey(table.header) != source.key) mismatch(table, "This file's columns aren't the same as ${source.name}.")
                else loaded(table)
            StatementSource.Any -> loaded(table)
        }
    }

    private fun mismatch(table: StatementTable, line: String) =
        _state.update { it.copy(step = StatementStep.PICK, table = table, mismatch = true, message = line) }

    /** "Match the columns myself" after a file didn't match its bank or format. */
    fun matchMyself() = _state.update { s ->
        val t = s.table ?: return@update s
        s.copy(step = StatementStep.COLUMNS, source = StatementSource.Any, mismatch = false, message = null, memory = StatementMemory(StatementColumns.guess(t)))
    }

    /** Save as a format (spec 16.3): on with a name, or off with null. */
    fun setSaveAs(name: String?) = _state.update { it.copy(saveAs = name) }

    private suspend fun loaded(table: StatementTable) {
        val saved = importer.memories()[StatementRows.memoryKey(table.header)]
        val layout = saved?.layout?.takeIf { it.complete && fits(table, it) } ?: StatementColumns.guess(table)
        val memory = saved?.copy(layout = layout) ?: StatementMemory(layout)
        _state.update { it.copy(table = table, memory = memory) }
        if (saved != null && saved.layout == layout) toValues(skipIfMatched = true) else _state.update { it.copy(step = StatementStep.COLUMNS) }
    }

    /** Every column the layout names is still in the file. */
    private fun fits(t: StatementTable, l: StatementLayout) =
        listOf(l.date, l.amount, l.debit, l.credit, l.flag, l.description, l.extra, l.account, l.category).all { it.isEmpty() || it in t.header }

    // ---- Columns ----

    fun setLayout(layout: StatementLayout) = _state.update { it.copy(memory = it.memory.copy(layout = layout)) }

    /** The first rows read with the current columns, for the preview. */
    fun preview(s: StatementState, count: Int = 3): List<StatementLine> =
        s.table?.let { StatementRows.lines(StatementTable(it.header, it.rows.take(40)), s.memory.layout).take(count) }.orEmpty()

    fun columnsDone() {
        if (!_state.value.memory.layout.complete) return
        viewModelScope.launch { toValues(skipIfMatched = false) }
    }

    // ---- Values ----

    private suspend fun toValues(skipIfMatched: Boolean) {
        val s = _state.value
        val table = s.table ?: return
        val lines = withContext(Dispatchers.Default) { StatementRows.lines(table, s.memory.layout) }
        if (lines.isEmpty()) {
            _state.value = StatementState(source = s.source, message = "No payments were found in this file. It needs a date and an amount on each row.")
            return
        }
        val cats = categoryRepo.observe().first()
        liveAccounts = entryRepo.observeAccounts().first().map { it.id }.toSet()
        val names = StatementRows.categories(lines).map { it.first }
        val auto = StatementRows.autoMatch(names, cats.filter { !it.isArchived }.map { it.id to it.name })
        val memory = s.memory.copy(categories = auto + s.memory.categories)
        _state.update { it.copy(lines = lines, memory = memory) }
        if (skipIfMatched && valuesComplete(_state.value)) valuesDone()
        else _state.update { it.copy(step = StatementStep.VALUES) }
    }

    /** Every bank has an account (or one account for the file), and every category name has a choice. */
    private fun valuesComplete(s: StatementState): Boolean {
        val live = liveAccounts
        val banksOk = if (s.memory.layout.account.isNotEmpty())
            StatementRows.banks(s.lines).all { s.memory.banks[StatementColumns.key(it)] in live }
        else s.memory.oneAccount in live
        val catsOk = s.memory.layout.category.isEmpty() ||
            StatementRows.categories(s.lines).all { (n, _) -> s.memory.categories[StatementColumns.key(n)] != null }
        return banksOk && catsOk
    }

    fun setBank(bank: String, accountId: String) =
        _state.update { it.copy(memory = it.memory.copy(banks = it.memory.banks + (StatementColumns.key(bank) to accountId))) }

    fun setOneAccount(accountId: String) = _state.update { it.copy(memory = it.memory.copy(oneAccount = accountId)) }

    /** A file category's choice; null means "Pick for each row". */
    fun setCategory(name: String, choice: StatementChoice?) = _state.update {
        val k = StatementColumns.key(name)
        it.copy(memory = it.memory.copy(categories = if (choice == null) it.memory.categories - k else it.memory.categories + (k to choice)))
    }

    fun canFinishValues(s: StatementState): Boolean {
        val live = liveAccounts + accounts.value.map { it.id }
        return if (s.memory.layout.account.isNotEmpty()) StatementRows.banks(s.lines).all { s.memory.banks[StatementColumns.key(it)] in live }
        else s.memory.oneAccount in live
    }

    fun valuesDone() {
        val s = _state.value
        val table = s.table ?: return
        if (!canFinishValues(s)) { _state.update { it.copy(step = StatementStep.VALUES) }; return }
        val name = s.saveAs?.trim()?.takeIf { it.isNotEmpty() }
        val memory = if (name != null) s.memory.copy(name = name) else s.memory
        _state.update { it.copy(memory = memory) }
        viewModelScope.launch {
            // A bank's choices are kept for its columns too, so its category matching comes back next time.
            importer.remember(table.header, memory)
            rebuild(firstTime = true)
            _state.update { it.copy(step = StatementStep.LIST) }
        }
    }

    /** "Change matching": back to the columns page. */
    fun changeMatching() = _state.update { it.copy(step = StatementStep.COLUMNS) }

    // ---- The list ----

    private suspend fun rebuild(firstTime: Boolean) {
        val s = _state.value
        val cats = categoryRepo.observe().first().associateBy { it.id }
        val liveAccounts = entryRepo.observeAccounts().first().map { it.id }.toSet()
        val rows = withContext(Dispatchers.Default) {
            val resolved = StatementRows.resolve(s.lines, s.memory) { id -> cats[id]?.takeIf { !it.isArchived }?.let { it.kind == CategoryKind.INCOME } }
                .map { r -> r.copy(accountId = r.accountId?.takeIf { it in liveAccounts }) }
                .map { r -> applyEdit(r, s.edits[r.line.index]) }
            val dates = s.lines.map { it.date }
            val existing = importer.existing(dates.min(), dates.max())
            StatementRows.markAlready(resolved, existing)
                .sortedWith(compareByDescending<StatementRow> { it.line.date }.thenBy { it.line.index })
        }
        _state.update { st ->
            st.copy(
                rows = rows,
                ticked = if (firstTime) rows.filter { it.ready && !it.already }.map { it.line.index }.toSet()
                else st.ticked.filter { i -> rows.any { it.line.index == i && !it.skipped && it.line.readable } }.toSet(),
            )
        }
    }

    private fun applyEdit(r: StatementRow, e: StatementRowEdit?): StatementRow {
        if (e == null) return r
        val line = e.note?.let { n -> r.line.copy(description = n, extra = "") } ?: r.line
        return r.copy(line = line, choice = e.choice ?: r.choice, accountId = e.accountId ?: r.accountId)
    }

    fun toggle(index: Int) = _state.update { s ->
        val r = s.row(index) ?: return@update s
        if (!r.line.readable || r.skipped) return@update s
        s.copy(ticked = if (index in s.ticked) s.ticked - index else s.ticked + index)
    }

    /** Tick all or untick all of [indices] (the month shown). Rows already in the app are ticked only by hand. */
    fun tickAll(indices: List<Int>, on: Boolean) = _state.update { s ->
        val can = indices.filter { i -> s.row(i)?.let { it.line.readable && !it.skipped && !it.already } == true }
        s.copy(ticked = if (on) s.ticked + can else s.ticked - indices.toSet())
    }

    /** One row's own category, account or note. */
    fun editRow(index: Int, edit: StatementRowEdit) {
        _state.update { s -> s.copy(edits = s.edits + (index to edit), ticked = s.ticked + index) }
        viewModelScope.launch { rebuild(firstTime = false) }
    }

    /** "Set category" for every ticked row that is money the same way as [kind]. */
    fun setCategoryForTicked(choice: StatementChoice, kind: CategoryKind?) {
        _state.update { s ->
            val edits = s.edits.toMutableMap()
            s.tickedRows.filter { kind == null || it.line.moneyIn == (kind == CategoryKind.INCOME) }
                .forEach { r -> edits[r.line.index] = (edits[r.line.index] ?: StatementRowEdit()).copy(choice = choice) }
            s.copy(edits = edits)
        }
        viewModelScope.launch { rebuild(firstTime = false) }
    }

    fun add() {
        val s = _state.value
        if (!s.canAdd) return
        _state.update { it.copy(step = StatementStep.ADDING, error = null) }
        viewModelScope.launch {
            importer.add(s.tickedRows).fold(
                onSuccess = { ids -> _state.update { it.copy(step = StatementStep.DONE, added = ids) } },
                onFailure = { e -> _state.update { it.copy(step = StatementStep.LIST, error = "Nothing was added: ${e.message ?: "something went wrong"}.") } },
            )
        }
    }

    /** Undo: every entry just added goes to Trash. */
    fun undo() {
        val ids = _state.value.added
        if (ids.isEmpty()) return
        viewModelScope.launch {
            bulk.moveToTrash(ids)
            _state.update { it.copy(undone = true) }
        }
    }
}
