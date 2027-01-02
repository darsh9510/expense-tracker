package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.darsh.expensetracker.core.common.MonthSwipe
import kotlinx.coroutines.launch

import com.darsh.expensetracker.core.designsystem.LoadingRows
import com.darsh.expensetracker.core.designsystem.EmptyState
import com.darsh.expensetracker.core.designsystem.LocalTopBarSpace
import com.darsh.expensetracker.core.designsystem.MonthWheels
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import com.darsh.expensetracker.core.designsystem.LocalBottomBarSpace
import com.darsh.expensetracker.core.designsystem.BottomBarSpace
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import java.time.LocalDate
import androidx.compose.ui.platform.testTag
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import com.darsh.expensetracker.feature.transactions.domain.TotalFilter

/** The Transactions tab: one month of entries, grouped by day (spec 2.13). */
@Composable
fun TransactionsScreen(
    viewModel: ListViewModel,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    /** Safe to spend this month, the same figure as Home (spec 10.4 item 1). Null while loading. */
    safeToSpendPaise: Long? = null,
    /** Opens Reports, from the "compared with last month" line (spec 13.4). */
    onOpenReports: () -> Unit = {},
    /** Opens the Safe to spend sheet, with each account's own amount (D-72). Null leaves the tile plain. */
    onSafeToSpend: (() -> Unit)? = null,
    /** The accounts counted when not all of them, e.g. "HDFC, Cash" (spec 15.1). Null for All accounts. */
    safeNames: String? = null,
) {
    val month by viewModel.month.collectAsStateWithLifecycle()
    val entries by viewModel.monthEntries.collectAsStateWithLifecycle()
    val lastMonth by viewModel.lastMonth.collectAsStateWithLifecycle()
    val refunds by viewModel.monthRefunds.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    // Tapping Spent or Income shows only those entries (spec 10.4 item 5).
    // Days folded away on Entries (tap a day to fold it); a new month starts unfolded.
    var folded by remember(month) { mutableStateOf(setOf<String>()) }
    var filter by rememberSaveable { mutableStateOf<TotalFilter?>(null) }

    // See-through like Home (spec 17.10): the list scrolls up behind the month header and the title, and fades out.
    // The month header stays just under the title, on the same fade, never a solid bar.
    val topSpace = LocalTopBarSpace.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    var headerHeight by remember { mutableStateOf(0.dp) }
    val listTop = topSpace + headerHeight
    // The month header slides away while you scroll down the list and comes back as soon as you swipe the
    // other way (Darsh, 22 Dec 2026, D-85). [headerShift] is how far up it has moved, in pixels, 0 when shown.
    var headerShift by remember { mutableStateOf(0f) }
    var headerFullPx by remember { mutableStateOf(0f) }
    val hideOnScroll = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                headerShift = (headerShift + available.y).coerceIn(-headerFullPx, 0f)
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    // Swipe the list sideways for the month before or after (spec 12.9). The Spent or Income filter stays on.
    val haptics = com.darsh.expensetracker.core.designsystem.LocalHaptics.current
    val drag = remember { Animatable(0f) }
    val onSwipeMonth: (YearMonth) -> Unit = { m -> haptics.perform(com.darsh.expensetracker.core.common.Feel.TICK); viewModel.setMonth(m) }
    // A new month starts at its top, with its header showing.
    LaunchedEffect(month) { headerShift = 0f }
    Box(Modifier.fillMaxSize().nestedScroll(hideOnScroll)) {
        Box(
            Modifier.fillMaxSize()
                .monthSwipe(month, lastMonth, drag, onSwipeMonth)
                .graphicsLayer { translationX = drag.value }
                .testTag("month-swipe"),
        ) {
        val list = entries ?: run { LoadingRows(Modifier.padding(top = listTop)); return@Box }
        if (list.isEmpty()) {
            EmptyState(AppIcon.NavEntries, "Nothing in ${month.format(MONTH)} yet", Modifier.padding(top = listTop), actionLabel = "Add an entry", onAction = onAdd)
            return@Box
        }
        val summary = EntryList.summary(list, refunds)
        // Select all (spec 13.8) picks what the month shows, with the filter on.
        com.darsh.expensetracker.core.designsystem.OfferForSelection(EntryList.filtered(list, filter).map { it.id })
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        LaunchedEffect(list, filter) {
            // A saved entry further down: scroll to it first, then it glows (spec 12.10).
            val keys = buildList {
                add("totals")
                if (filter != null) add("filter")
                EntryList.byDay(EntryList.filtered(list, filter)).forEach { day -> add("d-${day.date}"); day.entries.forEach { add(it.id) } }
            }
            val at = keys.indexOfFirst { com.darsh.expensetracker.core.designsystem.SavedGlow.isGlowing(it) }
            if (at > 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == at }) listState.animateScrollToItem((at - 1).coerceAtLeast(0))
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = listTop, bottom = LocalBottomBarSpace.current + 96.dp)) {
            item(key = "totals") {
                Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
                    // Nothing in a later month has been spent yet (spec 21.1).
                    val later = month > com.darsh.expensetracker.core.common.PayMonth.now()
                    Total(
                        if (later) "Planned" else "Spent", Money.formatList(summary.spentPaise), AppTheme.money.expense, Modifier.weight(1f).testTag("total-spent"),
                        selected = filter == TotalFilter.SPENT, onClick = { filter = TotalFilter.tap(filter, TotalFilter.SPENT) },
                    )
                    Total(
                        "Income", Money.formatList(summary.incomePaise), AppTheme.money.income, Modifier.weight(1f).testTag("total-income"),
                        selected = filter == TotalFilter.INCOME, onClick = { filter = TotalFilter.tap(filter, TotalFilter.INCOME) },
                    )
                    EntryList.thirdTotal(month, com.darsh.expensetracker.core.common.PayMonth.now(), summary, safeToSpendPaise)?.let { t ->
                        val color = when {
                            t.label == "Over by" || t.paise < 0 -> AppTheme.money.expense
                            else -> MaterialTheme.colorScheme.primary
                        }
                        // This month: "Available" (safe to spend, short enough for a third of the row, D-74); tap for
                        // the same sheet as Home (D-72). The accounts counted show on a small line under it (spec 15.1).
                        Total(
                            t.label, Money.formatList(com.darsh.expensetracker.core.designsystem.rememberCountUp(t.paise)), color, Modifier.weight(1f).testTag("third-total"),
                            onClick = if (month == com.darsh.expensetracker.core.common.PayMonth.now()) onSafeToSpend else null,
                            note = if (month == com.darsh.expensetracker.core.common.PayMonth.now()) safeNames else null,
                        )
                    }
                }
                // This month only: how it compares with this time last month (spec 13.4).
                if (month == com.darsh.expensetracker.core.common.PayMonth.now()) VsLastMonthLine(viewModel, onOpenReports)
                // Only the month's transfers (spec 21.3). Not there when the month has none, to keep the page calm.
                val transfers = list.count { it.isTransfer }
                if (transfers > 0 || filter == TotalFilter.TRANSFERS) {
                    androidx.compose.material3.FilterChip(
                        selected = filter == TotalFilter.TRANSFERS,
                        onClick = { filter = TotalFilter.tap(filter, TotalFilter.TRANSFERS) },
                        label = { Text("Transfers ($transfers)") },
                        modifier = Modifier.testTag("filter-transfers"),
                    )
                }
            }
            val shown = EntryList.filtered(list, filter)
            filter?.let { f ->
                item(key = "filter") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Showing ${f.label} only",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { filter = null }, modifier = Modifier.testTag("filter-show-all")) { Text("Show all") }
                    }
                    if (shown.isEmpty()) {
                        Text(
                            "No ${f.label} in ${month.format(MONTH)}.",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(vertical = Spacing.lg),
                        )
                    }
                }
            }
            EntryList.byDay(shown).forEach { day ->
                val isFolded = day.date.toString() in folded
                item(key = "d-${day.date}") {
                    // Each day is a clear band you can tap to fold its entries away (Darsh, 23 Dec 2026).
                    Row(
                        Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.xs)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(onClickLabel = if (isFolded) "Show this day's entries" else "Fold this day") {
                                val key = day.date.toString()
                                folded = if (key in folded) folded - key else folded + key
                            }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
                            .testTag("day-${day.date}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(EntryList.dayLabel(day.date, today), style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            if (isFolded) Text(
                                "${day.entries.size} ${if (day.entries.size == 1) "entry" else "entries"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (day.spentPaise > 0) {
                            Text(
                                "Spent " + Money.formatList(day.spentPaise),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        com.darsh.expensetracker.core.designsystem.AppIconView(
                            com.darsh.expensetracker.core.designsystem.AppIcon.ChevronRight, null, size = 20.dp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = Spacing.sm).rotate(if (isFolded) 90f else 270f),
                        )
                    }
                }
                // New rows fade in and deleted ones fold away (spec 9.6).
                if (!isFolded) items(day.entries, key = { it.id }) { e -> Box(Modifier.animateItem()) { EntryRowView(e, onClick = { onOpen(e.id) }) } }
            }
        }
        }
        // The month header over the list (spec 17.10). Its backdrop runs from the top of the screen, so no row shows
        // through between the title and the month; it fades out only below the month. It slides up out of sight
        // while you scroll down, and back when you swipe the other way. Swiping it changes month too (spec 12.9).
        val bg = MaterialTheme.colorScheme.background
        Column(
            Modifier.fillMaxWidth()
                .onSizeChanged { headerFullPx = it.height.toFloat() }
                .graphicsLayer { translationY = headerShift }
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to bg, 0.85f to bg, 1f to bg.copy(alpha = 0f)))
                .padding(top = topSpace)
                .monthSwipe(month, lastMonth, drag, onSwipeMonth)
                .onSizeChanged { headerHeight = with(density) { it.height.toDp() } }
                .testTag("entries-header"),
        ) {
            // Search moved up to the top bar, the same place on every tab (spec 12.6).
            MonthPicker(month, lastMonth, onPick = viewModel::setMonth)
            // Saved into another month (spec 12.10): "Saved in October 2026 · Show". Gone when you leave Entries.
            var elsewhere by remember { mutableStateOf(com.darsh.expensetracker.core.designsystem.SavedGlow.savedElsewhere(month)) }
            elsewhere?.takeIf { it != month }?.let { m ->
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md).testTag("saved-elsewhere"), verticalAlignment = Alignment.CenterVertically) {
                    Text("Saved in ${m.format(MONTH)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.setMonth(m); elsewhere = null }) { Text("Show") }
                }
            }
            Spacer(Modifier.height(Spacing.xs))
        }
    }
}

/**
 * Spec 12.9: a sideways drag moves the list with the finger; let go past a third of the screen (or a quick flick
 * past 96 dp) and [onMonth] gets the month before or after. A drag that is mostly up and down is left to the list,
 * so scrolling never changes the month. Past [last] (spec 21.1) or the oldest, the list only stretches and bounces back.
 */
internal fun Modifier.monthSwipe(month: YearMonth, last: YearMonth, drag: Animatable<Float, AnimationVector1D>, onMonth: (YearMonth) -> Unit): Modifier =
    composed {
        val scope = rememberCoroutineScope()
        val now = com.darsh.expensetracker.core.common.PayMonth.now()
        pointerInput(month, last) {
            val slop = viewConfiguration.touchSlop
            val threshold = minOf(size.width / 3f, 96.dp.toPx())
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var dx = 0f
                var dy = 0f
                var sideways = false
                var moved = 0f
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.positionChange()
                    if (!sideways) {
                        if (change.isConsumed) break
                        dx += delta.x
                        dy += delta.y
                        if (MonthSwipe.isSideways(dx, dy, slop)) { sideways = true; moved = dx }
                        else if (kotlin.math.abs(dy) > slop) break
                    } else {
                        moved += delta.x
                    }
                    if (sideways) {
                        change.consume()
                        // No month that way: the list only stretches a little.
                        val canGo = MonthSwipe.canGo(month, back = moved > 0, now = now, last = last)
                        val shown = if (canGo) moved else moved / 4
                        scope.launch { drag.snapTo(shown) }
                    }
                }
                if (sideways) {
                    val to = MonthSwipe.target(month, moved, threshold, now, last)
                    scope.launch {
                        if (to != null) {
                            onMonth(to)
                            // The new month slides in from the side the finger came from.
                            drag.snapTo(if (moved > 0) -size.width / 4f else size.width / 4f)
                        }
                        drag.animateTo(0f, tween(220))
                    }
                }
            }
        }
    }

private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")

/**
 * The month shown on Entries, with its year (D-33). Tap it to pick another month with wheels.
 * There are no previous and next arrows. The wheels list months up to [last]: this month, or the furthest one
 * with a planned entry (spec 21.1).
 */
@Composable
internal fun MonthPicker(month: YearMonth, last: YearMonth, onPick: (YearMonth) -> Unit, onSearch: (() -> Unit)? = null) {
    var picking by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clip(MaterialTheme.shapes.medium).clickable { picking = true }.padding(horizontal = Spacing.sm, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A month that starts on payday shows its dates under the name (spec 18.1).
            val startDay by com.darsh.expensetracker.core.common.PayMonth.day.collectAsStateWithLifecycle()
            Column {
                Text(month.format(MONTH), style = MaterialTheme.typography.titleLarge)
                com.darsh.expensetracker.core.common.PayMonth.dates(month, startDay)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("month-dates"))
                }
            }
            AppIconView(AppIcon.ExpandMore, "Pick a month", modifier = Modifier.padding(start = Spacing.xs))
        }
        Box(Modifier.weight(1f))
        // Search (spec 2.12).
        if (onSearch != null) IconButton(onClick = onSearch) { AppIconView(AppIcon.Search, "Search") }
    }
    if (picking) {
        val now = com.darsh.expensetracker.core.common.PayMonth.now()
        var picked by remember { mutableStateOf(month) }
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Show month") },
            text = {
                MonthWheels(month, last, now) { picked = it }
            },
            confirmButton = {
                TextButton(onClick = { onPick(picked); picking = false }) { Text("Show") }
            },
            dismissButton = {
                TextButton(onClick = { onPick(now); picking = false }) { Text("This month") }
            },
        )
    }
}

@Composable
internal fun Total(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    /** A small line under the value, e.g. the accounts counted (spec 15.1). */
    note: String? = null,
) {
    val tappable = if (onClick == null) modifier else modifier
        .padding(end = Spacing.xs)
        .clip(MaterialTheme.shapes.medium)
        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
        .selectable(selected = selected, role = Role.Tab, onClick = onClick)
        .heightIn(min = 48.dp)
        .padding(horizontal = Spacing.xs, vertical = 2.dp)
    Column(tappable) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1)
        note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

