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
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.planning.domain.Tax80C
import com.darsh.expensetracker.feature.planning.domain.TaxItem
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy")

/** "80C this year" with a bar; tap to see what counted (spec 6.8). */
@Composable
internal fun TaxCard(items: List<TaxItem>, today: LocalDate) {
    var open by remember { mutableStateOf(false) }
    val total = Tax80C.total(items)
    AppCard(Modifier.fillMaxWidth().padding(top = Spacing.md).clickable { open = true }) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row {
                Text("80C this year", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text(Tax80C.yearLabel(today), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(Tax80C.summary(total), style = MaterialTheme.typography.bodyLarge)
            ProgressBar(Tax80C.fraction(total), if (total >= Tax80C.LIMIT_PAISE) AppTheme.money.income else MaterialTheme.colorScheme.primary)
            Text(
                if (items.isEmpty()) "Mark tags such as PPF or Life insurance as 80C in Settings > Tags, and tax saving (ELSS) funds in Investments."
                else "Tap to see what counted.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("80C, " + Tax80C.yearLabel(today)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (items.isEmpty()) Text("Nothing counted yet this year.")
                    items.forEach { i ->
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(i.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(i.date.format(DAY) + if (i.isElss) " · ELSS" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text((if (i.paise < 0) "−" else "") + Money.formatList(kotlin.math.abs(i.paise)))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("OK") } },
        )
    }
}
