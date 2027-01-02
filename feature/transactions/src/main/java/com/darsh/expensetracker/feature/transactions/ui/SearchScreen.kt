package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.designsystem.LoadingRows
import com.darsh.expensetracker.core.designsystem.EmptyState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.material3.Button
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Search
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Search from Transactions (spec 2.12): words, amount range, dates, type and accounts.
 * The filter button on Entries opens it with the filters unfolded and no [keyboard] (spec 21.4).
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(viewModel: SearchViewModel, onBack: () -> Unit, onOpen: (String) -> Unit, keyboard: Boolean = true) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val showFilters by viewModel.filtersOpen.collectAsStateWithLifecycle()
    var pickingDate by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val today = LocalDate.now()
    LaunchedEffect(Unit) { if (keyboard) focus.requestFocus() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                title = {
                    TextField(
                        value = form.text,
                        onValueChange = { t -> viewModel.update { it.copy(text = t) } },
                        placeholder = { Text("Search entries", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                },
                actions = {
                    if (form.text.isNotEmpty()) {
                        IconButton(onClick = { viewModel.update { it.copy(text = "") } }) { AppIconView(AppIcon.Close, "Clear text") }
                    }
                    IconButton(onClick = { viewModel.openFilters(!showFilters) }) {
                        BadgedBox(badge = { if (form.hasFilters) Badge() }) { AppIconView(AppIcon.Filter, "Filters") }
                    }
                },
            )
        },
    ) { padding ->
        // Select all (spec 13.8) picks every result shown.
        com.darsh.expensetracker.core.designsystem.OfferForSelection(results?.months.orEmpty().flatMap { m -> m.entries.map { it.id } })
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
        ) {
            if (showFilters) {
                item(key = "filters") {
                    Column(Modifier.padding(vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text("Amount", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            AmountField(form.minText, { v -> viewModel.update { it.copy(minText = v) } }, "From", Modifier.weight(1f))
                            AmountField(form.maxText, { v -> viewModel.update { it.copy(maxText = v) } }, "To", Modifier.weight(1f))
                        }
                        Text("Date", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            DateButton("From", form.fromDate, Modifier.weight(1f)) { pickingDate = "from" }
                            DateButton("To", form.toDate, Modifier.weight(1f)) { pickingDate = "to" }
                        }
                        Text("Type", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            FilterChip(selected = form.type == null, onClick = { viewModel.update { it.copy(type = null) } }, label = { Text("All") })
                            EntryType.entries.forEach { t ->
                                FilterChip(
                                    selected = form.type == t,
                                    onClick = { viewModel.update { it.copy(type = if (it.type == t) null else t) } },
                                    label = { Text(t.label) },
                                )
                            }
                        }
                        if (accounts.isNotEmpty()) {
                            Text("Account", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                FilterChip(
                                    selected = form.accountIds.isEmpty(),
                                    onClick = { viewModel.update { it.copy(accountIds = emptySet()) } },
                                    label = { Text("All") },
                                )
                                accounts.forEach { (id, name) ->
                                    FilterChip(
                                        selected = id in form.accountIds,
                                        onClick = { viewModel.update { it.copy(accountIds = if (id in it.accountIds) it.accountIds - id else it.accountIds + id) } },
                                        label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.testTag("filter-account"),
                                    )
                                }
                            }
                        }
                        Search.filterError(form)?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                        if (form.hasFilters) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { viewModel.update { it.withoutFilters() } }) { Text("Clear filters") }
                                Spacer(Modifier.weight(1f))
                                // Folds the filters away so the results have the whole screen (spec 21.4).
                                results?.takeIf { it.count > 0 }?.let { r ->
                                    Button(onClick = { viewModel.openFilters(false) }, modifier = Modifier.testTag("filters-show")) {
                                        Text(if (r.count == 1) "Show 1 entry" else "Show ${r.count} entries")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!showFilters && form.hasFilters) {
                item(key = "filter-words") {
                    // What is filtered, in one line. Tapping it opens the filters again.
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { viewModel.openFilters(true) }.heightIn(min = 48.dp).testTag("filter-words"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            Search.filterWords(form, accounts.toMap()),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        AppIconView(AppIcon.ExpandMore, "Change filters")
                    }
                }
            }
            val found = results
            when {
                form.isEmpty -> item(key = "hint") {
                    Hint("Type a word from a note, a category, account or tag, or an amount like 500. Use the filter button for amounts, dates, type and accounts.")
                }
                found == null -> item(key = "loading") { LoadingRows(rows = 4) }
                found.count == 0 -> item(key = "none") { EmptyState(AppIcon.Search, "Nothing matches. Entries in Trash aren't searched.", actionLabel = "Clear search", onAction = viewModel::clear) }
                else -> {
                    item(key = "totals") {
                        Column(Modifier.padding(vertical = Spacing.sm)) {
                            Text(
                                if (found.count == 1) "1 entry found" else "${found.count} entries found",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
                                Total("Spent", Money.formatList(found.spentPaise), AppTheme.money.expense, Modifier.weight(1f))
                                Total("Money in", Money.formatList(found.receivedPaise), AppTheme.money.income, Modifier.weight(1f))
                            }
                            if (found.count >= Search.LIMIT) {
                                Text(
                                    "Showing the newest ${Search.LIMIT}. Add a filter to narrow it down.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    found.months.forEach { m ->
                        item(key = "m-${m.month}") {
                            Row(Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    m.month.format(if (m.month.year == today.year) MONTH else MONTH_YEAR),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                if (m.spentPaise > 0) {
                                    Text(
                                        "Spent " + Money.formatList(m.spentPaise),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        items(m.entries, key = { it.id }) { e ->
                            Column {
                                Text(
                                    EntryList.dayLabel(e.date, today),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 64.dp, top = Spacing.xs),
                                )
                                EntryRowView(e, onClick = { onOpen(e.id) })
                            }
                        }
                    }
                }
            }
        }
    }

    pickingDate?.let { which ->
        val current = if (which == "from") form.fromDate else form.toDate
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (current ?: today).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val day = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        viewModel.update { if (which == "from") it.copy(fromDate = day) else it.copy(toDate = day) }
                    }
                    pickingDate = null
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.update { if (which == "from") it.copy(fromDate = null) else it.copy(toDate = null) }
                    pickingDate = null
                }) { Text("Any date") }
            },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun DateButton(label: String, date: LocalDate?, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        AppIconView(AppIcon.Calendar, null, size = 18.dp)
        Text(
            date?.format(DAY) ?: "$label: any",
            maxLines = 1,
            modifier = Modifier.padding(start = Spacing.sm),
        )
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(Spacing.lg),
    )
}

private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM")
private val MONTH_YEAR: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
