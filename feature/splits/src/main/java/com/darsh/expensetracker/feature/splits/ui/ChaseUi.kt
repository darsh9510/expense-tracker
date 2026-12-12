package com.darsh.expensetracker.feature.splits.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.darsh.expensetracker.core.common.ChaseReminders
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * "Remind me to chase" on the page of someone who owes you (spec 14.4): chips for 3, 7 or 14 days and a day of your
 * own; once set, "Reminder on Sat, 19 Dec" with Change and Remove.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ChaseCard(day: LocalDate?, today: LocalDate, onSet: (LocalDate) -> Unit, onRemove: () -> Unit) {
    var changing by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("chase-card")) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (day != null && !changing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ChaseReminders.line(day), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).testTag("chase-line"))
                    TextButton(onClick = { changing = true }, modifier = Modifier.testTag("chase-change")) { Text("Change") }
                    TextButton(onClick = onRemove, modifier = Modifier.testTag("chase-remove")) { Text("Remove") }
                }
            } else {
                Text("Remind me to chase", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ChaseReminders.CHIPS.forEach { days ->
                        FilterChip(
                            selected = day == today.plusDays(days),
                            onClick = { onSet(today.plusDays(days)); changing = false },
                            label = { Text("$days days") },
                            modifier = Modifier.testTag("chase-$days"),
                        )
                    }
                    FilterChip(selected = false, onClick = { picking = true }, label = { Text("Pick a day") }, modifier = Modifier.testTag("chase-pick"))
                }
            }
        }
    }
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (day ?: today.plusDays(1)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val picked = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        // A past day would show at once; today is the earliest.
                        onSet(if (picked < today) today else picked)
                        changing = false
                    }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}
