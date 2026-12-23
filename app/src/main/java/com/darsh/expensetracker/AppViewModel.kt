package com.darsh.expensetracker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.core.database.accounts.DefaultAccount
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** App-wide state: screens a notification asked to open, and the settings shown in Settings. */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val settings: SettingsStore,
    accountDao: AccountDao,
    categories: CategoryRepository,
    private val starter: DefaultAccount,
    private val cleanUp: com.darsh.expensetracker.feature.transactions.data.CleanUpRepository,
) : ViewModel() {

    /** Settings > Your data > Clean up (spec 9.4): how long Trash keeps entries (null: never), and the last clean up. */
    val trashKeepDays: StateFlow<Int?> =
        cleanUp.observeKeepDays().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.darsh.expensetracker.feature.transactions.domain.CleanUp.DEFAULT_DAYS)
    val lastCleanUp: StateFlow<Pair<Long, Int>?> = cleanUp.observeLast().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setTrashKeepDays(days: Int?) = viewModelScope.launch { cleanUp.setKeepDays(days) }

    /** How many entries the next clean up would remove with [days]. */
    fun countDue(days: Int?, onCount: (Int) -> Unit) = viewModelScope.launch { onCount(cleanUp.countDue(days)) }

    init {
        // The starting categories are created on first launch (spec 2.2). Later launches do nothing.
        viewModelScope.launch { categories.ensureStarterSet() }
        // The starter Cash account (spec 9.8), once a fresh install's "restore or start" question is answered,
        // so it never hides that question or doubles a Cash account coming back from the cloud.
        viewModelScope.launch {
            combine(settings.observeString(Key.WelcomeDone), settings.observeString(Key.DataOwnerId)) { done, owner ->
                done == "true" || owner.isNotBlank()
            }.first { it }
            starter.ensureStarter()
        }
    }

    private val _openRecurring = MutableStateFlow<Pair<String, String>?>(null)
    /** A "Remind me" notification that was tapped: (rule id, date) of the entry to open (spec 2.7). */
    val openRecurring: StateFlow<Pair<String, String>?> = _openRecurring.asStateFlow()

    fun openRecurring(ruleId: String, date: String) { _openRecurring.value = ruleId to date }

    fun consumeOpenRecurring() { _openRecurring.value = null }

    /** A new entry to open filled in: "More details" from quick add (spec 9.1). */
    private val _openPrefill = MutableStateFlow<com.darsh.expensetracker.feature.transactions.domain.EntryPrefill?>(null)
    val openPrefill: StateFlow<com.darsh.expensetracker.feature.transactions.domain.EntryPrefill?> = _openPrefill.asStateFlow()
    fun openPrefill(prefill: com.darsh.expensetracker.feature.transactions.domain.EntryPrefill) { _openPrefill.value = prefill }
    fun consumeOpenPrefill() { _openPrefill.value = null }

    /** A screen a tapped reminder asked to open (spec 4.1), shown when the app opens. */
    private val _openRoute = MutableStateFlow<String?>(null)
    val openRoute: StateFlow<String?> = _openRoute.asStateFlow()
    fun openRoute(route: String) { _openRoute.value = route }
    fun consumeOpenRoute() { _openRoute.value = null }

    /** Unfinished screens show only in the test build, and only with the switch on. */
    val showUnfinished: StateFlow<Boolean> =
        settings.observeBoolean(Key.DevShowUnfinished)
            .map { it && DevFeatures.AVAILABLE }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setShowUnfinished(show: Boolean) = viewModelScope.launch { settings.set(Key.DevShowUnfinished, show.toString()) }

    /** Settings > AI: write a review of last month on the 1st (spec 8.3). */
    val aiMonthlyReview: StateFlow<Boolean> =
        settings.observeBoolean(Key.AiMonthlyReview).stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setAiMonthlyReview(on: Boolean) = viewModelScope.launch { settings.set(Key.AiMonthlyReview, on.toString()) }

    private val dailyTimeKeys = listOf(Key.DailyReminder1Time, Key.DailyReminder2Time, Key.DailyReminder3Time)
    private val dailyOnKeys = listOf(Key.DailyReminder1Enabled, Key.DailyReminder2Enabled, Key.DailyReminder3Enabled)

    /** Settings > Reminders > Daily log reminders (spec 9.3). Null until read. */
    val dailyReminders: StateFlow<List<com.darsh.expensetracker.core.common.DailyReminders.Slot>?> =
        combine((dailyTimeKeys + dailyOnKeys).map { settings.observeString(it) }) { v ->
            (0..2).map { i ->
                com.darsh.expensetracker.core.common.DailyReminders.Slot(
                    i + 1,
                    com.darsh.expensetracker.reminders.DailyReminderEngine.parseTime(v[i], com.darsh.expensetracker.core.common.DailyReminders.DEFAULTS[i]),
                    v[i + 3].toBoolean(),
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Changes one daily reminder. Hands back why it can't be saved (times out of order), or null when saved. */
    fun setDailyReminder(number: Int, time: java.time.LocalTime? = null, enabled: Boolean? = null, onDone: (String?) -> Unit = {}) {
        val slots = dailyReminders.value ?: return
        val changed = slots.map { s -> if (s.number == number) s.copy(time = time ?: s.time, enabled = enabled ?: s.enabled) else s }
        com.darsh.expensetracker.core.common.DailyReminders.problem(changed)?.let { onDone(it); return }
        viewModelScope.launch {
            val i = number - 1
            time?.let { settings.set(dailyTimeKeys[i], it.toString()) }
            enabled?.let { settings.set(dailyOnKeys[i], it.toString()) }
            onDone(null)
        }
    }

    /** Settings > Widget > Hide amounts (spec 9.2). */
    val widgetHideAmounts: StateFlow<Boolean> =
        settings.observeBoolean(Key.WidgetHideAmounts).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setWidgetHideAmounts(on: Boolean) = viewModelScope.launch { settings.set(Key.WidgetHideAmounts, on.toString()) }

    /** The widget's background (D-46). */
    val widgetBackground: StateFlow<String> =
        settings.observeString(Key.WidgetBackground).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "solid")

    fun setWidgetBackground(key: String) = viewModelScope.launch { settings.set(Key.WidgetBackground, key) }

    /** Settings > Look (spec 9.6b): dark (the default), light, or the same as the phone. */
    val themeLook: StateFlow<String> =
        settings.observeString(Key.ThemeLook).stateIn(viewModelScope, SharingStarted.Eagerly, Key.ThemeLook.default)

    fun setThemeLook(choice: String) = viewModelScope.launch { settings.set(Key.ThemeLook, choice) }

    /** Settings > Look > Vibrations (spec 12.1), on by default. */
    /** Settings > Reminders > Weekly recap (spec 13.6): on or off, and its Sunday time. */
    val weeklyRecap: StateFlow<Pair<Boolean, java.time.LocalTime>?> =
        combine(settings.observeBoolean(Key.WeeklyRecapOn), settings.observeString(Key.WeeklyRecapTime)) { on, time ->
            on to com.darsh.expensetracker.reminders.DailyReminderEngine.parseTime(time, com.darsh.expensetracker.feature.transactions.domain.WeeklyRecap.DEFAULT_TIME)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setWeeklyRecap(on: Boolean? = null, time: java.time.LocalTime? = null) = viewModelScope.launch {
        on?.let { settings.set(Key.WeeklyRecapOn, it.toString()) }
        time?.let { settings.set(Key.WeeklyRecapTime, it.toString()) }
    }

    val haptics: StateFlow<Boolean> =
        settings.observeBoolean(Key.Haptics).stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setHaptics(on: Boolean) = viewModelScope.launch { settings.set(Key.Haptics, on.toString()) }

    /** Settings > Look > Colour (D-31). */
    val themeAccent: StateFlow<String> =
        settings.observeString(Key.ThemeAccent).stateIn(viewModelScope, SharingStarted.Eagerly, Key.ThemeAccent.default)

    fun setThemeAccent(key: String) = viewModelScope.launch { settings.set(Key.ThemeAccent, key) }

    /** Settings > Look > Colour theme > Make your own (spec 20.1). */
    val themeOwnColour: StateFlow<String> =
        settings.observeString(Key.ThemeOwnColour).stateIn(viewModelScope, SharingStarted.Eagerly, Key.ThemeOwnColour.default)

    /** Saves your own colour and switches to it. */
    fun setOwnColour(pick: com.darsh.expensetracker.core.designsystem.OwnColour.Pick) = viewModelScope.launch {
        settings.set(Key.ThemeOwnColour, pick.encode())
        settings.set(Key.ThemeAccent, com.darsh.expensetracker.core.designsystem.OwnColour.KEY)
    }

    /** Settings > Default account (spec 9.8): the accounts you can pick, and which one new entries start with. */
    val defaultAccount: StateFlow<Pair<String?, List<AccountWithBalance>>> =
        combine(accountDao.observeWithBalances(), starter.observeDefault()) { all, chosen ->
            val usable = all.filter { !it.isArchived }
            DefaultAccount.choose(chosen, usable) to usable
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null to emptyList())

    fun setDefaultAccount(id: String) = viewModelScope.launch { starter.setDefault(id) }

    /** Settings > Month starts on (spec 18.1). */
    val monthStartDay: StateFlow<Int> = settings.observeMonthStartDay().stateIn(viewModelScope, SharingStarted.Eagerly, 1)

    fun setMonthStartDay(day: Int) {
        // Every screen follows at once; the setting keeps it for next time and for a new phone.
        com.darsh.expensetracker.core.common.PayMonth.setDay(day)
        viewModelScope.launch { settings.set(Key.MonthStartDay, com.darsh.expensetracker.core.common.PayMonth.valid(day).toString()) }
    }
}
