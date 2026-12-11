package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.HomeCard
import com.darsh.expensetracker.core.common.HomeLayout
import com.darsh.expensetracker.core.common.HomeOptions
import com.darsh.expensetracker.core.common.HomePeriod
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.Spacing
import kotlin.math.roundToInt

private val ROW_HEIGHT = 64.dp

/** What each card does, under its name on Customize Home. */
private fun HomeCard.blurb(): String = when (this) {
    HomeCard.SAFE -> "What you can spend this month"
    HomeCard.TOTALS -> "Spent and earned so far"
    HomeCard.WHERE -> "Your top spending categories"
    HomeCard.UPCOMING -> "Bills and payments coming up"
    HomeCard.ACCOUNTS -> "Account balances"
    HomeCard.LATEST -> "Your latest entries"
    HomeCard.BUDGETS -> "This month's budgets"
    HomeCard.PEOPLE -> "Who owes whom"
    HomeCard.GOALS -> "Savings goals"
}

/**
 * Customize Home (spec 11.2): every card in Home's order, with a handle to drag it up or down, a switch to show or
 * hide it, and its options. Every change is saved and shows on Home straight away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeHomeScreen(viewModel: ListViewModel, onBack: () -> Unit) {
    val saved by viewModel.homeLayout.collectAsStateWithLifecycle()
    val layout = saved ?: HomeLayout.DEFAULT
    var options by remember { mutableStateOf<HomeCard?>(null) }
    var resetting by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf<HomeCard?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { ROW_HEIGHT.toPx() }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Customize Home") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState(), enabled = dragging == null).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                "Hold the dots and drag to move a card. Tap a card for its options.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppCard {
                Column {
                    layout.cards.forEachIndexed { index, setting ->
                        val card = setting.card
                        val isDragged = dragging == card
                        // Where the dragged card would land, so the others make room for it.
                        val from = layout.cards.indexOfFirst { it.card == dragging }
                        val target = if (from >= 0) (from + (dragY / rowPx).roundToInt()).coerceIn(0, layout.cards.size - 1) else -1
                        val shift = when {
                            dragging == null || isDragged -> 0f
                            index in (from + 1)..target -> -rowPx
                            index in target until from -> rowPx
                            else -> 0f
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(ROW_HEIGHT)
                                .zIndex(if (isDragged) 1f else 0f)
                                .graphicsLayer { translationY = if (isDragged) dragY else shift }
                                .then(if (isDragged) Modifier.shadow(6.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh) else Modifier)
                                .clickable { options = card }
                                .testTag("home-card-${card.key}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {},
                                modifier = Modifier
                                    .semantics { contentDescription = "Move ${card.title}" }
                                    .pointerInput(card, layout) {
                                        detectDragGestures(
                                            onDragStart = { dragging = card; dragY = 0f },
                                            onDrag = { change, amount -> change.consume(); dragY += amount.y },
                                            onDragEnd = {
                                                val start = layout.cards.indexOfFirst { it.card == card }
                                                val to = (start + (dragY / rowPx).roundToInt()).coerceIn(0, layout.cards.size - 1)
                                                if (to != start) viewModel.saveHomeLayout(layout.move(card, to))
                                                dragging = null; dragY = 0f
                                            },
                                            onDragCancel = { dragging = null; dragY = 0f },
                                        )
                                    },
                            ) { AppIconView(AppIcon.DragHandle, null) }
                            Column(Modifier.weight(1f)) {
                                Text(card.title, style = MaterialTheme.typography.bodyLarge)
                                Text(card.blurb(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Switch(
                                checked = setting.shown,
                                onCheckedChange = { viewModel.saveHomeLayout(layout.withShown(card, it)) },
                                modifier = Modifier.semantics { contentDescription = "Show ${card.title}" },
                            )
                            AppIconView(AppIcon.ChevronRight, null, modifier = Modifier.padding(horizontal = Spacing.sm))
                        }
                        if (index < layout.cards.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            TextButton(onClick = { resetting = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Reset to default") }
        }
    }

    options?.let { card ->
        CardOptionsSheet(card, layout, viewModel, onClose = { options = null })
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

/** One card's options, with Move up and Move down for anyone who finds dragging hard (spec 11.2). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CardOptionsSheet(card: HomeCard, layout: HomeLayout, viewModel: ListViewModel, onClose: () -> Unit) {
    val o = layout.options
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    fun save(change: (HomeOptions) -> HomeOptions) = viewModel.saveHomeLayout(layout.withOptions(change))

    @Composable
    fun <T> Choice(label: String, values: List<T>, selected: T, name: (T) -> String, pick: (T) -> Unit) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.sm))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            values.forEach { v -> FilterChip(selected = v == selected, onClick = { pick(v) }, label = { Text(name(v)) }) }
        }
    }

    @Composable
    fun Toggle(label: String, on: Boolean, set: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = set)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(card.title, style = MaterialTheme.typography.titleLarge)
            Toggle("Show on Home", layout.isShown(card)) { viewModel.saveHomeLayout(layout.withShown(card, it)) }
            when (card) {
                HomeCard.SAFE -> Toggle("Show \"Tap to see how it's worked out\"", o.safeShowHint) { v -> save { it.copy(safeShowHint = v) } }
                HomeCard.TOTALS -> {
                    Choice("Period", HomeOptions.TOTALS_PERIODS, o.totalsPeriod, HomePeriod::label) { v -> save { it.copy(totalsPeriod = v) } }
                    Toggle("Show the salary line", o.showSalary) { v -> save { it.copy(showSalary = v) } }
                }
                HomeCard.WHERE -> {
                    Choice("How many categories", HomeOptions.WHERE_COUNTS, o.whereCount, Int::toString) { v -> save { it.copy(whereCount = v) } }
                    Choice("Period", HomeOptions.WHERE_PERIODS, o.wherePeriod, HomePeriod::label) { v -> save { it.copy(wherePeriod = v) } }
                }
                HomeCard.UPCOMING -> {
                    Choice("How far ahead", HomeOptions.UPCOMING_DAYS, o.upcomingDays, { "$it days" }) { v -> save { it.copy(upcomingDays = v) } }
                    Choice("How many bills", HomeOptions.UPCOMING_COUNTS, o.upcomingCount, Int::toString) { v -> save { it.copy(upcomingCount = v) } }
                }
                HomeCard.ACCOUNTS -> {
                    Text("Accounts on Home", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.sm))
                    if (accounts.isEmpty()) Text("No accounts yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    accounts.forEach { a ->
                        val on = a.id !in o.hiddenAccounts
                        Row(
                            Modifier.fillMaxWidth().clickable { save { it.copy(hiddenAccounts = if (on) it.hiddenAccounts + a.id else it.hiddenAccounts - a.id) } },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(Spacing.sm))
                            Text(a.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Toggle("Show card billed and due lines", o.showCardLines) { v -> save { it.copy(showCardLines = v) } }
                    Toggle("Show the total", o.showAccountsTotal) { v -> save { it.copy(showAccountsTotal = v) } }
                }
                HomeCard.LATEST -> Choice("How many entries", HomeOptions.LATEST_COUNTS, o.latestCount, Int::toString) { v -> save { it.copy(latestCount = v) } }
                HomeCard.BUDGETS -> Choice("Which budgets", listOf(false, true), o.budgetsOnlyAlerting, { if (it) "Past an alert point" else "All" }) { v ->
                    save { it.copy(budgetsOnlyAlerting = v) }
                }
                HomeCard.PEOPLE, HomeCard.GOALS -> Unit
            }
            val at = layout.cards.indexOfFirst { it.card == card }
            Row(Modifier.padding(top = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(onClick = { viewModel.saveHomeLayout(layout.moveBy(card, -1)) }, enabled = at > 0) {
                    AppIconView(AppIcon.ArrowUp, null, modifier = Modifier.size(18.dp))
                    Text("Move up", Modifier.padding(start = Spacing.sm))
                }
                OutlinedButton(onClick = { viewModel.saveHomeLayout(layout.moveBy(card, 1)) }, enabled = at < layout.cards.lastIndex) {
                    AppIconView(AppIcon.ArrowDown, null, modifier = Modifier.size(18.dp))
                    Text("Move down", Modifier.padding(start = Spacing.sm))
                }
            }
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}
