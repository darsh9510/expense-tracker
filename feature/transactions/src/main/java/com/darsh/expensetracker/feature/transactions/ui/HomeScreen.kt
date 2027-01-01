package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.designsystem.LocalTopBarSpace
import com.darsh.expensetracker.core.designsystem.BottomBarSpace
import com.darsh.expensetracker.feature.transactions.domain.Income
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.ProgressLine
import com.darsh.expensetracker.core.designsystem.StatTile
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.SendBack
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.HomeSheet
import com.darsh.expensetracker.core.designsystem.SummaryCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import java.time.YearMonth
import com.darsh.expensetracker.core.common.HomeCard
import com.darsh.expensetracker.core.common.HomeLayout
import com.darsh.expensetracker.core.common.HomeOptions
import com.darsh.expensetracker.core.common.HomePeriod
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import java.time.format.DateTimeFormatter

/**
 * Home (spec 2.13), in look C (spec 9.6b), drawn from your Home layout (spec 11.2): each card you turned on, in your
 * order, showing the fields you picked. Cards from other features (Safe to spend, Coming up, Budgets, People, Goals)
 * come in [otherCards]. Hold any card, or tap Customize Home, to open the live editor. Meant to sit inside a column
 * that scrolls with [scroll].
 */
@Composable
fun HomeContent(
    viewModel: ListViewModel,
    onOpenAccounts: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onSeeAll: () -> Unit,
    /** Opens the Where it went page with every category (spec 10.4 item 4). */
    onOpenWhereItWent: () -> Unit = {},
    /** Your salary as a line under the income total (spec 4.7). */
    showIncomeLines: Boolean = true,
    /** Cards from other features, drawn with Home's options (spec 11.2). */
    otherCards: Map<HomeCard, @Composable (HomeOptions) -> Unit> = emptyMap(),
    /** The scroll of the column Home sits in, so a dragged card can scroll the page (spec 11.2). */
    scroll: ScrollState? = null,
    /** Opens one account's page, or a credit card's page (spec 13.1). */
    onOpenAccount: (AccountWithBalance) -> Unit = { onOpenAccounts() },
    /** Opens one category's page (spec 13.3). */
    onOpenCategory: (String) -> Unit = { onOpenWhereItWent() },
    /** Opens Reports, from the "compared with last month" line (spec 13.4). */
    onOpenReports: () -> Unit = {},
    /** Opens Add entry dated on a missed day, "yyyy-MM-dd" (spec 13.7). */
    onAddForDay: (String) -> Unit = {},
    /** Opens Add entry, from the empty Latest card (issue 162). */
    onAddEntry: () -> Unit = {},
    /** A line under Latest from another feature: the year in review in January (spec 18.5). */
    afterLatest: @Composable () -> Unit = {},
    /** Send back (spec 21.2): opens the transfer the other way round. */
    onSendBack: (String) -> Unit = {},
    /** Opens every transfer, to mark earlier ones (spec 21.2). */
    onMarkTransfers: () -> Unit = {},
) {
    val layout by viewModel.homeLayout.collectAsStateWithLifecycle()
    val editing by viewModel.editingHome.collectAsStateWithLifecycle()
    val grey = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Spacer(Modifier.height(LocalTopBarSpace.current))
        // Grey cards in Home's usual shape until the layout is read (spec 17.5).
        val home = layout ?: run {
            com.darsh.expensetracker.core.designsystem.LoadingCard(180.dp)
            com.darsh.expensetracker.core.designsystem.LoadingCard(96.dp)
            com.darsh.expensetracker.core.designsystem.LoadingCard(96.dp)
            return@Column
        }
        // In the editor, taps on a card do nothing, so moving cards never opens a page by mistake.
        val open: (() -> Unit) -> () -> Unit = { action -> { if (!viewModel.editingHome.value) action() } }
        val draw: @Composable (HomeCard, HomeOptions) -> Unit = { card, o ->
            when (card) {
                HomeCard.TOTALS -> TotalsCard(viewModel, o, showIncomeLines, open(onOpenReports))
                HomeCard.WHERE -> WhereCard(viewModel, o, open(onOpenWhereItWent), onOpenCategory = { id -> open { onOpenCategory(id) }() })
                HomeCard.ACCOUNTS -> AccountsCard(viewModel, o, open(onOpenAccounts), onOpenAccount = { a -> open { onOpenAccount(a) }() }, canOpen = { !viewModel.editingHome.value })
                HomeCard.SEND_BACK -> SendBackCard(viewModel, editing, onOpenEntry, onSendBack, onMarkTransfers)
                HomeCard.LATEST -> {
                    LatestCard(viewModel, o, { id -> if (!viewModel.editingHome.value) onOpenEntry(id) }, open(onSeeAll), open(onAddEntry))
                    if (o.showStreak) StreakLine(viewModel)
                    if (!editing) afterLatest()
                }
                else -> otherCards[card]?.invoke(o)
            }
        }
        if (editing) {
            HomeEditor(viewModel, home, scroll, draw)
        } else {
            // To send back is there only while something is marked (spec 21.2).
            val toSendBack by viewModel.toSendBack.collectAsStateWithLifecycle()
            val cards = home.visible().filter { it != HomeCard.SEND_BACK || toSendBack.isNotEmpty() }
            if (home.options.showCatchUp) CatchUpLine(viewModel, onAddForDay)
            if (cards.isEmpty()) {
                AppCard {
                    Column(Modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Home is empty", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { viewModel.setEditingHome(true) }, modifier = Modifier.padding(top = Spacing.sm)) { Text("Customize Home") }
                    }
                }
            }
            cards.forEach { card ->
                Column(Modifier.onHold { viewModel.setEditingHome(true) }, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    draw(card, home.options)
                }
            }
            if (cards.isNotEmpty()) {
                TextButton(onClick = { viewModel.setEditingHome(true) }, modifier = Modifier.align(Alignment.CenterHorizontally).testTag("customize-home")) {
                    AppIconView(AppIcon.Edit, null, modifier = Modifier.size(18.dp))
                    Text("Customize Home", Modifier.padding(start = Spacing.sm), color = grey)
                }
            }
        }
        BottomBarSpace()
    }
}

/** Calls [action] when a finger rests on this without moving or lifting (a hold), without taking taps from what's inside. */
private fun Modifier.onHold(action: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var ended = false
        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation(); ended = true }
        if (!ended) action()
    }
}

/**
 * The live editor (spec 11.2): every card as it really looks, hidden ones faded. Hold a card and drag it up or down;
 * the switch shows or hides it, and the chips under its name choose what it shows. Every change is saved at once.
 */
@Composable
private fun HomeEditor(viewModel: ListViewModel, home: HomeLayout, scroll: ScrollState?, draw: @Composable (HomeCard, HomeOptions) -> Unit) {
    val heights = remember { mutableStateMapOf<HomeCard, Int>() }
    var dragging by remember { mutableStateOf<HomeCard?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var fingerY by remember { mutableFloatStateOf(0f) }
    var resetting by remember { mutableStateOf(false) }
    val tops = remember { mutableStateMapOf<HomeCard, Float>() }
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize.height.toFloat()
    val edge = with(density) { 140.dp.toPx() }
    val gap = with(density) { Spacing.sm.roundToPx() }
    val order = home.cards.map { it.card }
    fun heightsList() = order.map { (heights[it] ?: 0) + gap }

    // While a card is held near the top or bottom of the screen, the page scrolls and the card goes with it.
    LaunchedEffect(dragging) {
        if (dragging == null || scroll == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val step = when {
                fingerY < edge -> -18f
                fingerY > window - edge -> 18f
                else -> 0f
            }
            if (step != 0f) dragY += scroll.scrollBy(step)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Customize Home", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = { resetting = true }) { Text("Reset") }
        Button(onClick = { viewModel.setEditingHome(false) }, modifier = Modifier.testTag("home-edit-done")) { Text("Done") }
    }
    Text(
        "Hold a card and drag it up or down. Tap the chips under a card's name to choose what it shows.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val from = dragging?.let(order::indexOf) ?: -1
    val target = if (from >= 0) HomeLayout.dropIndex(heightsList(), from, dragY) else -1
    val draggedHeight = dragging?.let { (heights[it] ?: 0) + gap }?.toFloat() ?: 0f

    home.cards.forEachIndexed { index, setting ->
        val card = setting.card
        val isDragged = card == dragging
        val shift = when {
            dragging == null || isDragged -> 0f
            index in (from + 1)..target -> -draggedHeight
            index in target until from -> draggedHeight
            else -> 0f
        }
        val haptics = com.darsh.expensetracker.core.designsystem.LocalHaptics.current
        Column(
            Modifier
                .onGloballyPositioned { heights[card] = it.size.height; if (!isDragged) tops[card] = it.positionInRoot().y }
                .zIndex(if (isDragged) 1f else 0f)
                .graphicsLayer { translationY = if (isDragged) dragY else shift }
                .then(if (isDragged) Modifier.shadow(8.dp, MaterialTheme.shapes.large) else Modifier)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large)
                .pointerInput(card, home) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { at -> haptics.perform(com.darsh.expensetracker.core.common.Feel.LONG_PRESS); dragging = card; dragY = 0f; fingerY = (tops[card] ?: 0f) + at.y },
                        onDrag = { change, amount -> change.consume(); dragY += amount.y; fingerY += amount.y },
                        onDragEnd = {
                            haptics.perform(com.darsh.expensetracker.core.common.Feel.DROP)
                            val start = order.indexOf(card)
                            val to = HomeLayout.dropIndex(heightsList(), start, dragY)
                            if (to != start) viewModel.saveHomeLayout(home.move(card, to))
                            dragging = null; dragY = 0f
                        },
                        onDragCancel = { dragging = null; dragY = 0f },
                    )
                }
                .padding(Spacing.sm)
                .testTag("home-edit-${card.key}"),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(AppIcon.DragHandle, "Hold to move ${card.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(card.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = Spacing.sm))
                Text(if (setting.shown) "Shown" else "Hidden", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = Spacing.sm))
                androidx.compose.material3.Switch(
                    checked = setting.shown,
                    onCheckedChange = { haptics.perform(com.darsh.expensetracker.core.common.Feel.TAP); viewModel.saveHomeLayout(home.withShown(card, it)) },
                    modifier = Modifier.testTag("home-show-${card.key}"),
                )
            }
            CardFields(card, home, viewModel)
            Column(
                Modifier.alpha(if (setting.shown) 1f else 0.35f),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) { draw(card, home.options) }
        }
    }
    if (resetting) {
        AlertDialog(
            onDismissRequest = { resetting = false },
            title = { Text("Reset Home to the default?") },
            confirmButton = { TextButton(onClick = { viewModel.saveHomeLayout(HomeLayout.DEFAULT); resetting = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { resetting = false }) { Text("Cancel") } },
        )
    }
}

/** The chips that choose what one card shows, right under its name in the editor (spec 11.2). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardFields(card: HomeCard, home: HomeLayout, viewModel: ListViewModel) {
    val o = home.options
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    fun save(change: (HomeOptions) -> HomeOptions) = viewModel.saveHomeLayout(home.withOptions(change))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        @Composable fun chip(label: String, on: Boolean, tap: () -> Unit) =
            FilterChip(selected = on, onClick = tap, label = { Text(label) })
        when (card) {
            HomeCard.SAFE -> {
                chip("Per day", o.safeShowPerDay) { save { it.copy(safeShowPerDay = !it.safeShowPerDay) } }
                chip("Cash and cards", o.safeShowTiles) { save { it.copy(safeShowTiles = !it.safeShowTiles) } }
                chip("How it's worked out", o.safeShowHint) { save { it.copy(safeShowHint = !it.safeShowHint) } }
            }
            HomeCard.TOTALS -> {
                HomeOptions.TOTALS_PERIODS.forEach { p -> chip(p.label, o.totalsPeriod == p) { save { it.copy(totalsPeriod = p) } } }
                chip("Spent", o.totalsShowSpent) { save { it.copy(totalsShowSpent = !it.totalsShowSpent) } }
                chip("Earned", o.totalsShowEarned) { save { it.copy(totalsShowEarned = !it.totalsShowEarned) } }
                chip("Salary", o.showSalary) { save { it.copy(showSalary = !it.showSalary) } }
                chip("Vs last month", o.totalsShowCompare) { save { it.copy(totalsShowCompare = !it.totalsShowCompare) } }
                chip("Missed days", o.showCatchUp) { save { it.copy(showCatchUp = !it.showCatchUp) } }
            }
            HomeCard.WHERE -> {
                HomeOptions.WHERE_COUNTS.forEach { n -> chip("Top $n", o.whereCount == n) { save { it.copy(whereCount = n) } } }
                HomeOptions.WHERE_PERIODS.forEach { p -> chip(p.label, o.wherePeriod == p) { save { it.copy(wherePeriod = p) } } }
                chip("Bars", o.whereShowBars) { save { it.copy(whereShowBars = !it.whereShowBars) } }
                chip("Amounts", o.whereShowAmounts) { save { it.copy(whereShowAmounts = !it.whereShowAmounts) } }
                chip("Running ahead", o.whereShowAhead) { save { it.copy(whereShowAhead = !it.whereShowAhead) } }
            }
            HomeCard.UPCOMING -> {
                HomeOptions.UPCOMING_DAYS.forEach { d -> chip("$d days", o.upcomingDays == d) { save { it.copy(upcomingDays = d) } } }
                HomeOptions.UPCOMING_COUNTS.forEach { n -> chip("$n bills", o.upcomingCount == n) { save { it.copy(upcomingCount = n) } } }
            }
            HomeCard.ACCOUNTS -> {
                accounts.forEach { a ->
                    val on = a.id !in o.hiddenAccounts
                    chip(a.name, on) { save { it.copy(hiddenAccounts = if (on) it.hiddenAccounts + a.id else it.hiddenAccounts - a.id) } }
                }
                chip("Card bills", o.showCardLines) { save { it.copy(showCardLines = !it.showCardLines) } }
                chip("Total", o.showAccountsTotal) { save { it.copy(showAccountsTotal = !it.showAccountsTotal) } }
            }
            HomeCard.LATEST -> {
                HomeOptions.LATEST_COUNTS.forEach { n -> chip("$n entries", o.latestCount == n) { save { it.copy(latestCount = n) } } }
                chip("Days in a row", o.showStreak) { save { it.copy(showStreak = !it.showStreak) } }
            }
            HomeCard.BUDGETS -> {
                chip("All", !o.budgetsOnlyAlerting) { save { it.copy(budgetsOnlyAlerting = false) } }
                chip("Past an alert", o.budgetsOnlyAlerting) { save { it.copy(budgetsOnlyAlerting = true) } }
                chip("Amounts", o.budgetsShowAmounts) { save { it.copy(budgetsShowAmounts = !it.budgetsShowAmounts) } }
            }
            HomeCard.PEOPLE -> {
                chip("Totals", o.peopleShowTotals) { save { it.copy(peopleShowTotals = !it.peopleShowTotals) } }
                chip("Top 3 people", o.peopleShowTop) { save { it.copy(peopleShowTop = !it.peopleShowTop) } }
            }
            HomeCard.SEND_BACK -> {}
            HomeCard.GOALS -> chip("Amounts", o.goalsShowAmounts) { save { it.copy(goalsShowAmounts = !it.goalsShowAmounts) } }
        }
    }
}

private fun periodWord(p: HomePeriod): String = when (p) {
    HomePeriod.MONTH -> "in " + com.darsh.expensetracker.core.common.PayMonth.now().format(DateTimeFormatter.ofPattern("MMMM"))
    HomePeriod.WEEK -> "this week"
    HomePeriod.TODAY -> "today"
}

@Composable
private fun TotalsCard(viewModel: ListViewModel, o: HomeOptions, showIncomeLines: Boolean, onOpenReports: () -> Unit = {}) {
    val data by viewModel.totalsEntries.collectAsStateWithLifecycle()
    val (entries, refunds) = data
    val summary = EntryList.summary(entries, refunds)
    val word = periodWord(o.totalsPeriod)
    if (o.totalsShowSpent || o.totalsShowEarned) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (o.totalsShowSpent) StatTile("Spent $word", Money.formatList(com.darsh.expensetracker.core.designsystem.rememberCountUp(summary.spentPaise)), AppTheme.money.expense, Modifier.weight(1f))
            if (o.totalsShowEarned) StatTile("Earned $word", Money.formatList(com.darsh.expensetracker.core.designsystem.rememberCountUp(summary.incomePaise)), AppTheme.money.income, Modifier.weight(1f))
        }
    }
    // Compared with this time last month (spec 13.4), for the month view only.
    if (o.totalsShowSpent && o.totalsShowCompare && o.totalsPeriod == HomePeriod.MONTH) VsLastMonthLine(viewModel, onOpenReports)
    if (showIncomeLines && o.showSalary) {
        val salary = entries.filter { it.type == "INCOME" && it.categoryId == Income.SALARY_CATEGORY }.sumOf { it.amountPaise }
        if (salary > 0) {
            Text("Salary " + Money.formatList(salary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(start = Spacing.md), textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun WhereCard(viewModel: ListViewModel, o: HomeOptions, onOpenWhereItWent: () -> Unit, onOpenCategory: (String) -> Unit = {}) {
    val data by viewModel.whereEntries.collectAsStateWithLifecycle()
    val summary = EntryList.summary(data.first, data.second, top = o.whereCount)
    if (summary.topCategories.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionHeading(if (o.wherePeriod == HomePeriod.WEEK) "Where it went this week" else "Where it went", Modifier.weight(1f))
        TextButton(onClick = onOpenWhereItWent) { Text("See all") }
    }
    // The rows open their own pages now, so the card itself isn't a button ("See all" opens the list).
    AppCard {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // One gentle line above the bars when a category is well ahead of its usual (spec 13.5).
            if (o.whereShowAhead) RunningAheadLine(viewModel, onOpenCategory)
            val most = summary.topCategories.maxOf { it.paise }.coerceAtLeast(1)
            summary.topCategories.forEach { c ->
                val color = hexColor(c.color ?: "#78909C")
                // Each category opens its own page (spec 13.3).
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Open ${c.name}") { onOpenCategory(c.categoryId) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBubble(categoryIcon(c.icon ?: "Category"), color, size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (o.whereShowAmounts) Text(Money.formatList(c.paise), style = MaterialTheme.typography.titleSmall)
                        }
                        if (o.whereShowBars) ProgressLine(c.paise.toFloat() / most, color, Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountsCard(viewModel: ListViewModel, o: HomeOptions, onOpenAccounts: () -> Unit, onOpenAccount: (AccountWithBalance) -> Unit = {}, canOpen: () -> Boolean = { true }) {
    val all by viewModel.accounts.collectAsStateWithLifecycle()
    val cardLines by viewModel.cardLines.collectAsStateWithLifecycle()
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    val accounts = o.accountsShown(all) { it.id }
    var open by remember { mutableStateOf(false) }
    if (all.isEmpty()) {
        SectionHeading("Accounts")
        TextButton(onClick = onOpenAccounts) { Text("Add your accounts to see balances here") }
        return
    }
    if (accounts.isEmpty()) {
        SectionHeading("Accounts")
        TextButton(onClick = onOpenAccounts) { Text("Every account is hidden from Home") }
        return
    }
    // Calm on Home: the total and a count; the list opens in a sheet (spec 17.1).
    val total = accounts.sumOf { it.balancePaise }
    SummaryCard(
        title = "Accounts",
        main = Money.formatList(com.darsh.expensetracker.core.designsystem.rememberCountUp(total)),
        line = com.darsh.expensetracker.core.common.HomeLines.accounts(accounts.size, all.size - accounts.size),
        tag = "home-accounts",
        onOpen = { if (canOpen()) open = true },
        mainColor = if (total < 0) AppTheme.money.expense else androidx.compose.ui.graphics.Color.Unspecified,
    )
    if (open) HomeSheet(
        title = "Accounts", tag = "accounts-sheet", onClose = { open = false },
        seeAll = "All accounts", onSeeAll = onOpenAccounts,
    ) {
        accounts.forEach { a ->
            // Each account opens its own page (spec 13.1). The sheet closes first, so Back lands on Home.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Open ${a.name}") { open = false; onOpenAccount(a) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.bodyLarge)
                    if (o.showCardLines) cardLines[a.id]?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = grey) }
                }
                Text(
                    // "owed" below zero, not just red (spec 17.3).
                    com.darsh.expensetracker.core.common.Arrows.balance(a.balancePaise),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (a.balancePaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (o.showAccountsTotal) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(o.totalLabel(all) { it.id }, style = MaterialTheme.typography.titleSmall, color = grey, modifier = Modifier.weight(1f))
                Text(Money.formatList(total), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/**
 * Every transfer still to send back, whatever its month (spec 21.2): the total on Home, and the list in a sheet.
 * In the editor with nothing marked, a line says when the card shows.
 */
@Composable
private fun SendBackCard(viewModel: ListViewModel, editing: Boolean, onOpenEntry: (String) -> Unit, onSendBack: (String) -> Unit, onMarkTransfers: () -> Unit) {
    val all by viewModel.toSendBack.collectAsStateWithLifecycle()
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    var open by remember { mutableStateOf(false) }
    if (all.isEmpty()) {
        if (editing) Text("Shows when you mark a transfer to send back later.", style = MaterialTheme.typography.bodyMedium, color = grey,
            modifier = Modifier.padding(Spacing.sm))
        return
    }
    val count = SendBack.countText(all.size, all.count { it.planned })
    val moved = all.filterNot { it.planned }
    SummaryCard(
        title = HomeCard.SEND_BACK.title,
        // Planned transfers stay out of the total until their date (spec 21.1). With only those, the count is the main line.
        main = if (moved.isEmpty()) count else Money.formatList(com.darsh.expensetracker.core.designsystem.rememberCountUp(moved.sumOf { it.leftPaise })),
        line = count.takeIf { moved.isNotEmpty() },
        tag = "home-send-back",
        onOpen = { if (!editing) open = true },
    )
    if (open) HomeSheet(title = HomeCard.SEND_BACK.title, tag = "send-back-sheet", onClose = { open = false }, seeAll = "Mark more transfers", onSeeAll = onMarkTransfers, subtitle = "$count, from every month") {
        all.forEach { t ->
            // The sheet closes first, so Back lands on Home.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClickLabel = "Open transfer") { open = false; onOpenEntry(t.id) }
                    .testTag("send-back-${t.id}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    // The way it has to go back.
                    Text("${t.toName} to ${t.fromName}", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        listOfNotNull(SendBack.dayText(java.time.LocalDate.parse(t.date).format(SEND_BACK_DAY), t.planned), t.note).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = grey, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(Modifier.padding(start = Spacing.sm), horizontalAlignment = Alignment.End) {
                    Text(Money.formatList(t.leftPaise), style = MaterialTheme.typography.titleSmall)
                    if (t.leftPaise != t.amountPaise) Text("of " + Money.formatList(t.amountPaise), style = MaterialTheme.typography.bodySmall, color = grey)
                }
                if (!t.planned) TextButton(onClick = { open = false; onSendBack(t.id) }, modifier = Modifier.testTag("send-back-now-${t.id}")) { Text("Send back") }
            }
        }
    }
}

private val SEND_BACK_DAY = DateTimeFormatter.ofPattern("d MMM yyyy")

@Composable
private fun LatestCard(viewModel: ListViewModel, o: HomeOptions, onOpenEntry: (String) -> Unit, onSeeAll: () -> Unit, onAdd: () -> Unit) {
    val all by viewModel.recent.collectAsStateWithLifecycle()
    val recent = all.take(o.latestCount)
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionHeading("Latest", modifier = Modifier.weight(1f))
        if (recent.isNotEmpty()) TextButton(onClick = onSeeAll, modifier = Modifier.padding(top = Spacing.sm)) { Text("See all") }
    }
    if (recent.isEmpty()) {
        AppCard {
            Column(Modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No entries yet", style = MaterialTheme.typography.titleMedium)
                Text("Everything you add shows here.", color = grey, style = MaterialTheme.typography.bodyMedium)
                // Issue 162: the plus here used to look like a button but did nothing.
                androidx.compose.material3.Button(onClick = onAdd, modifier = Modifier.padding(top = Spacing.md).testTag("latest-add")) {
                    AppIconView(AppIcon.Add, null)
                    Text("Add your first entry", modifier = Modifier.padding(start = Spacing.sm))
                }
            }
        }
    } else {
        AppCard {
            Column(Modifier.padding(vertical = Spacing.xs, horizontal = Spacing.xs)) {
                recent.forEach { e -> EntryRowView(e, onClick = { onOpenEntry(e.id) }) }
            }
        }
    }
}

/** "₹1,800 less than this time last month" (spec 13.4). Tapping it opens Reports. Hidden with no entries last month. */
@Composable
internal fun VsLastMonthLine(viewModel: ListViewModel, onOpen: () -> Unit) {
    val pair by viewModel.vsLastMonth.collectAsStateWithLifecycle()
    val (now, last) = pair ?: return
    val line = com.darsh.expensetracker.core.common.VsLastMonth.line(now, last)
    // An arrow as well as the colour (spec 17.3).
    com.darsh.expensetracker.core.designsystem.ChangeLine(
        line.text,
        com.darsh.expensetracker.core.common.Arrows.of(line.way),
        style = MaterialTheme.typography.bodySmall,
        color = when (line.way) {
            com.darsh.expensetracker.core.common.VsLastMonth.Way.LESS -> AppTheme.money.income
            com.darsh.expensetracker.core.common.VsLastMonth.Way.MORE -> AppTheme.money.expense
            com.darsh.expensetracker.core.common.VsLastMonth.Way.SAME -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Open Reports", onClick = onOpen)
            .padding(horizontal = Spacing.xs, vertical = Spacing.sm).testTag("vs-last-month"),
    )
}

/** "Food is running ahead: ₹4,200 so far, you usually spend about ₹2,600 by now." (spec 13.5) */
@Composable
private fun RunningAheadLine(viewModel: ListViewModel, onOpenCategory: (String) -> Unit) {
    val ahead by viewModel.runningAhead.collectAsStateWithLifecycle()
    val a = ahead ?: return
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .background(AppTheme.money.expense.copy(alpha = 0.10f))
            .clickable(onClickLabel = "Open ${a.name}") { onOpenCategory(a.categoryId) }
            .padding(start = Spacing.sm)
            .testTag("running-ahead"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(a.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(vertical = Spacing.sm))
        IconButton(onClick = { viewModel.closeRunningAhead(a.categoryId) }) { AppIconView(AppIcon.Close, "Hide for today") }
    }
}

/**
 * "Nothing added on Tue and Wed." with a chip per day that opens Add entry dated that day, and "All done"
 * to mark them checked (spec 13.7). Shown at the top of Home; nothing when no day was missed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatchUpLine(viewModel: ListViewModel, onAddForDay: (String) -> Unit) {
    val missed by viewModel.missedDays.collectAsStateWithLifecycle()
    val text = com.darsh.expensetracker.core.common.CatchUp.line(missed) ?: return
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            .padding(start = Spacing.md, end = Spacing.sm, top = Spacing.sm, bottom = Spacing.xs)
            .testTag("catch-up"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { viewModel.catchUpDone(missed) }, modifier = Modifier.testTag("catch-up-done")) { Text("All done") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            missed.forEach { day ->
                val name = com.darsh.expensetracker.core.common.CatchUp.chip(day)
                androidx.compose.material3.AssistChip(
                    onClick = { onAddForDay(day.toString()) },
                    label = { Text(name) },
                    leadingIcon = { AppIconView(AppIcon.Add, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.semantics { contentDescription = "Add for $name" }.testTag("catch-up-$day"),
                )
            }
        }
    }
}

/** "12 days in a row" under Latest (spec 17.9). Quiet: no badge, and nothing when a day is missed. */
@Composable
private fun StreakLine(viewModel: ListViewModel) {
    val state by viewModel.streak.collectAsStateWithLifecycle()
    val line = state?.let { com.darsh.expensetracker.core.common.Streak.line(it) } ?: return
    Text(
        line,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xs).testTag("streak"),
    )
}
