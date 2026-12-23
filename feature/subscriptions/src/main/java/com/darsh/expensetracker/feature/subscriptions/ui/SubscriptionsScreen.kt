package com.darsh.expensetracker.feature.subscriptions.ui

import androidx.compose.ui.text.style.TextOverflow
import com.darsh.expensetracker.core.designsystem.EmptyState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.database.entity.SubscriptionEntity
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.subscriptions.domain.BillingCycle
import com.darsh.expensetracker.feature.subscriptions.domain.SubscriptionReminders
import com.darsh.expensetracker.feature.subscriptions.domain.Subscriptions
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy")

/** Every subscription, soonest renewal first, with what they cost a month and a year (specs 4.4 and 4.6). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(viewModel: SubscriptionsViewModel, onBack: () -> Unit, onAdd: () -> Unit, onOpen: (String) -> Unit) {
    val all by viewModel.subscriptions.collectAsStateWithLifecycle()
    val totals by viewModel.totals.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    var showCancelled by remember { mutableStateOf(false) }
    val active = all.filter { it.isActive }
    val cancelled = all.filter { !it.isActive }
    val accountName = { id: String -> accounts.firstOrNull { it.id == id }?.name ?: "" }
    val archivedAccount = { id: String -> accounts.firstOrNull { it.id == id }?.isArchived == true }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Subscriptions") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
        floatingActionButton = { FloatingActionButton(onClick = onAdd) { AppIconView(AppIcon.Add, "Add subscription") } },
    ) { padding ->
        if (all.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(AppIcon.Subscription, "No subscriptions yet. Add the ones you pay for, such as Netflix or Spotify, and get a reminder before each payment.",
                    actionLabel = "Add subscription", onAction = onAdd)
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            item {
                AppCard(Modifier.padding(bottom = Spacing.sm)) {
                    Column(Modifier.padding(Spacing.md)) {
                        Text("Your subscriptions cost", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Money.formatList(totals.monthlyPaise) + " a month", style = MaterialTheme.typography.headlineSmall)
                        Text(Money.formatList(totals.yearlyPaise) + " a year", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            items(active, key = { it.id }) { s ->
                SubscriptionRow(s, accountName(s.accountId), needsAccount = archivedAccount(s.accountId), onClick = { onOpen(s.id) })
            }
            if (cancelled.isNotEmpty()) {
                item {
                    TextButton(onClick = { showCancelled = !showCancelled }) {
                        Text(if (showCancelled) "Hide cancelled (${cancelled.size})" else "Show cancelled (${cancelled.size})")
                    }
                }
                if (showCancelled) items(cancelled, key = { it.id }) { s -> SubscriptionRow(s, accountName(s.accountId), false, onClick = { onOpen(s.id) }) }
            }
            item { Spacer(Modifier.size(80.dp)) }
        }
    }
}

@Composable
private fun SubscriptionRow(s: SubscriptionEntity, account: String, needsAccount: Boolean, onClick: () -> Unit) {
    val cycle = BillingCycle.from(s.billingCycle)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.sm, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Subscriptions.priceText(s.amountPaise, cycle), style = MaterialTheme.typography.bodySmall)
            Text(
                when {
                    !s.isActive -> "Cancelled"
                    needsAccount -> "Choose another account: this one is archived"
                    else -> "Renews " + LocalDate.parse(s.nextDueDate).format(DAY) + " · " + account
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (needsAccount && s.isActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(Money.formatList(s.amountPaise), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** Add or edit a subscription, cancel or restart it, and see its past payments (spec 4.4). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubscriptionEditScreen(
    viewModel: SubscriptionsViewModel,
    subscriptionId: String?,
    onDone: () -> Unit,
    /** Whether the app may show notifications, and a way to ask (spec 4.5). */
    notificationsAllowed: Boolean = true,
    onAllowNotifications: () -> Unit = {},
    /** A new yearly cost (spec 18.2): the Yearly cycle is already chosen. */
    yearly: Boolean = false,
) {
    LaunchedEffect(subscriptionId) { if (subscriptionId == null) viewModel.startNew(yearly) else viewModel.startEdit(subscriptionId) }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val all by viewModel.subscriptions.collectAsStateWithLifecycle()
    val saved = all.firstOrNull { it.id == subscriptionId }
    var pickingDate by remember { mutableStateOf(false) }
    // A new subscription picks the first account once the accounts have loaded.
    LaunchedEffect(accounts) {
        if (form.accountId == null) accounts.firstOrNull { !it.isArchived }?.let { a -> viewModel.update { it.copy(accountId = a.id) } }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (subscriptionId == null) "New subscription" else "Edit subscription") },
                navigationIcon = { IconButton(onClick = onDone) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppTextField(value = form.name, onValueChange = { v -> viewModel.update { it.copy(name = v) } }, label = "Name")
            AmountField(value = form.amountText, onValueChange = { v -> viewModel.update { it.copy(amountText = v) } }, label = "Price")

            SectionHeading("Renews")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                BillingCycle.entries.forEach { c ->
                    FilterChip(
                        selected = form.cycle == c,
                        onClick = {
                            viewModel.update {
                                // Yearly ones remind you before renewing by default (spec 4.5).
                                val remind = if (subscriptionId == null) (if (c == BillingCycle.YEARLY) 2 else null) else it.remindDays
                                it.copy(cycle = c, remindDays = remind)
                            }
                        },
                        label = { Text(c.label) },
                    )
                }
            }
            OutlinedButton(onClick = { pickingDate = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Next renewal: " + LocalDate.parse(form.nextDue).format(DAY))
            }

            SectionHeading("Charged to")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                accounts.filter { !it.isArchived || it.id == form.accountId }.forEach { a ->
                    FilterChip(selected = form.accountId == a.id, onClick = { viewModel.update { it.copy(accountId = a.id) } }, label = { Text(a.name) })
                }
            }

            SectionHeading("Category")
            val parents = categories.filter { it.parentId == null }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                parents.forEach { c ->
                    FilterChip(
                        selected = form.categoryId == c.id,
                        onClick = { viewModel.update { it.copy(categoryId = c.id, subcategoryId = null) } },
                        label = { Text(c.name) },
                    )
                }
            }
            val subs = categories.filter { it.parentId != null && it.parentId == form.categoryId }
            if (subs.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    subs.forEach { c ->
                        FilterChip(
                            selected = form.subcategoryId == c.id,
                            onClick = { viewModel.update { it.copy(subcategoryId = if (it.subcategoryId == c.id) null else c.id) } },
                            label = { Text(c.name) },
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Add the expense automatically", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (form.autoCreate) "Added by itself on each renewal date." else "A reminder on the renewal date lets you add it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = form.autoCreate, onCheckedChange = { on -> viewModel.update { it.copy(autoCreate = on) } })
            }
            // Spec 4.5: a reminder before it renews, so you can cancel first.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Remind me before it renews", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = form.remindDays != null,
                    onCheckedChange = { on ->
                        viewModel.update { it.copy(remindDays = if (on) 2 else null) }
                        if (on && !notificationsAllowed) onAllowNotifications()
                    },
                )
            }
            form.remindDays?.let { days ->
                val shown = SubscriptionReminders.cappedDays(days, form.cycle)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (shown == 1) "1 day before" else "$shown days before", modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.update { it.copy(remindDays = shown - 1) } }, enabled = shown > 1) {
                        AppIconView(AppIcon.Remove, "Fewer days")
                    }
                    IconButton(
                        onClick = { viewModel.update { it.copy(remindDays = shown + 1) } },
                        enabled = shown < (if (form.cycle == BillingCycle.WEEKLY) 6 else SubscriptionReminders.MAX_DAYS),
                    ) { AppIconView(AppIcon.Add, "More days") }
                }
                if (!notificationsAllowed) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Notifications are off", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onAllowNotifications) { Text("Turn on") }
                    }
                }
            }
            AppTextField(value = form.note, onValueChange = { v -> viewModel.update { it.copy(note = v) } }, label = "Note (optional)", singleLine = false)

            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton(text = "Save", onClick = { viewModel.save(onDone) }, modifier = Modifier.fillMaxWidth())

            if (saved != null) {
                OutlinedButton(onClick = { viewModel.setActive(saved.id, !saved.isActive); onDone() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (saved.isActive) "Cancel subscription" else "Restart subscription")
                }
                if (payments.isNotEmpty()) {
                    SectionHeading("Past payments")
                    payments.forEach { p ->
                        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
                            Text(LocalDate.parse(p.date).format(DAY), modifier = Modifier.weight(1f))
                            Text(Money.formatList(p.amountPaise))
                        }
                    }
                }
            }
        }
    }

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.parse(form.nextDue).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val day = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        viewModel.update { it.copy(nextDue = day) }
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}
