package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.common.StartupTimes
import kotlinx.coroutines.flow.onEach
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import java.time.LocalDate
import com.darsh.expensetracker.core.common.HomeLayout
import com.darsh.expensetracker.core.common.HomeOptions
import com.darsh.expensetracker.core.common.HomePeriod
import com.darsh.expensetracker.core.database.SettingsStore
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The Transactions tab and Home (spec 2.13). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ListViewModel @Inject constructor(
    private val entries: EntryRepository,
    cards: com.darsh.expensetracker.core.database.CreditCardStore,
    private val settings: SettingsStore,
) : ViewModel() {

    /** What Home shows and in which order (spec 11.2). Null until read, so Home never flashes the wrong cards. */
    val homeLayout: StateFlow<HomeLayout?> = settings.observeString(SettingsStore.Key.HomeLayout).map(HomeLayout::decode)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _editingHome = MutableStateFlow(false)
    /** Home is in its live editor (spec 11.2): cards can be dragged, shown or hidden, and their fields picked. */
    val editingHome: StateFlow<Boolean> = _editingHome.asStateFlow()
    fun setEditingHome(on: Boolean) { _editingHome.value = on }

    fun saveHomeLayout(layout: HomeLayout) {
        viewModelScope.launch { settings.set(SettingsStore.Key.HomeLayout, layout.encode()) }
    }

    private fun periodEntries(pick: (HomeOptions) -> HomePeriod): StateFlow<Pair<List<EntryRow>, List<EntryRow>>> =
        homeLayout.map { (it?.options ?: HomeOptions()).let(pick) }.distinctUntilChanged().flatMapLatest { p ->
            val (from, to) = p.range(LocalDate.now())
            combine(entries.observeBetween(from, to), entries.observeRefundsBetween(from, to)) { e, r -> e to r }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<EntryRow>() to emptyList())

    /** Entries and refunds behind Home's "Spent and earned" card, for the period it is set to (spec 11.2). */
    val totalsEntries = periodEntries { it.totalsPeriod }

    /** Entries and refunds behind Home's "Where it went" card (spec 11.2). */
    val whereEntries = periodEntries { it.wherePeriod }

    private val _month = MutableStateFlow(com.darsh.expensetracker.core.common.PayMonth.now())
    /** The month the Transactions tab shows. */
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    init {
        // A new month start day (spec 18.1) renames the months: go back to the one holding today.
        viewModelScope.launch { com.darsh.expensetracker.core.common.PayMonth.day.drop(1).collect { _month.value = com.darsh.expensetracker.core.common.PayMonth.now() } }
    }

    /** The last month that can be opened: this month, or the furthest one with a planned entry (spec 21.1). */
    val lastMonth: StateFlow<YearMonth> = entries.observeLastMonth()
        .onEach { last -> if (_month.value > last) _month.value = com.darsh.expensetracker.core.common.PayMonth.now() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.darsh.expensetracker.core.common.PayMonth.now())

    val monthEntries: StateFlow<List<EntryRow>?> = _month.flatMapLatest { entries.observeMonth(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Refunds of the shown month's expenses, whenever they arrived (spec 2.6). */
    val monthRefunds: StateFlow<List<EntryRow>> = _month.flatMapLatest { entries.observeRefundsOfMonth(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val thisMonthRefunds: StateFlow<List<EntryRow>> = com.darsh.expensetracker.core.common.PayMonth.day.flatMapLatest { entries.observeRefundsOfMonth(com.darsh.expensetracker.core.common.PayMonth.now()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Home always shows the current month. */
    val thisMonth: StateFlow<List<EntryRow>> = com.darsh.expensetracker.core.common.PayMonth.day.flatMapLatest { entries.observeMonth(com.darsh.expensetracker.core.common.PayMonth.now()) }.onEach { StartupTimes.mark("Home: this month's entries") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Spent so far this month and at this time last month (spec 13.4), or null when last month had no entries.
     * Refunds come off the month of their expense, as everywhere else.
     */
    val vsLastMonth: StateFlow<Pair<Long, Long>?> = com.darsh.expensetracker.core.common.PayMonth.day.flatMapLatest {
        val today = LocalDate.now()
        val (_, to) = com.darsh.expensetracker.core.common.VsLastMonth.lastMonthRange(today)
        val last = com.darsh.expensetracker.core.common.PayMonth.now(today).minusMonths(1)
        combine(thisMonth, thisMonthRefunds, entries.observeMonth(last), entries.observeRefundsOfMonth(last)) { now, nowRefunds, before, beforeRefunds ->
            if (before.isEmpty()) return@combine null
            fun spent(rows: List<EntryRow>, refunds: List<EntryRow>, until: String): Long {
                val kept = rows.filter { it.date <= until }
                val ids = kept.map { it.id }.toSet()
                return EntryList.summary(kept, refunds.filter { it.refundOfId in ids }).spentPaise
            }
            spent(now, nowRefunds, today.toString()) to spent(before, beforeRefunds, to.toString())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * The category running furthest ahead of its usual this month (spec 13.5), or null. Uses the 3 months before
     * this one and this month so far. A category closed today stays hidden until tomorrow.
     */
    val runningAhead: StateFlow<com.darsh.expensetracker.feature.transactions.domain.RunningAhead.Ahead?> = run {
        val today = LocalDate.now()
        val from = com.darsh.expensetracker.core.common.PayMonth.start(com.darsh.expensetracker.core.common.PayMonth.now(today).minusMonths(3)).toString()
        val to = today.toString()
        combine(
            entries.observeBetween(from, to), entries.observeRefundsOfExpensesBetween(from, to), entries.observeFirstMonth(),
            settings.observeString(SettingsStore.Key.RunningAheadClosed),
        ) { rows, refunds, first, closed ->
            val closedToday = closed.split('|').takeIf { it.size == 2 && it[0] == today.toString() }?.get(1)
            com.darsh.expensetracker.feature.transactions.domain.RunningAhead.find(rows, refunds, today, first, closedToday)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }

    /** Hides the running-ahead line for [categoryId] until tomorrow (spec 13.5). */
    fun closeRunningAhead(categoryId: String) {
        viewModelScope.launch { settings.set(SettingsStore.Key.RunningAheadClosed, LocalDate.now().toString() + "|" + categoryId) }
    }

    /**
     * Recent days with nothing you added yourself (spec 13.7), oldest first. A day answered "Nothing to add" on a
     * daily reminder, or marked "All done", doesn't count. Worked out from the phone's date when Home opens.
     */
    val missedDays: StateFlow<List<LocalDate>> = run {
        val today = LocalDate.now()
        combine(
            entries.observeHandDays(today.minusDays(com.darsh.expensetracker.core.common.CatchUp.DAYS), today.minusDays(1)),
            entries.observeFirstDate(),
            settings.observeString(SettingsStore.Key.CatchUpChecked),
            settings.observeString(SettingsStore.Key.DailyReminderLoggedUntil),
        ) { hand, first, checkedText, loggedUntil ->
            val logged = loggedUntil.toLongOrNull()?.takeIf { it > 0 }?.let {
                java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
            }
            val checked = com.darsh.expensetracker.core.common.CatchUp.decode(checkedText) + listOfNotNull(logged)
            com.darsh.expensetracker.core.common.CatchUp.missed(today, first, hand, checked)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    }

    /** The logging streak under Latest (spec 17.9): days saved by hand, plus "Nothing to add" days. */
    val streak: StateFlow<com.darsh.expensetracker.core.common.Streak.State?> = run {
        val today = LocalDate.now()
        combine(
            entries.observeSavedDays(today.minusDays(com.darsh.expensetracker.core.common.Streak.KEEP_DAYS)),
            settings.observeString(SettingsStore.Key.StreakNothingDays),
        ) { saved, quiet ->
            com.darsh.expensetracker.core.common.Streak.of(today, saved + com.darsh.expensetracker.core.common.Streak.decode(quiet))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }

    /** "All done": these days count as checked, and the line goes until a new day is missed (spec 13.7). */
    fun catchUpDone(days: List<LocalDate>) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val checked = com.darsh.expensetracker.core.common.CatchUp.decode(settings.getString(SettingsStore.Key.CatchUpChecked)) + days
            settings.set(SettingsStore.Key.CatchUpChecked, com.darsh.expensetracker.core.common.CatchUp.encode(checked, today))
        }
    }

    /** Up to 10 latest entries; Home shows as many as its Latest card is set to (spec 11.2). */
    val recent: StateFlow<List<EntryRow>> = entries.observeRecent(HomeOptions.LATEST_COUNTS.max()).onEach { StartupTimes.mark("Home: recent entries") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val accounts: StateFlow<List<AccountWithBalance>> = entries.observeAccounts().onEach { StartupTimes.mark("Home: account balances") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Transfers still to send back, of any month (spec 21.2): the Home card, and the line on their rows in every list. */
    val toSendBack: StateFlow<List<com.darsh.expensetracker.feature.transactions.data.ToSendBack>> = entries.observeToSendBack()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Every transfer, to mark earlier ones (spec 21.2). Null until read. */
    val transfersToMark: StateFlow<List<com.darsh.expensetracker.feature.transactions.data.TransferToMark>?> = entries.observeTransfersToMark()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun markToSendBack(id: String, on: Boolean) { viewModelScope.launch { entries.markToSendBack(id, on) } }

    /** Each card's bill line for Home, by account id (spec 4.2). */
    val cardLines: StateFlow<Map<String, String>> = cards.observe().onEach { StartupTimes.mark("Home: card bills") }
        .map { views -> views.mapValues { (_, v) -> com.darsh.expensetracker.core.common.CardCycle.billedText(v.status) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun previousMonth() { _month.value = _month.value.minusMonths(1) }
    fun nextMonth() { _month.value = _month.value.plusMonths(1) }
    fun setMonth(month: YearMonth) { _month.value = month }
}
