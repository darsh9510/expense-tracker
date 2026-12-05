package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.IncomeLine
import com.darsh.expensetracker.feature.transactions.domain.Recurring
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy")
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy")

/** Salary and allowance, each on its own line with this month's and this year's total (specs 4.7 and 4.8). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomeScreen(
    viewModel: IncomeViewModel,
    onBack: () -> Unit,
    onEditSalary: () -> Unit,
    onLogAllowance: () -> Unit,
    notificationsAllowed: Boolean = true,
    onAllowNotifications: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reminderDay by viewModel.reminderDay.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Income") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        val s = state ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            // Salary (spec 4.7).
            AppCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(s.salary?.name ?: "Salary", style = MaterialTheme.typography.titleMedium)
                    val rule = s.salaryRule
                    when {
                        s.salary == null -> Text("Set up your salary once and it's added on payday every month.", style = MaterialTheme.typography.bodyMedium)
                        rule == null -> Text("Its recurring rule was deleted. Set it up again.", style = MaterialTheme.typography.bodyMedium)
                        rule.endDate != null && LocalDate.parse(rule.endDate) < LocalDate.now() ->
                            Text("Stopped after " + LocalDate.parse(rule.endDate).format(DAY), style = MaterialTheme.typography.bodyMedium)
                        else -> Text(
                            Money.formatList(rule.draft.amountPaise ?: 0) + " on the " + ordinal(rule.dayOfMonth ?: 1) +
                                ", next on " + LocalDate.parse(rule.nextDate).format(DAY),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Totals(s.salaryLine)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        OutlinedButton(onClick = onEditSalary) { Text(if (s.salary == null) "Set up salary" else "Change salary") }
                    }
                }
            }

            // Allowance (spec 4.8).
            AppCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(s.allowance?.name ?: "Allowance from dad", style = MaterialTheme.typography.titleMedium)
                    Totals(s.allowanceLine)
                    if (s.allowanceLine.latest.isNotEmpty()) {
                        Text(
                            "Latest: " + s.allowanceLine.latest.joinToString(", ") {
                                Money.formatList(it.amountPaise) + " on " + LocalDate.parse(it.date).format(DateTimeFormatter.ofPattern("d MMM"))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PrimaryButton(text = "Log allowance", onClick = onLogAllowance, modifier = Modifier.fillMaxWidth())
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Remind me to log it", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = reminderDay != null,
                            onCheckedChange = { on ->
                                viewModel.setReminderDay(if (on) 1 else null)
                                if (on && !notificationsAllowed) onAllowNotifications()
                            },
                        )
                    }
                    reminderDay?.let { day ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("On the " + ordinal(day) + ", unless it's logged already", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            IconButton(onClick = { viewModel.setReminderDay(if (day == 1) 31 else day - 1) }) { AppIconView(AppIcon.Remove, "Earlier") }
                            IconButton(onClick = { viewModel.setReminderDay(if (day == 31) 1 else day + 1) }) { AppIconView(AppIcon.Add, "Later") }
                        }
                        if (!notificationsAllowed) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Notifications are off", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                                TextButton(onClick = onAllowNotifications) { Text("Turn on") }
                            }
                        }
                    }
                }
            }

            if (s.otherRules.isNotEmpty()) {
                SectionHeading("Other recurring income")
                s.otherRules.forEach { r ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.bodyLarge)
                            Text(Recurring.describe(r), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { viewModel.makeSalary(r.id) }) { Text("Make it my salary") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Totals(line: IncomeLine) {
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
        Column(Modifier.weight(1f)) {
            Text("This month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Money.formatList(line.monthPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.weight(1f)) {
            Text("This year", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Money.formatList(line.yearPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun ordinal(day: Int): String = day.toString() + when {
    day % 100 in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}

/** Set up or change the salary (spec 4.7). A change applies from a payday still to come. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SalaryScreen(viewModel: IncomeViewModel, onDone: () -> Unit) {
    LaunchedEffect(Unit) { viewModel.startSalary() }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmStop by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Salary") },
                navigationIcon = { IconButton(onClick = onDone) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppTextField(value = form.name, onValueChange = { v -> viewModel.update { it.copy(name = v) } }, label = "Name")
            AmountField(value = form.amountText, onValueChange = { v -> viewModel.update { it.copy(amountText = v) } }, label = "Amount each month")
            AppTextField(
                value = form.paydayText,
                onValueChange = { v -> viewModel.update { it.copy(paydayText = v.filter(Char::isDigit).take(2)) } },
                label = "Payday (day of the month)",
                keyboardType = KeyboardType.Number,
            )
            SectionHeading("Arrives in")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                accounts.forEach { a ->
                    FilterChip(selected = form.accountId == a.id, onClick = { viewModel.update { it.copy(accountId = a.id) } }, label = { Text(a.name) })
                }
            }
            SectionHeading(if (state?.salary == null) "Starts from" else "Changes from")
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.update { it.copy(fromMonth = it.fromMonth.minusMonths(1)) } }) { AppIconView(AppIcon.Remove, "Earlier month") }
                Text(form.fromMonth.format(MONTH), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = { viewModel.update { it.copy(fromMonth = it.fromMonth.plusMonths(1)) } }) { AppIconView(AppIcon.Add, "Later month") }
            }
            Text(
                "Salary already added keeps its amount. The change applies from that month's payday.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton(text = "Save", onClick = { viewModel.saveSalary(onDone) }, modifier = Modifier.fillMaxWidth())

            if (state?.salaryRule != null && state?.salaryRule?.endDate == null) {
                if (!confirmStop) {
                    TextButton(onClick = { confirmStop = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Stop salary", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Text("Stop after today? Salary already added stays.", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        OutlinedButton(onClick = { confirmStop = false }) { Text("Keep it") }
                        OutlinedButton(onClick = { viewModel.stopSalary(LocalDate.now(), onDone) }) { Text("Stop") }
                    }
                }
            }
        }
    }
}
