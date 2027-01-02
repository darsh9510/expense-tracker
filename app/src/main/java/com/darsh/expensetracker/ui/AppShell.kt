package com.darsh.expensetracker.ui

import com.darsh.expensetracker.feature.transactions.ui.CategoryScreen
import com.darsh.expensetracker.feature.planning.ui.CategoryBudget
import com.darsh.expensetracker.feature.transactions.ui.FixBalanceScreen
import com.darsh.expensetracker.feature.transactions.ui.AccountScreen
import com.darsh.expensetracker.feature.transactions.ui.AccountButtons
import com.darsh.expensetracker.feature.transactions.ui.AccountPageBody
import com.darsh.expensetracker.feature.transactions.ui.SelectManyBars
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContent
import com.darsh.expensetracker.core.designsystem.LocalTopBarSpace
import androidx.compose.material3.TopAppBarDefaults
import com.darsh.expensetracker.core.designsystem.LocalBottomBarSpace
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.feature.sync.ui.CloudScreen
import com.darsh.expensetracker.feature.sync.ui.PartnerPageScreen
import com.darsh.expensetracker.feature.sync.ui.PartnerPeopleRow
import com.darsh.expensetracker.feature.sync.ui.PartnerSettingsScreen
import com.darsh.expensetracker.feature.sync.ui.PartnerViewModel
import com.darsh.expensetracker.feature.sync.ui.WelcomeScreen
import com.darsh.expensetracker.feature.sync.work.SyncScheduler
import com.darsh.expensetracker.feature.sync.ui.CloudViewModel
import com.darsh.expensetracker.feature.accounts.ui.AccountEditScreen
import com.darsh.expensetracker.feature.accounts.ui.AccountsScreen
import com.darsh.expensetracker.feature.accounts.ui.CardScreen
import com.darsh.expensetracker.feature.investments.ui.AddFundScreen
import com.darsh.expensetracker.feature.investments.ui.FundScreen
import com.darsh.expensetracker.feature.investments.ui.InvestmentsScreen
import com.darsh.expensetracker.feature.investments.ui.InvestmentsViewModel
import com.darsh.expensetracker.feature.investments.ui.SipEditScreen
import com.darsh.expensetracker.feature.investments.ui.SipScreen
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.ui.BudgetDetailScreen
import com.darsh.expensetracker.feature.planning.ui.GoalEditScreen
import com.darsh.expensetracker.feature.planning.ui.PlanScreen
import com.darsh.expensetracker.feature.planning.ui.PlanViewModel
import com.darsh.expensetracker.feature.planning.ui.SafeToSpendCard
import com.darsh.expensetracker.feature.planning.ui.UpcomingPreview
import com.darsh.expensetracker.feature.splits.ui.EventShareScreen
import com.darsh.expensetracker.feature.planning.ui.BudgetsHomeCard
import com.darsh.expensetracker.feature.planning.ui.GoalsHomeCard
import com.darsh.expensetracker.feature.splits.ui.PeopleHomeCard
import com.darsh.expensetracker.core.common.HomeCard
import com.darsh.expensetracker.core.common.HomeOptions
import com.darsh.expensetracker.feature.ai.ui.AiChatScreen
import com.darsh.expensetracker.feature.ai.ui.AiChatViewModel
import com.darsh.expensetracker.feature.ai.ui.AiEntryCard
import com.darsh.expensetracker.feature.ai.ui.AiReviewScreen
import com.darsh.expensetracker.feature.ai.ui.AiScreen
import com.darsh.expensetracker.feature.ai.ui.AiSeesScreen
import com.darsh.expensetracker.feature.ai.ui.AiViewModel
import com.darsh.expensetracker.feature.reports.ui.ReportsScreen
import com.darsh.expensetracker.feature.reports.ui.ReportsViewModel
import com.darsh.expensetracker.feature.subscriptions.ui.SubscriptionEditScreen
import com.darsh.expensetracker.feature.subscriptions.ui.SubscriptionsScreen
import com.darsh.expensetracker.feature.subscriptions.ui.SubscriptionsViewModel
import com.darsh.expensetracker.feature.transactions.domain.EntryPrefill
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.ui.IncomeScreen
import com.darsh.expensetracker.feature.transactions.ui.IncomeViewModel
import com.darsh.expensetracker.feature.transactions.ui.SalaryScreen
import com.darsh.expensetracker.reminders.ReminderNotifier
import com.darsh.expensetracker.reminders.ReminderScheduler
import com.darsh.expensetracker.feature.accounts.ui.AccountsViewModel
import com.darsh.expensetracker.feature.transactions.ui.CategoriesScreen
import com.darsh.expensetracker.feature.transactions.ui.CategoriesViewModel
import com.darsh.expensetracker.feature.transactions.ui.CategoryEditScreen
import com.darsh.expensetracker.feature.transactions.ui.EntryScreen
import com.darsh.expensetracker.feature.transactions.ui.EntryViewModel
import com.darsh.expensetracker.feature.transactions.ui.HistoryScreen
import com.darsh.expensetracker.feature.transactions.ui.WhereItWentScreen
import com.darsh.expensetracker.feature.transactions.ui.EntrySummaryScreen
import com.darsh.expensetracker.feature.transactions.ui.EntrySummaryViewModel
import com.darsh.expensetracker.feature.transactions.ui.HistoryViewModel
import com.darsh.expensetracker.feature.transactions.ui.HomeContent
import com.darsh.expensetracker.feature.transactions.ui.TrashScreen
import com.darsh.expensetracker.feature.transactions.ui.ListViewModel
import com.darsh.expensetracker.feature.transactions.ui.TransactionsScreen
import com.darsh.expensetracker.feature.transactions.ui.SearchScreen
import com.darsh.expensetracker.feature.transactions.ui.SearchViewModel
import com.darsh.expensetracker.feature.transactions.ui.TemplatesScreen
import com.darsh.expensetracker.feature.transactions.ui.TemplatesViewModel
import com.darsh.expensetracker.feature.transactions.ui.RecurringEditScreen
import com.darsh.expensetracker.feature.transactions.ui.RecurringScreen
import com.darsh.expensetracker.feature.transactions.ui.RecurringStart
import com.darsh.expensetracker.feature.transactions.ui.RecurringViewModel
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.darsh.expensetracker.feature.transactions.ui.TagsScreen
import com.darsh.expensetracker.feature.splits.ui.PeopleContent
import com.darsh.expensetracker.feature.splits.ui.PeopleViewModel
import com.darsh.expensetracker.feature.splits.ui.PersonEditScreen
import com.darsh.expensetracker.feature.splits.ui.EventEditScreen
import com.darsh.expensetracker.feature.splits.ui.EventScreen
import com.darsh.expensetracker.feature.splits.ui.EventsScreen
import com.darsh.expensetracker.feature.splits.ui.EventsViewModel
import com.darsh.expensetracker.feature.splits.ui.PersonAction
import com.darsh.expensetracker.feature.splits.ui.ReminderScreen
import com.darsh.expensetracker.feature.splits.ui.ReminderViewModel
import com.darsh.expensetracker.feature.splits.ui.PersonScreen
import com.darsh.expensetracker.feature.splits.ui.SettleScreen
import com.darsh.expensetracker.feature.splits.ui.SettleViewModel
import com.darsh.expensetracker.feature.splits.ui.PersonViewModel
import androidx.compose.material3.FloatingActionButton
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import com.darsh.expensetracker.feature.transactions.ui.TagsViewModel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.AppViewModel
import com.darsh.expensetracker.core.common.Screen
import com.darsh.expensetracker.core.common.Trail
import androidx.compose.ui.platform.testTag
import com.darsh.expensetracker.core.common.ShellNavigation
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.NavLabel
import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import com.darsh.expensetracker.core.designsystem.Spacing

/**
 * The app's layout: five tabs and Settings (spec 1.9). The current screen is saved as text,
 * so rotating the phone or coming back to the app keeps you where you were.
 */
@OptIn(ExperimentalMaterial3Api::class, kotlinx.coroutines.FlowPreview::class)
@Composable
fun AppShell(viewModel: AppViewModel) {
    androidx.compose.runtime.SideEffect { com.darsh.expensetracker.core.common.StartupTimes.mark("First screen drawn") }
    var currentName by rememberSaveable { mutableStateOf(Screen.Home.name) }
    var previousName by rememberSaveable { mutableStateOf<String?>(null) }
    val current = Screen.valueOf(currentName)
    // New screens stay behind the developer switch until their release (none right now: v0.8 is released).

    // Screens opened on top of the tabs, such as Accounts, as a trail of routes like "account_edit:<id>" (spec 12.5).
    // Saved as text, so it comes back when the phone closes the app in the background.
    var trailText by rememberSaveable { mutableStateOf("") }
    // True when the last move went back, so the page slides out the right way.
    var wentBack by remember { mutableStateOf(false) }
    // True when the trail began outside the tabs (a notification, the widget or quick add). Only then does
    // Back from the last page go to its natural parent; a page opened from a tab goes back to that tab.
    var fromOutside by rememberSaveable { mutableStateOf(false) }
    val setTrail = { t: Trail, back: Boolean -> wentBack = back; trailText = t.encode(); if (t.routes.isEmpty()) fromOutside = false }
    // Setting "route" opens a page on the trail; null is one step back.
    var route: String? by RouteSetter(
        get = { Trail.decode(trailText).top },
        set = { to ->
            val now = Trail.decode(trailText)
            if (to == null) setTrail(now.back { r -> if (fromOutside) parentOf(r) else null }, true)
            else { val next = now.go(to); setTrail(next, next.routes.size <= now.routes.size) }
        },
    )
    val back: () -> Unit = { route = null }
    // A form that finishes on a new page, or a page that only redirects, swaps itself for that page.
    val replaceWith = { to: String? -> setTrail(Trail.decode(trailText).replace(to), to == null) }
    // A notification, the widget or quick add starts a new trail.
    val startAt = { to: String -> setTrail(Trail.of(to), false); fromOutside = true }
    // Each tab keeps its scroll position while a screen is open on top of it, and when you switch tabs (Darsh, 11 Dec 2026).
    val tabState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val accountsViewModel: AccountsViewModel = hiltViewModel()
    val accountPageViewModel: com.darsh.expensetracker.feature.transactions.ui.AccountPageViewModel = hiltViewModel()
    val selectManyViewModel: com.darsh.expensetracker.feature.transactions.ui.SelectManyViewModel = hiltViewModel()
    val fixBalanceViewModel: com.darsh.expensetracker.feature.transactions.ui.FixBalanceViewModel = hiltViewModel()
    val categoryPageViewModel: com.darsh.expensetracker.feature.transactions.ui.CategoryPageViewModel = hiltViewModel()
    val cloudViewModel: CloudViewModel = hiltViewModel()
    val partnerViewModel: PartnerViewModel = hiltViewModel()
    // Kept here, so a review keeps being written when you leave the AI screen (spec 8.4).
    val aiViewModel: AiViewModel = hiltViewModel()
    val aiChatViewModel: AiChatViewModel = hiltViewModel()
    // Cloud sync (spec 7.4): once when the app opens, and a few seconds after any change.
    val syncContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(Unit) { SyncScheduler.start(syncContext) }
    LaunchedEffect(Unit) { cloudViewModel.needsSync.collect { if (it) SyncScheduler.soon(syncContext) } }
    // A fresh install first offers to restore from the cloud (spec 7.6).
    val showWelcome by cloudViewModel.showWelcome.collectAsStateWithLifecycle()
    if (showWelcome == true) {
        WelcomeScreen(cloudViewModel)
        return
    }
    val categoriesViewModel: CategoriesViewModel = hiltViewModel()
    val tagsViewModel: TagsViewModel = hiltViewModel()
    val entryViewModel: EntryViewModel = hiltViewModel()
    val listViewModel: ListViewModel = hiltViewModel()
    val historyViewModel: HistoryViewModel = hiltViewModel()
    val summaryViewModel: EntrySummaryViewModel = hiltViewModel()
    val searchViewModel: SearchViewModel = hiltViewModel()
    val templatesViewModel: TemplatesViewModel = hiltViewModel()
    val recurringViewModel: RecurringViewModel = hiltViewModel()
    val backupViewModel: BackupViewModel = hiltViewModel()
    val glanceViewModel: GlanceViewModel = hiltViewModel()
    val peopleViewModel: PeopleViewModel = hiltViewModel()
    val personViewModel: PersonViewModel = hiltViewModel()
    val settleViewModel: SettleViewModel = hiltViewModel()
    val eventsViewModel: EventsViewModel = hiltViewModel()
    val reminderViewModel: ReminderViewModel = hiltViewModel()
    val subscriptionsViewModel: SubscriptionsViewModel = hiltViewModel()
    val reportsViewModel: ReportsViewModel = hiltViewModel()
    val incomeViewModel: IncomeViewModel = hiltViewModel()
    val planViewModel: PlanViewModel = hiltViewModel()
    val investmentsViewModel: InvestmentsViewModel = hiltViewModel()
    // "Rahul paid ₹500 · Rahul now owes you ₹750", shown on the person's screen after a settle up (spec 3.8).
    var personNotice by rememberSaveable { mutableStateOf<String?>(null) }
    // Where the rule editor goes back to: the Recurring list, or the tabs when opened from an entry.
    var recurringBack by rememberSaveable { mutableStateOf<String?>(null) }
    val makeRecurring = { start: RecurringStart ->
        recurringViewModel.startNew(start)
        recurringBack = null
        // The rule editor takes the entry form's place, so Done goes back to where the form was opened.
        replaceWith(ROUTE_RECURRING_EDIT)
    }
    // A "Remind me" notification was tapped: open its entry, filled in (spec 2.7).
    val openRule by viewModel.openRecurring.collectAsStateWithLifecycle()
    LaunchedEffect(openRule) {
        openRule?.let { (ruleId, date) ->
            startAt("$ROUTE_ENTRY_RULE:$ruleId:$date")
            viewModel.consumeOpenRecurring()
        }
    }
    // Notification permission, asked when a reminder is turned on (spec 4.1). Once refused, "Turn on" opens Android's settings.
    val context = androidx.compose.ui.platform.LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(ReminderNotifier.canNotify(context)) }
    val notificationLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = granted
        if (!granted) {
            runCatching {
                context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
    val askForNotifications: () -> Unit = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // Checked again on each screen change, in case it was turned on in Android's settings.
    LaunchedEffect(route) { notificationsAllowed = ReminderNotifier.canNotify(context) }
    // Budget alerts are checked right after spending changes, not only at 9 AM (spec 6.1).
    LaunchedEffect(Unit) {
        planViewModel.spendingSignal.drop(1).debounce(1_500).collect { ReminderScheduler.runNow(context) }
    }
    // "More details" from quick add (spec 9.1): a new entry filled in with what was typed there.
    val openPrefill by viewModel.openPrefill.collectAsStateWithLifecycle()
    LaunchedEffect(openPrefill) { if (openPrefill != null) startAt(ROUTE_ENTRY_PREFILL) }
    // A reminder was tapped: open the screen it is about (spec 4.1).
    val openRoute by viewModel.openRoute.collectAsStateWithLifecycle()
    LaunchedEffect(openRoute) {
        openRoute?.let {
            when (it) {
                // The weekly recap (spec 13.6) opens a tab rather than a page.
                com.darsh.expensetracker.reminders.WeeklyRecapNotifier.ROUTE_REPORTS_WEEK -> {
                    setTrail(Trail(), true)
                    reportsViewModel.showThisWeek()
                    currentName = Screen.Reports.name
                }
                com.darsh.expensetracker.reminders.WeeklyRecapNotifier.ROUTE_ENTRIES -> {
                    setTrail(Trail(), true)
                    currentName = Screen.Transactions.name
                }
                else -> startAt(it)
            }
            viewModel.consumeOpenRoute()
        }
    }
    // Closing an entry goes back to the page it was opened from: search, a person, a budget... (spec 12.5).
    val closeEntry: () -> Unit = back
    val afterSave = { saved: com.darsh.expensetracker.feature.transactions.data.SavedEntry ->
        // No "Saved" bar with Undo any more (D-44): the form just closes. A deleted entry is still in Trash,
        // and its pages close with it, back to where it was opened.
        if (saved.action == com.darsh.expensetracker.feature.transactions.domain.HistoryAction.DELETE) {
            val t = Trail.decode(trailText)
            setTrail(t.dropAbout(saved.id).let { if (it.routes.size == t.routes.size) it.back(::parentOf) else it }, true)
        } else {
            back()
        }
    }

    // Screens slide in from the right as you go deeper and back out to the right (spec 9.6), in 250 ms.
    // Compose follows the phone's "Remove animations" setting, so they simply switch when it is on.
    // Press and hold on any entry in a list (spec 12.7).
    val holdScope = androidx.compose.runtime.rememberCoroutineScope()
    val entryActions = remember {
        com.darsh.expensetracker.core.designsystem.EntryActions(
            addAgain = { id -> route = "$ROUTE_ENTRY_AGAIN:$id" },
            // Loans and settle ups open their own screen, as a tap does.
            edit = { id ->
                holdScope.launch {
                    route = when {
                        fixBalanceViewModel.opensHere(id) -> "$ROUTE_FIX_EDIT:$id"
                        settleViewModel.opensHere(id) -> "$ROUTE_SETTLE_EDIT:$id"
                        else -> "$ROUTE_ENTRY_EDIT:$id"
                    }
                }
            },
            moveToTrash = { id -> entryViewModel.moveToTrash(id) { } },
        )
    }
    // Choosing many entries works on Entries, search, an account's page and a category's page (spec 13.8).
    val selection = remember { com.darsh.expensetracker.core.designsystem.EntrySelection() }
    val selectable = (route == null && current == Screen.Transactions) || route == ROUTE_SEARCH || route == ROUTE_FILTERS ||
        route?.startsWith("$ROUTE_ACCOUNT:") == true || route?.startsWith("$ROUTE_CARD:") == true || route?.startsWith("$ROUTE_CATEGORY_PAGE:") == true
    androidx.compose.runtime.SideEffect { selection.allowed = selectable }
    // Leaving the screen stops choosing, without changing anything.
    LaunchedEffect(route, currentName) { selection.stop(); selectManyViewModel.clearLine() }
    // What is left to send back shows on a marked transfer's row in every list (spec 21.2).
    val toSendBack by listViewModel.toSendBack.collectAsStateWithLifecycle()
    CompositionLocalProvider(
        com.darsh.expensetracker.feature.transactions.ui.LocalToSendBack provides remember(toSendBack) { toSendBack.associate { it.id to it.leftPaise } },
        com.darsh.expensetracker.core.designsystem.LocalEntryActions provides entryActions,
        com.darsh.expensetracker.core.designsystem.LocalEntrySelection provides selection,
    ) {
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
    AnimatedContent(
        targetState = route,
        transitionSpec = { ScreenMotion.between(initialState, targetState, wentBack) },
        label = "screens",
    ) { shownRoute ->
    if (shownRoute != null) {
        val r: String = shownRoute
        BackHandler {
            if (r == ROUTE_RECURRING_EDIT && recurringBack != null) route = recurringBack else back()
        }
        when {
            r == ROUTE_ACCOUNTS -> AccountsScreen(
                viewModel = accountsViewModel,
                onBack = { route = null },
                onAdd = { route = ROUTE_ACCOUNT_NEW },
                // Tapping an account opens its page (spec 13.1); a card keeps its card page.
                onEdit = { id -> route = "$ROUTE_ACCOUNT:$id" },
                onOpenCard = { id -> route = "$ROUTE_CARD:$id" },
                onTransfersToSendBack = { route = ROUTE_MARK_TRANSFERS },
            )
            // Every transfer, to mark the ones to send back (spec 21.2).
            r == ROUTE_MARK_TRANSFERS -> com.darsh.expensetracker.feature.transactions.ui.MarkTransfersScreen(listViewModel, onBack = { back() })
            // One account's page (spec 13.1).
            r.startsWith("$ROUTE_ACCOUNT:") -> {
                val id = r.substringAfter(":")
                AccountScreen(
                    accountPageViewModel, accountId = id, onBack = { back() },
                    onEdit = { route = "$ROUTE_ACCOUNT_EDIT:$id" },
                    onAddEntry = { route = "$ROUTE_ENTRY_ACCOUNT:$id" },
                    onTransfer = { route = "$ROUTE_ENTRY_TRANSFER:$id" },
                    onOpenEntry = { e -> route = "$ROUTE_OPEN:$e" },
                    onCard = { replaceWith("$ROUTE_CARD:$id") },
                    onFixBalance = { route = "$ROUTE_ACCOUNT_FIX:$id" },
                )
            }
            // Fix a wrong balance (spec 13.2), or change a fix you made.
            r.startsWith("$ROUTE_ACCOUNT_FIX:") -> FixBalanceScreen(fixBalanceViewModel, accountId = r.substringAfter(":"), entryId = null, onDone = { back() })
            r.startsWith("$ROUTE_FIX_EDIT:") -> FixBalanceScreen(fixBalanceViewModel, accountId = null, entryId = r.substringAfter(":"), onDone = { back() })
            // Add entry dated on a missed day, from Home's catch-up line (spec 13.7).
            r.startsWith("$ROUTE_ENTRY_DAY:") -> EntryScreen(
                entryViewModel, entryId = null, onSaved = afterSave, onClose = { back() },
                prefill = com.darsh.expensetracker.feature.transactions.domain.EntryPrefill(
                    type = com.darsh.expensetracker.feature.transactions.domain.EntryType.EXPENSE,
                    amountPaise = 0, accountId = null, categoryId = null, subcategoryId = null, note = "",
                    date = r.substringAfter(":"),
                ),
                addAnother = true,
            )
            // Add entry or Transfer from an account's page, with that account chosen (spec 13.1).
            r.startsWith("$ROUTE_ENTRY_ACCOUNT:") || r.startsWith("$ROUTE_ENTRY_TRANSFER:") -> {
                val transfer = r.startsWith("$ROUTE_ENTRY_TRANSFER:")
                // From the app icon's Transfer shortcut (spec 15.3) there's no account: the last one used is picked.
                val id = r.substringAfter(":").ifEmpty { null }
                EntryScreen(
                    entryViewModel, entryId = null, onSaved = afterSave, onClose = { back() },
                    prefill = com.darsh.expensetracker.feature.transactions.domain.EntryPrefill(
                        type = if (transfer) com.darsh.expensetracker.feature.transactions.domain.EntryType.TRANSFER
                            else com.darsh.expensetracker.feature.transactions.domain.EntryType.EXPENSE,
                        amountPaise = 0, accountId = id, categoryId = null, subcategoryId = null, note = "",
                        date = java.time.LocalDate.now().toString(),
                    ),
                    addAnother = !transfer,
                )
            }
            // A credit card's bill (spec 4.2).
            r.startsWith("$ROUTE_CARD:") -> {
                val id = r.substringAfter(":")
                CardScreen(
                    accountsViewModel, accountId = id, onBack = { back() }, onEdit = { route = "$ROUTE_ACCOUNT_EDIT:$id" },
                    onPay = { paise -> route = "$ROUTE_PAY_CARD:$id:$paise" },
                    notificationsAllowed = notificationsAllowed,
                    onAllowNotifications = askForNotifications,
                    // The account page's parts under the bill (spec 13.1).
                    below = {
                        val card by accountPageViewModel.account.collectAsStateWithLifecycle()
                        card?.takeIf { it.id == id }?.let { a ->
                            AccountButtons(a, onAddEntry = { route = "$ROUTE_ENTRY_ACCOUNT:$id" }, onTransfer = { route = "$ROUTE_ENTRY_TRANSFER:$id" }, onFixBalance = { route = "$ROUTE_ACCOUNT_FIX:$id" })
                        }
                        AccountPageBody(accountPageViewModel, id, onOpenEntry = { e -> route = "$ROUTE_OPEN:$e" })
                    },
                )
            }
            // Paying a card's bill: a transfer into the card (spec 4.3).
            r.startsWith("$ROUTE_PAY_CARD:") -> {
                val (cardId, paise) = r.substringAfter(":").split(":").let { it[0] to it[1].toLong() }
                EntryScreen(
                    entryViewModel, entryId = null, onSaved = { back() },
                    onClose = { back() }, payCard = cardId to paise,
                )
            }
            r == ROUTE_ACCOUNT_NEW -> AccountEditScreen(accountsViewModel, accountId = null, onDone = { back() })
            r.startsWith("$ROUTE_ACCOUNT_EDIT:") ->
                AccountEditScreen(
                    accountsViewModel, accountId = r.substringAfter(":"), onDone = { back() },
                    onOpenEntry = { id -> route = "$ROUTE_OPEN:$id" },
                )
            r == ROUTE_ENTRY_PREFILL -> openPrefill?.let { prefill ->
                EntryScreen(
                    entryViewModel, entryId = null, prefill = prefill,
                    onSaved = { saved -> afterSave(saved); viewModel.consumeOpenPrefill() },
                    onClose = { route = null; viewModel.consumeOpenPrefill() },
                )
            } ?: LaunchedEffect(Unit) { route = null }
            r == ROUTE_ENTRY_NEW -> EntryScreen(
                entryViewModel, entryId = null, onSaved = afterSave, onClose = { route = null }, onMakeRecurring = makeRecurring, addAnother = true,
                onLendOrBorrow = { route = "$ROUTE_LOAN_NEW::lend" },
                // Saved twice? (spec 15.5): the line opens the earlier entry.
                onOpenEntry = { id -> route = "$ROUTE_OPEN:$id" },
            )
            // Paid on Coming up for a "Remind me" rule (spec 14.3): the entry filled from the rule, then the rule moves on.
            r.startsWith("$ROUTE_RULE_PAY:") -> {
                val (ruleId, due) = r.substringAfter(":").split(":", limit = 2).let { it[0] to java.time.LocalDate.parse(it[1]) }
                val on = com.darsh.expensetracker.core.common.UpcomingPay.paidOn(due, java.time.LocalDate.now()).toString()
                EntryScreen(
                    entryViewModel, entryId = null, onClose = { back() }, fromRule = ruleId to on,
                    onSaved = { saved -> recurringViewModel.markPaid(ruleId, due); afterSave(saved) },
                )
            }
            // Paid on Coming up for a SIP (spec 14.3): records the instalment straight away, glows it and vibrates once.
            r.startsWith("$ROUTE_SIP_PAY:") -> {
                val payHaptics = LocalHaptics.current
                LaunchedEffect(r) {
                    val (sipId, due) = r.substringAfter(":").split(":", limit = 2).let { it[0] to java.time.LocalDate.parse(it[1]) }
                    investmentsViewModel.payDue(sipId, due)?.let { id ->
                        payHaptics.perform(Feel.CONFIRM)
                        com.darsh.expensetracker.core.designsystem.SavedGlow.mark(id, com.darsh.expensetracker.core.common.UpcomingPay.paidOn(due, java.time.LocalDate.now()).toString())
                    }
                    back()
                }
            }
            r.startsWith("$ROUTE_ENTRY_RULE:") -> {
                val (ruleId, date) = r.substringAfter(":").split(":", limit = 2).let { it[0] to it[1] }
                EntryScreen(entryViewModel, entryId = null, onSaved = afterSave, onClose = { route = null }, fromRule = ruleId to date)
            }
            r == ROUTE_PERSON_NEW -> PersonEditScreen(peopleViewModel, personId = null, onDone = { route = null })
            r.startsWith("$ROUTE_PERSON_EDIT:") -> {
                val id = r.substringAfter(":")
                // Back from editing goes to the person's screen, unless they were just deleted.
                PersonEditScreen(peopleViewModel, personId = id, onDone = { back() }, onDeleted = { setTrail(Trail.decode(trailText).dropAbout(id), true) })
            }
            r.startsWith("$ROUTE_PERSON:") -> {
                val id = r.substringAfter(":")
                PersonScreen(
                    personViewModel, personId = id,
                    onBack = { personNotice = null; route = null },
                    onEdit = { personNotice = null; route = "$ROUTE_PERSON_EDIT:$id" },
                    onOpenEntry = { entryId, _ -> personNotice = null; route = "$ROUTE_OPEN:$entryId" },
                    actions = listOf(
                        PersonAction("Settle up", AppIcon.Settle) { personNotice = null; route = "$ROUTE_SETTLE_NEW:$id" },
                        PersonAction("Lend", AppIcon.ArrowUp) { personNotice = null; route = "$ROUTE_LOAN_NEW:$id:lend" },
                        PersonAction("Borrow", AppIcon.ArrowDown) { personNotice = null; route = "$ROUTE_LOAN_NEW:$id:borrow" },
                        PersonAction("Remind", AppIcon.Share, showFor = { it.balancePaise > 0 }) { personNotice = null; route = "$ROUTE_REMIND:$id:" },
                    ),
                    notice = personNotice,
                )
            }
            r.startsWith("$ROUTE_SETTLE_NEW:") -> {
                val personId = r.substringAfter(":")
                SettleScreen(
                    settleViewModel, personId = personId, settleId = null,
                    onSaved = { msg -> personNotice = msg; back() },
                    onClose = { back() },
                )
            }
            // A loan (spec 3.6), from a person's screen ("loan_new:<person>:lend") or the + button (no person yet).
            r.startsWith("$ROUTE_LOAN_NEW:") -> {
                val (personId, way) = r.substringAfter(":").split(":", limit = 2).let { it[0].ifEmpty { null } to it.getOrElse(1) { "lend" } }
                LaunchedEffect(r) { settleViewModel.startLoan(personId, lend = way == "lend") }
                val personPage = { (settleViewModel.form.value?.personId?.ifEmpty { null } ?: personId)?.let { "$ROUTE_PERSON:$it" } }
                SettleScreen(
                    settleViewModel, personId = null, settleId = null, started = true,
                    // A loan made from the + button shows the person afterwards, in the form's place.
                    onSaved = { msg -> personNotice = msg; personPage()?.let { replaceWith(it) } ?: back() },
                    onClose = { back() },
                )
            }
            // WhatsApp reminder (spec 3.9): "remind:<person>:" or "remind:<person>:<event>".
            r.startsWith("$ROUTE_REMIND:") -> {
                val (personId, eventId) = r.substringAfter(":").split(":", limit = 2).let { it[0] to it.getOrElse(1) { "" }.ifEmpty { null } }
                ReminderScreen(
                    reminderViewModel, personId = personId, eventId = eventId,
                    onBack = { back() },
                )
            }
            // Subscriptions (spec 4.4).
            r == ROUTE_SUBSCRIPTIONS -> SubscriptionsScreen(
                subscriptionsViewModel,
                onBack = { route = null },
                onAdd = { route = ROUTE_SUBSCRIPTION_NEW },
                onOpen = { id -> route = "$ROUTE_SUBSCRIPTION:$id" },
            )
            r == ROUTE_SUBSCRIPTION_NEW || r == com.darsh.expensetracker.feature.planning.ui.ROUTE_YEARLY_COST_NEW || r.startsWith("$ROUTE_SUBSCRIPTION:") -> SubscriptionEditScreen(
                subscriptionsViewModel,
                subscriptionId = if (r.startsWith("$ROUTE_SUBSCRIPTION:")) r.substringAfter(":") else null,
                // From Plan's Yearly costs (spec 18.2): Yearly is already chosen.
                yearly = r == com.darsh.expensetracker.feature.planning.ui.ROUTE_YEARLY_COST_NEW,
                onDone = { back() },
                notificationsAllowed = notificationsAllowed,
                onAllowNotifications = askForNotifications,
            )
            // A renewal you add by hand, from its reminder: a new expense filled in, linked when saved.
            r.startsWith("$ROUTE_SUB_PAY:") -> {
                val id = r.substringAfter(":")
                val sub by androidx.compose.runtime.produceState<com.darsh.expensetracker.core.database.entity.SubscriptionEntity?>(null, id) {
                    value = subscriptionsViewModel.paymentFor(id)
                }
                sub?.let { s ->
                    val prefill = remember(s) {
                        EntryPrefill(
                            type = EntryType.EXPENSE, amountPaise = s.amountPaise, accountId = s.accountId,
                            categoryId = s.categoryId, subcategoryId = s.subcategoryId, note = s.name,
                            // Paying early is dated today (spec 14.3); the renewal paid is still the one due.
                            date = com.darsh.expensetracker.core.common.UpcomingPay.paidOn(java.time.LocalDate.parse(s.nextDueDate), java.time.LocalDate.now()).toString(),
                        )
                    }
                    EntryScreen(
                        entryViewModel, entryId = null, prefill = prefill,
                        onSaved = { saved ->
                            subscriptionsViewModel.markPaid(id, saved.id, java.time.LocalDate.parse(s.nextDueDate))
                            back()
                        },
                        onClose = { back() },
                    )
                }
            }
            // Your salary (spec 4.7).
            r == ROUTE_INCOME -> IncomeScreen(
                incomeViewModel,
                onBack = { route = null },
                onEditSalary = { route = ROUTE_INCOME_SALARY },
            )
            r == ROUTE_INCOME_SALARY -> SalaryScreen(incomeViewModel, onDone = { back() })
            r == ROUTE_EVENTS -> EventsScreen(
                eventsViewModel,
                onBack = { route = null },
                onAdd = { route = ROUTE_EVENT_NEW },
                onOpen = { id -> route = "$ROUTE_EVENT:$id" },
            )
            r == ROUTE_EVENT_NEW -> EventEditScreen(eventsViewModel, eventId = null, onDone = { id -> if (id != null) replaceWith("$ROUTE_EVENT:$id") else back() })
            r.startsWith("$ROUTE_EVENT_EDIT:") -> {
                val id = r.substringAfter(":")
                EventEditScreen(eventsViewModel, eventId = id, onDone = { back() }, onDeleted = { setTrail(Trail.decode(trailText).dropAbout(id), true) })
            }
            r.startsWith("$ROUTE_EVENT:") -> {
                val id = r.substringAfter(":")
                EventScreen(
                    eventsViewModel, eventId = id,
                    onBack = { back() },
                    onEdit = { route = "$ROUTE_EVENT_EDIT:$id" },
                    onSettle = { personId -> route = "$ROUTE_SETTLE_EVENT:$personId:$id" },
                    onOpenBill = { billId -> route = "$ROUTE_OPEN:$billId" },
                    onRemind = { personId -> route = "$ROUTE_REMIND:$personId:$id" },
                    onAddBill = { route = "$ROUTE_EVENT_BILL:$id" },
                    onShare = { route = "$ROUTE_EVENT_SHARE:$id" },
                )
            }
            // The whole event as one message for the group (spec 14.5).
            r.startsWith("$ROUTE_EVENT_SHARE:") -> EventShareScreen(eventsViewModel, eventId = r.substringAfter(":"), onBack = { back() })
            // A new bill from inside an event (D-34): a split expense already in that event.
            r.startsWith("$ROUTE_EVENT_BILL:") -> {
                val id = r.substringAfter(":")
                val prefill = remember(id) {
                    EntryPrefill(
                        type = EntryType.EXPENSE, amountPaise = 0, accountId = null, categoryId = null, subcategoryId = null,
                        note = "", date = java.time.LocalDate.now().toString(), eventId = id,
                    )
                }
                EntryScreen(
                    entryViewModel, entryId = null, prefill = prefill,
                    onSaved = { back() }, onClose = { back() },
                )
            }
            // "Settle this event" (spec 3.5): settle up with the event's amount, then back to the event.
            r.startsWith("$ROUTE_SETTLE_EVENT:") -> {
                val (personId, eventId) = r.substringAfter(":").split(":", limit = 2).let { it[0] to it[1] }
                LaunchedEffect(r) { settleViewModel.startForEvent(personId, eventId) }
                SettleScreen(
                    settleViewModel, personId = null, settleId = null, started = true,
                    onSaved = { back() },
                    onClose = { back() },
                )
            }
            r.startsWith("$ROUTE_SETTLE_EDIT:") -> {
                SettleScreen(
                    settleViewModel, personId = null, settleId = r.substringAfter(":"),
                    onSaved = { msg -> personNotice = msg; back() },
                    onClose = { back() },
                )
            }
            // Opens an entry from a list: loans and settle ups have their own screens (v0.3).
            r.startsWith("$ROUTE_OPEN:") -> {
                val entryId = r.substringAfter(":")
                LaunchedEffect(entryId) {
                    // Other entries open to their summary page first (spec 10.4 item 2).
                    // Swapped, not added, so Back doesn't land on this step and open the entry again.
                    // A balance fix opens its own small page (spec 13.2).
                    replaceWith(
                        when {
                            fixBalanceViewModel.opensHere(entryId) -> "$ROUTE_FIX_EDIT:$entryId"
                            settleViewModel.opensHere(entryId) -> "$ROUTE_SETTLE_EDIT:$entryId"
                            else -> "$ROUTE_ENTRY_VIEW:$entryId"
                        },
                    )
                }
            }
            r.startsWith("$ROUTE_BUDGET:") -> BudgetDetailScreen(
                planViewModel,
                categoryId = r.substringAfter(":").takeIf { it != BudgetRepository.ALL },
                onBack = { route = null },
                onOpenEntry = { id -> route = "$ROUTE_OPEN:$id" },
                onOpenCategory = { id -> route = "$ROUTE_CATEGORY_PAGE:$id" },
            )
            r.startsWith("$ROUTE_RECURRING_RULE:") -> LaunchedEffect(r) {
                recurringViewModel.startEdit(r.substringAfter(":"))
                recurringBack = null
                replaceWith(ROUTE_RECURRING_EDIT)
            }
            r == ROUTE_INVESTMENTS -> InvestmentsScreen(
                investmentsViewModel,
                onBack = { route = null },
                onAddFund = { route = ROUTE_FUND_NEW },
                onOpenFund = { id -> route = "$ROUTE_FUND:$id" },
                onAddSip = { route = ROUTE_SIP_NEW },
                onOpenSip = { id -> route = "$ROUTE_SIP:$id" },
            )
            r == ROUTE_FUND_NEW -> AddFundScreen(investmentsViewModel, onDone = { back() })
            r.startsWith("$ROUTE_FUND:") -> FundScreen(investmentsViewModel, fundId = r.substringAfter(":"), onBack = { back() })
            r == ROUTE_SIP_NEW -> SipEditScreen(investmentsViewModel, sipId = null, onDone = { id -> if (id != null) replaceWith("$ROUTE_SIP:$id") else back() })
            r.startsWith("$ROUTE_SIP_EDIT:") -> SipEditScreen(investmentsViewModel, sipId = r.substringAfter(":"), onDone = { back() })
            r.startsWith("$ROUTE_SIP:") -> {
                val id = r.substringAfter(":")
                SipScreen(investmentsViewModel, sipId = id, onBack = { back() }, onEdit = { route = "$ROUTE_SIP_EDIT:$id" })
            }
            r == ROUTE_GOAL_NEW -> GoalEditScreen(planViewModel, goalId = null, onDone = { route = null })
            r.startsWith("$ROUTE_GOAL:") -> GoalEditScreen(planViewModel, goalId = r.substringAfter(":"), onDone = { route = null })
            r == ROUTE_BACKUP -> BackupScreen(backupViewModel, onBack = { route = null })
            r == ROUTE_GLANCE -> { LaunchedEffect(Unit) { glanceViewModel.refresh() }; GlanceScreen(glanceViewModel, onBack = { route = null }) }
            r == ROUTE_CLOUD -> CloudScreen(cloudViewModel, onBack = { route = null })
            r == ROUTE_PARTNER_PAGE -> PartnerPageScreen(partnerViewModel, onBack = { back() })
            r == ROUTE_PARTNER -> PartnerSettingsScreen(partnerViewModel, onBack = { back() }, onSignIn = { route = ROUTE_CLOUD })
            r == ROUTE_AI -> {
                val chats by aiChatViewModel.conversations.collectAsStateWithLifecycle()
                AiScreen(
                    aiViewModel,
                    onBack = { route = null },
                    onOpenReview = { id -> route = "$ROUTE_AI_REVIEW:$id" },
                    onOpenSees = { route = ROUTE_AI_SEES },
                    onOpenChat = { aiChatViewModel.open(null); route = ROUTE_AI_CHAT },
                    chats = chats,
                    onOpenConversation = { id -> aiChatViewModel.open(id); route = ROUTE_AI_CHAT },
                    onSignIn = { route = ROUTE_CLOUD },
                )
            }
            r == ROUTE_AI_CHAT -> AiChatScreen(
                aiChatViewModel,
                onBack = { back() },
                // The chat screen asks before deleting (D-44), so there is no Undo bar.
                onDeleted = { _, _ -> },
                onOpenSearch = { route = ROUTE_SEARCH },
                onSignIn = { route = ROUTE_CLOUD },
            )
            r.startsWith("$ROUTE_AI_REVIEW:") -> AiReviewScreen(
                aiViewModel,
                reviewId = r.substringAfter(":"),
                onBack = { back() },
                // The review screen asks before deleting (D-44), so there is no Undo bar.
                onDeleted = { back() },
            )
            r == ROUTE_AI_SEES -> AiSeesScreen(aiViewModel, onBack = { back() })
            r == ROUTE_RECURRING -> RecurringScreen(
                recurringViewModel,
                onBack = { route = null },
                onEdit = { id -> recurringViewModel.startEdit(id); recurringBack = ROUTE_RECURRING; route = ROUTE_RECURRING_EDIT },
            )
            r == ROUTE_RECURRING_EDIT -> RecurringEditScreen(recurringViewModel, onDone = { route = recurringBack })
            r.startsWith("$ROUTE_ENTRY_VIEW:") -> EntrySummaryScreen(
                summaryViewModel, entryId = r.substringAfter(":"),
                onBack = closeEntry,
                onEdit = { id -> route = "$ROUTE_ENTRY_EDIT:$id" },
                onOpenEntry = { id -> route = "$ROUTE_OPEN:$id" },
                onOpenHistory = { id -> route = "$ROUTE_ENTRY_HISTORY:$id" },
                onAddAgain = { id -> route = "$ROUTE_ENTRY_AGAIN:$id" },
                onOpenAccount = { id -> route = "$ROUTE_ACCOUNT:$id" },
                onSendBack = { id -> route = "$ROUTE_ENTRY_SEND_BACK:$id" },
            )
            // Sending a transfer back (spec 21.2): the same accounts the other way round. Saving goes back to where you were.
            r.startsWith("$ROUTE_ENTRY_SEND_BACK:") -> EntryScreen(
                entryViewModel, entryId = null, onSaved = afterSave, onClose = { back() }, sendBack = r.substringAfter(":"),
            )
            // Add again (spec 12.7): a new entry filled from this one, dated now. Saving goes back to where you were.
            r.startsWith("$ROUTE_ENTRY_AGAIN:") -> EntryScreen(
                entryViewModel, entryId = null, onSaved = afterSave, onClose = { back() }, copyOf = r.substringAfter(":"), addAnother = true,
            )
            // Edit returns to the summary, which shows the saved changes. Moving to Trash closes both.
            r.startsWith("$ROUTE_ENTRY_EDIT:") -> EntryScreen(
                entryViewModel, entryId = r.substringAfter(":"),
                onSaved = { saved ->
                    if (saved.action == com.darsh.expensetracker.feature.transactions.domain.HistoryAction.DELETE) afterSave(saved)
                    // Back to the summary when it was open; from the press-and-hold menu, back to the list.
                    else if ("$ROUTE_ENTRY_VIEW:${r.substringAfter(":")}" in Trail.decode(trailText).routes) route = "$ROUTE_ENTRY_VIEW:${r.substringAfter(":")}"
                    else back()
                },
                onClose = { back() },
                onAddRefund = { expenseId -> route = "$ROUTE_ENTRY_REFUND:$expenseId" },
                onOpenHistory = { id -> route = "$ROUTE_ENTRY_HISTORY:$id" },
                onMakeRecurring = makeRecurring,
            )
            r.startsWith("$ROUTE_ENTRY_HISTORY:") -> HistoryScreen(
                historyViewModel, entryId = r.substringAfter(":"),
                onBack = { back() },
                onRestored = afterSave,
            )
            r == ROUTE_TRASH -> TrashScreen(historyViewModel, onBack = { route = null })
            r == ROUTE_WHERE_IT_WENT -> WhereItWentScreen(
                listViewModel, onBack = { route = null }, onOpenEntry = { id -> route = "$ROUTE_OPEN:$id" },
                onOpenCategory = { id -> route = "$ROUTE_CATEGORY_PAGE:$id" },
            )
            // One page per category (spec 13.3).
            r.startsWith("$ROUTE_CATEGORY_PAGE:") -> {
                val id = r.substringAfter(":")
                CategoryScreen(
                    categoryPageViewModel, categoryId = id, onBack = { back() },
                    onOpenEntry = { e -> route = "$ROUTE_OPEN:$e" },
                    budget = { cat ->
                        CategoryBudget(
                            planViewModel, cat,
                            onOpen = { route = "$ROUTE_BUDGET:$cat" },
                            onSet = { planViewModel.startNew(cat); setTrail(Trail(), true); currentName = Screen.Plan.name },
                        )
                    },
                )
            }
            r == ROUTE_TEMPLATES -> TemplatesScreen(
                templatesViewModel, onBack = { route = null },
                onNew = { route = ROUTE_TEMPLATE_NEW },
                onEdit = { id -> route = "$ROUTE_TEMPLATE_EDIT:$id" },
                onWidgetButtons = { route = ROUTE_WIDGET_BUTTONS },
            )
            // A template made or changed on its own (spec 12.4).
            r == ROUTE_TEMPLATE_NEW || r.startsWith("$ROUTE_TEMPLATE_EDIT:") -> EntryScreen(
                entryViewModel, entryId = null, onSaved = { back() }, onClose = { back() },
                template = com.darsh.expensetracker.feature.transactions.ui.TemplateEdit(if (r == ROUTE_TEMPLATE_NEW) null else r.substringAfter(":")),
                onTemplateSaved = { back() },
            )
            r == ROUTE_WIDGET_BUTTONS -> WidgetButtonsScreen(templatesViewModel, onBack = { route = null })
            // A widget button whose template needs details (spec 12.4) opens Add entry filled from it.
            r.startsWith("$ROUTE_ENTRY_TEMPLATE:") -> EntryScreen(
                entryViewModel, entryId = null, onSaved = afterSave, onClose = { route = null }, fromTemplate = r.substringAfter(":"), addAnother = true,
            )
            r == ROUTE_SEARCH || r == ROUTE_FILTERS -> SearchScreen(
                searchViewModel,
                keyboard = r != ROUTE_FILTERS,
                onBack = { back() },
                onOpen = { id -> route = "$ROUTE_OPEN:$id" },
            )
            r.startsWith("$ROUTE_ENTRY_REFUND:") -> EntryScreen(
                entryViewModel, entryId = null, refundOf = r.substringAfter(":"), onSaved = afterSave, onClose = { route = null },
            )
            r == ROUTE_TAGS -> TagsScreen(tagsViewModel, onBack = { route = null })
            r.startsWith("${com.darsh.expensetracker.feature.reports.ui.ROUTE_YEAR_REVIEW}:") -> com.darsh.expensetracker.feature.reports.ui.YearReviewScreen(
                reportsViewModel, r.substringAfter(':').toIntOrNull() ?: java.time.LocalDate.now().year, onClose = { route = null },
            )
            r == ROUTE_CATEGORIES -> CategoriesScreen(
                viewModel = categoriesViewModel,
                onBack = { route = null },
                onAdd = { parentId -> route = "$ROUTE_CATEGORY_NEW:${parentId.orEmpty()}" },
                onEdit = { id -> route = "$ROUTE_CATEGORY_EDIT:$id" },
            )
            r.startsWith("$ROUTE_CATEGORY_NEW:") -> CategoryEditScreen(
                categoriesViewModel, categoryId = null, parentId = r.substringAfter(":").ifEmpty { null },
                onDone = { back() },
            )
            r.startsWith("$ROUTE_CATEGORY_EDIT:") -> CategoryEditScreen(
                categoriesViewModel, categoryId = r.substringAfter(":"), parentId = null,
                onDone = { back() },
            )
        }
    } else {

    // Back goes Home from any tab. On Home it isn't handled here, so the phone leaves the app.
    BackHandler(enabled = current != Screen.Home) {
        ShellNavigation.back(current, previousName?.let(Screen::valueOf))?.let { currentName = it.name }
    }

    Scaffold(
        topBar = {
            // See-through like the tab bar (D-33): the screen fades out as it scrolls up under the title.
            val top = MaterialTheme.colorScheme.background
            Column(
                Modifier.fillMaxWidth().background(
                    Brush.verticalGradient(0f to top, 0.6f to top.copy(alpha = 0.9f), 1f to top.copy(alpha = 0f)),
                ),
            ) {
                CenterAlignedTopAppBar(
                    title = { Text(titleOf(current)) },
                    actions = {
                        // Search on every tab (spec 12.6), hidden like the gear while the Home editor is open.
                        val editingHomeNow by listViewModel.editingHome.collectAsStateWithLifecycle()
                        val editing = current == Screen.Home && editingHomeNow
                        // Filters have their own button on Entries, so they aren't hidden inside search (spec 21.4).
                        if (current == Screen.Transactions) {
                            IconButton(onClick = { searchViewModel.openFilters(true); route = ROUTE_FILTERS }, modifier = androidx.compose.ui.Modifier.testTag("top-filter")) {
                                AppIconView(AppIcon.Filter, contentDescription = "Filters")
                            }
                        }
                        if (current != Screen.Settings && !editing) {
                            IconButton(onClick = { searchViewModel.openFilters(false); route = ROUTE_SEARCH }, modifier = androidx.compose.ui.Modifier.testTag("top-search")) {
                                AppIconView(AppIcon.Search, contentDescription = "Search")
                            }
                        }
                        if (current == Screen.Home && !editing) {
                            IconButton(onClick = { previousName = currentName; currentName = Screen.Settings.name }) {
                                AppIconView(AppIcon.Settings, contentDescription = "Settings")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
                )
                // Ten years of made-up data is open (spec 9.5), so it's never mistaken for real money.
                if (com.darsh.expensetracker.core.database.testdata.TestData.isOn(androidx.compose.ui.platform.LocalContext.current)) {
                    Text(
                        "Test data · sync, AI and backup are off",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                            .background(MaterialTheme.colorScheme.errorContainer, androidx.compose.foundation.shape.RoundedCornerShape(50))
                            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                    )
                }
                Spacer(Modifier.height(Spacing.md))
            }
        },
        floatingActionButton = {
            // The "+" buttons give a small tap vibration too (D-64).
            val fabHaptics = LocalHaptics.current
            // The "+" for a new entry, on Home and Transactions (spec 2.4).
            if (current == Screen.Home || current == Screen.Transactions) {
                FloatingActionButton(onClick = { fabHaptics.perform(Feel.TAP); route = ROUTE_ENTRY_NEW }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) { AppIconView(AppIcon.Add, "Add entry") }
            }
            if (current == Screen.People) {
                FloatingActionButton(onClick = { fabHaptics.perform(Feel.TAP); route = ROUTE_PERSON_NEW }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) { AppIconView(AppIcon.PersonAdd, "Add person") }
            }
        },
        bottomBar = {
            if (current != Screen.Settings) {
                // A see-through tab bar like Spotify's (D-31): the screen fades out behind it, with no line on top.
                // The chosen tab shows a filled icon and bold name, with no coloured highlight.
                val bg = MaterialTheme.colorScheme.background
                Column(
                    Modifier.fillMaxWidth().background(
                        Brush.verticalGradient(0f to bg.copy(alpha = 0f), 0.3f to bg.copy(alpha = 0.85f), 0.5f to bg.copy(alpha = 0.97f), 1f to bg),
                    ),
                ) {
                    Spacer(Modifier.height(20.dp))
                    val haptics = LocalHaptics.current
                    NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
                        Screen.tabs.forEach { tab ->
                            val chosen = tab == current
                            NavigationBarItem(
                                selected = chosen,
                                // A small tick when you change tab (D-62).
                                onClick = { if (!chosen) haptics.perform(Feel.TICK); currentName = tab.name },
                                icon = { AppIconView(iconOf(tab, chosen), contentDescription = null) },
                                label = { NavLabel(titleOf(tab), bold = chosen) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        // The screens run under the see-through top and tab bars; each starts after LocalTopBarSpace and ends with BottomBarSpace.
        CompositionLocalProvider(
            LocalBottomBarSpace provides padding.calculateBottomPadding(),
            LocalTopBarSpace provides padding.calculateTopPadding(),
        ) {
        Box(Modifier.fillMaxSize()) {
          Crossfade(current, animationSpec = tween(ScreenMotion.TAB_MS), label = "tabs") { tab ->
          tabState.SaveableStateProvider(tab.name) {
            when (tab) {
                Screen.Settings -> SettingsScreen(viewModel, onOpenCategories = { route = ROUTE_CATEGORIES }, onOpenTags = { route = ROUTE_TAGS }, onOpenTrash = { route = ROUTE_TRASH }, onOpenBackup = { route = ROUTE_BACKUP }, onOpenGlance = { route = ROUTE_GLANCE }, onOpenCloud = { route = ROUTE_CLOUD }, onOpenPartner = { route = ROUTE_PARTNER }, onOpenHomeLayout = { listViewModel.setEditingHome(true); currentName = Screen.Home.name }, onOpenWidgetButtons = { route = ROUTE_WIDGET_BUTTONS }, notificationsAllowed = notificationsAllowed, onAllowNotifications = askForNotifications)
                Screen.Home -> {
                  val homeScroll = rememberScrollState()
                  val editingHome by listViewModel.editingHome.collectAsStateWithLifecycle()
                  // Back leaves the Home editor (spec 11.2).
                  BackHandler(enabled = editingHome) { listViewModel.setEditingHome(false) }
                  Column(Modifier.verticalScroll(homeScroll)) {
                    HomeContent(
                        viewModel = listViewModel,
                        onOpenAccounts = { route = ROUTE_ACCOUNTS },
                        onOpenAccount = { a -> route = if (a.type == "CREDIT_CARD") "$ROUTE_CARD:${a.id}" else "$ROUTE_ACCOUNT:${a.id}" },
                        onOpenEntry = { id -> route = "$ROUTE_OPEN:$id" },
                        onSeeAll = { currentName = Screen.Transactions.name },
                        onOpenWhereItWent = { route = ROUTE_WHERE_IT_WENT },
                        onOpenCategory = { id -> route = "$ROUTE_CATEGORY_PAGE:$id" },
                        onOpenReports = { if (!listViewModel.editingHome.value) currentName = Screen.Reports.name },
                        onAddForDay = { day -> route = "$ROUTE_ENTRY_DAY:$day" },
                        onAddEntry = { route = ROUTE_ENTRY_NEW },
                        onSendBack = { id -> route = "$ROUTE_ENTRY_SEND_BACK:$id" },
                        onMarkTransfers = { route = ROUTE_MARK_TRANSFERS },
                        afterLatest = {
                            com.darsh.expensetracker.feature.reports.ui.YearReviewHomeLine(reportsViewModel) { y ->
                                route = "${com.darsh.expensetracker.feature.reports.ui.ROUTE_YEAR_REVIEW}:$y"
                            }
                        },
                        scroll = homeScroll,
                        otherCards = run {
                            // In the Home editor, taps on cards do nothing (spec 11.2).
                            val go: (() -> Unit) -> () -> Unit = { action -> { if (!listViewModel.editingHome.value) action() } }
                            mapOf<HomeCard, @Composable (HomeOptions) -> Unit>(
                                HomeCard.SAFE to { o ->
                                    SafeToSpendCard(planViewModel, showHint = o.safeShowHint, showPerDay = o.safeShowPerDay, showTiles = o.safeShowTiles,
                                        canOpen = { !listViewModel.editingHome.value })
                                },
                                HomeCard.UPCOMING to { o ->
                                    UpcomingPreview(planViewModel, onOpen = { r -> if (!listViewModel.editingHome.value) route = r },
                                        onSeeAll = go { currentName = Screen.Plan.name }, days = o.upcomingDays, count = o.upcomingCount, canOpen = { !listViewModel.editingHome.value })
                                },
                                HomeCard.BUDGETS to { o ->
                                    BudgetsHomeCard(planViewModel, o.budgetsOnlyAlerting, showAmounts = o.budgetsShowAmounts, onOpen = go { currentName = Screen.Plan.name }, canOpen = { !listViewModel.editingHome.value })
                                },
                                HomeCard.GOALS to { o -> GoalsHomeCard(planViewModel, showAmounts = o.goalsShowAmounts, onOpen = go { currentName = Screen.Plan.name }, canOpen = { !listViewModel.editingHome.value }) },
                                HomeCard.PEOPLE to { o ->
                                    PeopleHomeCard(peopleViewModel, showTotals = o.peopleShowTotals, showTop = o.peopleShowTop,
                                        onOpen = go { currentName = Screen.People.name },
                                        onOpenPerson = { id -> if (!listViewModel.editingHome.value) route = "$ROUTE_PERSON:$id" }, canOpen = { !listViewModel.editingHome.value })
                                },
                            )
                        },
                    )
                  }
                }
                Screen.Transactions -> {
                    val safe by planViewModel.safeToSpend.collectAsStateWithLifecycle()
                    var showSafeSheet by remember { mutableStateOf(false) }
                    // The same accounts as Home: all combined, or only the ones picked (spec 15.1).
                    val safePicked by planViewModel.safePicked.collectAsStateWithLifecycle()
                    val chosen = safe?.let { com.darsh.expensetracker.feature.planning.domain.SafeChoice.chosen(it, safePicked) }
                    TransactionsScreen(
                        viewModel = listViewModel,
                        onAdd = { route = ROUTE_ENTRY_NEW },
                        onOpen = { id -> route = "$ROUTE_OPEN:$id" },
                        safeToSpendPaise = chosen?.totalPaise,
                        onOpenReports = { currentName = Screen.Reports.name },
                        onSafeToSpend = { showSafeSheet = true },
                        safeNames = chosen?.let { com.darsh.expensetracker.feature.planning.domain.SafeChoice.names(it) },
                    )
                    // Safe to spend from the Entries tile: the same sheet as Home (D-72).
                    if (showSafeSheet) safe?.let { com.darsh.expensetracker.feature.planning.ui.SafeToSpendSheet(it, safePicked, onPick = planViewModel::pickSafeAccount, onClose = { showSafeSheet = false }) }
                }
                Screen.People -> PeopleContent(peopleViewModel, onOpen = { id -> route = "$ROUTE_PERSON:$id" }, onOpenEvents = { route = ROUTE_EVENTS }, onAdd = { route = ROUTE_PERSON_NEW }, top = { PartnerPeopleRow(partnerViewModel, onOpen = { route = ROUTE_PARTNER_PAGE }) })
                Screen.Reports -> ReportsScreen(
                    reportsViewModel,
                    onOpenEntry = { id -> route = "$ROUTE_OPEN:$id" },
                    top = { AiEntryCard(onOpen = { route = ROUTE_AI }) },
                    onOpenCategoryPage = { id -> route = "$ROUTE_CATEGORY_PAGE:$id" },
                    onOpenYearReview = { y -> route = "${com.darsh.expensetracker.feature.reports.ui.ROUTE_YEAR_REVIEW}:$y" },
                )
                Screen.Plan -> PlanScreen(
                    planViewModel,
                    onOpenBudget = { id -> route = "$ROUTE_BUDGET:${id ?: BudgetRepository.ALL}" },
                    onAddGoal = { route = ROUTE_GOAL_NEW },
                    onOpenGoal = { id -> route = "$ROUTE_GOAL:$id" },
                    onOpenRoute = { r -> route = r },
                    // Things you use, moved out of Settings (spec 12.6).
                    top = {
                        MoneyShortcuts(
                            listOf(
                                MoneyShortcut("Accounts", AppIcon.Bank) { route = ROUTE_ACCOUNTS },
                                MoneyShortcut("Subscriptions", AppIcon.Subscription) { route = ROUTE_SUBSCRIPTIONS },
                                MoneyShortcut("Income", AppIcon.Income) { route = ROUTE_INCOME },
                                MoneyShortcut("Investments", AppIcon.Investment) { route = ROUTE_INVESTMENTS },
                                MoneyShortcut("Recurring", AppIcon.Repeat) { route = ROUTE_RECURRING },
                                MoneyShortcut("Templates", AppIcon.Template) { route = ROUTE_TEMPLATES },
                            ),
                        )
                    },
                )
            }
          }
          }
        }
        }
    }
    }
    }
        // Choosing many entries (spec 13.8): the bars sit over the screen.
    if (selection.selecting) {
        // Back stops choosing first, without changing anything.
        BackHandler { selection.stop(); selectManyViewModel.clearLine() }
        SelectManyBars(selectManyViewModel, selection)
    }
    }
}
}

/** How one screen gives way to the next (spec 9.6). */
private object ScreenMotion {
    const val MS = 250
    const val TAB_MS = 180

    fun between(from: String?, to: String?, wentBack: Boolean): ContentTransform {
        // The trail says which way you went (spec 12.5): further in slides in, back slides out.
        val back = to == null || wentBack
        val deeper = from == null || !back
        val spec = tween<IntOffset>(MS)
        return when {
            deeper && !back -> (slideInHorizontally(spec) { it / 3 } + fadeIn(tween(MS))) togetherWith fadeOut(tween(MS / 2))
            back -> fadeIn(tween(MS)) togetherWith (slideOutHorizontally(spec) { it / 3 } + fadeOut(tween(MS)))
            else -> fadeIn(tween(MS)) togetherWith fadeOut(tween(MS / 2))
        }
    }
}

private const val ROUTE_ACCOUNTS = "accounts"
private const val ROUTE_ACCOUNT_NEW = "account_new"
private const val ROUTE_ACCOUNT_EDIT = "account_edit"
private const val ROUTE_ACCOUNT = "account"
private const val ROUTE_CATEGORY_PAGE = "category_page"
private const val ROUTE_ACCOUNT_FIX = "account_fix"
private const val ROUTE_FIX_EDIT = "fix_edit"
private const val ROUTE_ENTRY_ACCOUNT = "entry_account"
private const val ROUTE_ENTRY_TRANSFER = "entry_transfer"
private const val ROUTE_ENTRY_DAY = "entry_day"
private const val ROUTE_CARD = "card"
private const val ROUTE_PAY_CARD = "pay_card"
private const val ROUTE_CATEGORIES = "categories"
private const val ROUTE_TAGS = "tags"
private const val ROUTE_ENTRY_NEW = "entry_new"
private const val ROUTE_ENTRY_PREFILL = "entry_prefill"
private const val ROUTE_ENTRY_EDIT = "entry_edit"
private const val ROUTE_ENTRY_VIEW = "entry_view"
private const val ROUTE_ENTRY_AGAIN = "entry_again"
private const val ROUTE_WHERE_IT_WENT = "where_it_went"
private const val ROUTE_ENTRY_REFUND = "entry_refund"
private const val ROUTE_ENTRY_SEND_BACK = "entry_send_back"
private const val ROUTE_MARK_TRANSFERS = "mark_transfers"
private const val ROUTE_ENTRY_HISTORY = "entry_history"
private const val ROUTE_TRASH = "trash"
private const val ROUTE_SEARCH = "search"
private const val ROUTE_FILTERS = "search_filters"
private const val ROUTE_TEMPLATES = "templates"
private const val ROUTE_TEMPLATE_NEW = "template_new"
private const val ROUTE_TEMPLATE_EDIT = "template_edit"
private const val ROUTE_WIDGET_BUTTONS = "widget_buttons"
// Matches WidgetActions.ROUTE_ENTRY_TEMPLATE, which a widget button opens.
private const val ROUTE_ENTRY_TEMPLATE = "entry_template"
private const val ROUTE_RECURRING = "recurring"
private const val ROUTE_BACKUP = "backup"
private const val ROUTE_GLANCE = "glance"
private const val ROUTE_CLOUD = "cloud"
private const val ROUTE_PARTNER = "partner"
private const val ROUTE_PARTNER_PAGE = "partner_page"
private const val ROUTE_RECURRING_EDIT = "recurring_edit"
private const val ROUTE_ENTRY_RULE = "entry_rule"
private const val ROUTE_CATEGORY_NEW = "category_new"
private const val ROUTE_CATEGORY_EDIT = "category_edit"
private const val ROUTE_PERSON_NEW = "person_new"
private const val ROUTE_PERSON_EDIT = "person_edit"
private const val ROUTE_PERSON = "person"
private const val ROUTE_SETTLE_NEW = "settle_new"
private const val ROUTE_SETTLE_EDIT = "settle_edit"
private const val ROUTE_OPEN = "open"
private const val ROUTE_LOAN_NEW = "loan_new"
private const val ROUTE_EVENTS = "events"
private const val ROUTE_EVENT_NEW = "event_new"
private const val ROUTE_EVENT_BILL = "event_bill"
private const val ROUTE_EVENT_EDIT = "event_edit"
private const val ROUTE_EVENT = "event"
private const val ROUTE_EVENT_SHARE = "event_share"
private const val ROUTE_SETTLE_EVENT = "settle_event"
private const val ROUTE_REMIND = "remind"
private const val ROUTE_SUBSCRIPTIONS = "subscriptions"
private const val ROUTE_INCOME = "income"
private const val ROUTE_INCOME_SALARY = "income_salary"
private const val ROUTE_SUBSCRIPTION_NEW = "subscription_new"
// These two match SubscriptionRepository.ROUTE and ROUTE_PAY, which notifications open.
private const val ROUTE_SUBSCRIPTION = "subscription"
private const val ROUTE_SUB_PAY = "sub_pay"
// Match RecurringUpcoming.ROUTE_PAY and InvestmentRepository.ROUTE_PAY: the Paid button on Coming up (spec 14.3).
private const val ROUTE_RULE_PAY = "rule_pay"
private const val ROUTE_SIP_PAY = "sip_pay"
// Matches BudgetRepository.ROUTE, which budget alerts open.
private const val ROUTE_BUDGET = "budget"
private const val ROUTE_GOAL_NEW = "goal_new"
private const val ROUTE_GOAL = "goal"
private const val ROUTE_INVESTMENTS = "investments"
// Matches RecurringUpcoming.ROUTE: the upcoming list opens a recurring rule.
private const val ROUTE_RECURRING_RULE = "recurring_rule"
private const val ROUTE_FUND_NEW = "fund_new"
private const val ROUTE_FUND = "fund"
private const val ROUTE_SIP_NEW = "sip_new"
private const val ROUTE_SIP_EDIT = "sip_edit"
// Matches InvestmentRepository.ROUTE, which SIP notifications open.
private const val ROUTE_SIP = "sip"
private const val ROUTE_AI_SEES = "ai_sees"
private const val ROUTE_AI = "ai"
private const val ROUTE_AI_REVIEW = "ai_review"
private const val ROUTE_AI_CHAT = "ai_chat"

/** Where the back button goes from a screen opened on top of the tabs. */
private fun parentOf(route: String): String? = when {
    route == ROUTE_ACCOUNTS -> null
    route == ROUTE_ACCOUNT_NEW || route.startsWith("$ROUTE_ACCOUNT_EDIT:") || route.startsWith("$ROUTE_CARD:") || route.startsWith("$ROUTE_ACCOUNT:") -> ROUTE_ACCOUNTS
    route.startsWith("$ROUTE_ENTRY_ACCOUNT:") || route.startsWith("$ROUTE_ENTRY_TRANSFER:") || route.startsWith("$ROUTE_ACCOUNT_FIX:") -> "$ROUTE_ACCOUNT:${route.substringAfter(":")}"
    route == ROUTE_INCOME_SALARY -> ROUTE_INCOME
    route == ROUTE_FUND_NEW || route.startsWith("$ROUTE_FUND:") || route == ROUTE_SIP_NEW -> ROUTE_INVESTMENTS
    route.startsWith("$ROUTE_SIP_EDIT:") -> "$ROUTE_SIP:${route.substringAfter(":")}"
    route.startsWith("$ROUTE_SIP:") -> ROUTE_INVESTMENTS
    route == ROUTE_SUBSCRIPTION_NEW || route.startsWith("$ROUTE_SUBSCRIPTION:") -> ROUTE_SUBSCRIPTIONS
    route.startsWith("$ROUTE_SUB_PAY:") -> "$ROUTE_SUBSCRIPTION:${route.substringAfter(":")}"
    route.startsWith("$ROUTE_PAY_CARD:") -> "$ROUTE_CARD:${route.substringAfter(":").substringBefore(":")}"
    route.startsWith("$ROUTE_ENTRY_HISTORY:") -> "$ROUTE_ENTRY_VIEW:${route.substringAfter(":")}"
    route.startsWith("$ROUTE_ENTRY_EDIT:") -> "$ROUTE_ENTRY_VIEW:${route.substringAfter(":")}"
    route.startsWith("$ROUTE_CATEGORY_NEW:") || route.startsWith("$ROUTE_CATEGORY_EDIT:") -> ROUTE_CATEGORIES
    route == ROUTE_TEMPLATE_NEW || route.startsWith("$ROUTE_TEMPLATE_EDIT:") -> ROUTE_TEMPLATES
    route.startsWith("$ROUTE_PERSON_EDIT:") -> "$ROUTE_PERSON:${route.substringAfter(":")}"
    route.startsWith("$ROUTE_AI_REVIEW:") || route == ROUTE_AI_SEES || route == ROUTE_AI_CHAT -> ROUTE_AI
    route.startsWith("$ROUTE_SETTLE_NEW:") -> "$ROUTE_PERSON:${route.substringAfter(":")}"
    route.startsWith("$ROUTE_EVENT_EDIT:") || route.startsWith("$ROUTE_EVENT_BILL:") || route.startsWith("$ROUTE_EVENT_SHARE:") -> "$ROUTE_EVENT:${route.substringAfter(":")}"
    route.startsWith("$ROUTE_SETTLE_EVENT:") -> "$ROUTE_EVENT:${route.substringAfter(":").substringAfter(":")}"
    route.startsWith("$ROUTE_EVENT:") || route == ROUTE_EVENT_NEW -> ROUTE_EVENTS
    route.startsWith("$ROUTE_REMIND:") -> route.substringAfter(":").split(":").let { (p, e) -> if (e.isNotEmpty()) "$ROUTE_EVENT:$e" else "$ROUTE_PERSON:$p" }
    else -> null
}

private fun titleOf(screen: Screen) = when (screen) {
    Screen.Home -> "Home"
    Screen.Transactions -> "Entries"
    Screen.People -> "People"
    Screen.Plan -> "Plan"
    Screen.Reports -> "Reports"
    Screen.Settings -> "Settings"
}

private fun iconOf(screen: Screen, chosen: Boolean = false): AppIcon = when (screen) {
    Screen.Home -> if (chosen) AppIcon.NavHomeOn else AppIcon.NavHome
    Screen.Transactions -> if (chosen) AppIcon.NavEntriesOn else AppIcon.NavEntries
    Screen.People -> if (chosen) AppIcon.NavPeopleOn else AppIcon.NavPeople
    Screen.Plan -> if (chosen) AppIcon.NavPlanOn else AppIcon.NavPlan
    Screen.Reports -> if (chosen) AppIcon.NavReportsOn else AppIcon.NavReports
    Screen.Settings -> AppIcon.Settings
}

/** Lets AppShell keep writing `route = ...` while the trail decides what that means (spec 12.5). */
private class RouteSetter(private val get: () -> String?, private val set: (String?) -> Unit) {
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): String? = get()
    operator fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: String?) = set(value)
}
