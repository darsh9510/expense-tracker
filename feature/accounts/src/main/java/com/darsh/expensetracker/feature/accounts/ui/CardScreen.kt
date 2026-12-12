package com.darsh.expensetracker.feature.accounts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.CardCycle
import com.darsh.expensetracker.core.common.CardReminders
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.database.CardView
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import java.time.format.DateTimeFormatter

/**
 * A credit card's bill (spec 4.2): what the last statement says, what is still due, and what you've spent since.
 * [extra] is where the due reminder and Pay button go (spec 4.3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardScreen(
    viewModel: AccountsViewModel,
    accountId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    /** Pay the bill: opens a transfer into the card filled with what is still due (spec 4.3). */
    onPay: (amountPaise: Long) -> Unit = {},
    /** Whether the app may show notifications, and a way to ask. */
    notificationsAllowed: Boolean = true,
    onAllowNotifications: () -> Unit = {},
    extra: @Composable ColumnScope.(CardView) -> Unit = {},
    /** The account page's buttons, balance line and entries (spec 13.1), under the bill. */
    below: @Composable ColumnScope.() -> Unit = {},
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val cards by viewModel.cardViews.collectAsStateWithLifecycle()
    val account = accounts.firstOrNull { it.id == accountId }
    val view = cards[accountId]

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(account?.name ?: "Card") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = { IconButton(onClick = onEdit) { AppIconView(AppIcon.Edit, "Edit card") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (view == null) {
                Text(
                    "Add the card's statement day and due day to see what you owe on each bill.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                PrimaryButton(text = "Add bill days", onClick = onEdit, modifier = Modifier.fillMaxWidth())
                below()
                return@Column
            }
            val s = view.status
            val dayMonth = DateTimeFormatter.ofPattern("d MMM")
            AppCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text("Last bill", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    when {
                        s.lastStatement == null -> Text("No statement yet", style = MaterialTheme.typography.headlineSmall)
                        s.isPaid -> Text("Paid", style = MaterialTheme.typography.headlineSmall, color = AppTheme.money.income)
                        else -> {
                            Text(Money.formatList(s.billedLeft), style = MaterialTheme.typography.headlineMedium, color = AppTheme.money.expense)
                            Text("due on " + s.dueDate!!.format(dayMonth), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (s.lastStatement != null) {
                        val paid = s.billedPaise - s.billedLeft
                        Text(
                            "Statement of " + s.lastStatement!!.format(dayMonth) + ": " + Money.formatList(s.billedPaise) +
                                if (paid > 0 && !s.isPaid) ", " + Money.formatList(paid) + " paid" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            AppCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Line(if (s.lastStatement == null) "Spent so far" else "Unbilled since " + s.lastStatement!!.format(dayMonth), Money.formatList(s.unbilledPaise))
                    if (s.creditPaise > 0) Line("In your favour", Money.formatList(s.creditPaise))
                    s.availablePaise?.let {
                        HorizontalDivider()
                        Line("Available of " + Money.formatList(view.card.creditLimitPaise ?: 0), Money.formatList(it))
                    }
                }
            }
            Text(
                "Statement on the " + ordinal(view.card.statementDay) + ", due on the " + ordinal(view.card.dueDay) + " of each month.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!s.isPaid && s.lastStatement != null) {
                PrimaryButton(text = "Pay " + Money.formatList(s.billedLeft), onClick = { onPay(s.billedLeft) }, modifier = Modifier.fillMaxWidth())
            }
            DueReminder(
                days = view.card.reminderDaysBefore.takeIf { it >= 0 },
                onChange = { d ->
                    viewModel.setCardReminder(accountId, d)
                    if (d != null && !notificationsAllowed) onAllowNotifications()
                },
                notificationsAllowed = notificationsAllowed,
                onAllowNotifications = onAllowNotifications,
            )
            extra(view)
            below()
        }
    }
}

/** "Remind me" with the number of days before the due date (spec 4.3). */
@Composable
private fun DueReminder(days: Int?, onChange: (Int?) -> Unit, notificationsAllowed: Boolean, onAllowNotifications: () -> Unit) {
    AppCard {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(AppIcon.Notifications, null)
                Text("Remind me before it's due", modifier = Modifier.weight(1f).padding(start = Spacing.sm), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = days != null, onCheckedChange = { on -> onChange(if (on) 3 else null) })
            }
            if (days != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (days) { 0 -> "Only on the due date"; 1 -> "1 day before, and on the due date"; else -> "$days days before, and on the due date" },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    IconButton(onClick = { onChange(days - 1) }, enabled = days > 0) { AppIconView(AppIcon.Remove, "Fewer days") }
                    IconButton(onClick = { onChange(days + 1) }, enabled = days < CardReminders.MAX_DAYS) { AppIconView(AppIcon.Add, "More days") }
                }
                if (!notificationsAllowed) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Notifications are off", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = onAllowNotifications) { Text("Turn on") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** 1st, 2nd, 3rd, 4th ... 21st, 22nd, 31st. */
fun ordinal(day: Int): String = day.toString() + when {
    day % 100 in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}
