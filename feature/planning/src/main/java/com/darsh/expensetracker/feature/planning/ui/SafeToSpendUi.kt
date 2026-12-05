package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.planning.domain.Planner
import com.darsh.expensetracker.feature.planning.domain.SafeToSpend
import java.time.format.DateTimeFormatter

private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM")

/** Safe to spend on Home (spec 6.3). Tap it to see each line of the sum. */
@Composable
fun SafeToSpendCard(viewModel: PlanViewModel) {
    val value by viewModel.safeToSpend.collectAsStateWithLifecycle()
    val s = value ?: return
    var open by remember { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth().clickable { open = true }) {
        Column(Modifier.padding(Spacing.md)) {
            Text("Safe to spend this month", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                Planner.headline(s),
                style = MaterialTheme.typography.headlineSmall,
                color = if (s.totalPaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface,
            )
            Planner.perDayText(s)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
    if (open) SafeToSpendBreakdown(s, onClose = { open = false })
}

@Composable
private fun SafeToSpendBreakdown(s: SafeToSpend, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("How it's worked out") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Line("Cash, bank and UPI", s.moneyPaise, minus = false)
                Line("Owed on cards", s.cardOwedPaise, minus = true)
                if (s.bills.isEmpty()) Line("Bills still to come this month", 0, minus = true)
                s.bills.forEach { b -> Line(b.name + " · " + b.date.format(DAY_MONTH), b.amountPaise, minus = true) }
                Line("Goal plans not yet set aside", s.goalsPaise, minus = true)
                HorizontalDivider()
                Row {
                    Text("Safe to spend", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(Money.formatList(s.totalPaise), fontWeight = FontWeight.SemiBold, color = if (s.totalPaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    "Only accounts that count in net worth are used. Salary still to come isn't added: this is what you can spend from the money you have now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("OK") } },
    )
}

@Composable
private fun Line(label: String, paise: Long, minus: Boolean) {
    Row {
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text((if (minus && paise != 0L) "− " else "") + Money.formatList(paise))
    }
}
