package com.darsh.expensetracker.feature.splits.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import com.darsh.expensetracker.core.designsystem.IndianCommas
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.core.designsystem.rememberSteadyText
import com.darsh.expensetracker.feature.splits.domain.EventItem
import com.darsh.expensetracker.feature.splits.domain.PersonItem
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.splits.domain.SplitMethod
import com.darsh.expensetracker.feature.splits.domain.Splits

/**
 * The "Split" part of the expense screen (spec 3.3): a switch, who's in, how to split, and each
 * person's amount as you type. [split] null means the bill is all yours. [totalPaise] is the bill
 * as typed so far, or null while the amount box is empty.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SplitEditor(
    split: SplitForm?,
    totalPaise: Long?,
    people: List<PersonItem>,
    onChange: (SplitForm?) -> Unit,
    onAddPerson: (name: String, added: (String) -> Unit) -> Unit,
    /** Events the bill can belong to (spec 3.5). */
    events: List<EventItem> = emptyList(),
) {
    var picking by remember { mutableStateOf(false) }
    var pickingPayer by remember { mutableStateOf(false) }
    val names = people.associate { it.id to it.name }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AppIconView(AppIcon.Split, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(start = Spacing.sm)) {
            Text("Split", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (split == null) "Shared with friends? Only your share counts as your spending." else "Only your share counts as your spending.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = split != null, onCheckedChange = { on -> onChange(if (on) SplitForm() else null) })
    }
    if (split == null) return

    // Who paid (spec 3.4): you, or someone else, in which case no money left your accounts.
    SectionHeading("Paid by")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        FilterChip(selected = split.paidBy == null, onClick = { onChange(split.withPaidBy(null)) }, label = { Text("You") })
        split.people.forEach { id ->
            FilterChip(selected = split.paidBy == id, onClick = { onChange(split.withPaidBy(id)) }, label = { Text(names[id] ?: "Someone") })
        }
        AssistChip(onClick = { pickingPayer = true }, label = { Text("Someone else") }, leadingIcon = { AppIconView(AppIcon.PersonAdd, null, size = 18.dp) })
    }
    split.paidBy?.let { payer ->
        val payerName = names[payer] ?: "them"
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("I only know my share", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = split.onlyMyShare, onCheckedChange = { onChange(split.copy(onlyMyShare = it)) })
        }
        Text(
            if (split.onlyMyShare) "Type your share as the amount above. You'll owe it to $payerName, and it counts as your spending."
            else "Only your share is tracked: you'll owe it to $payerName. What the others owe $payerName is between them.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (pickingPayer) {
        PersonPickerDialog(
            people = people.filter { !it.isArchived && it.id != split.paidBy },
            onPick = { id -> onChange(split.withPaidBy(id)); pickingPayer = false },
            onNew = { name -> onAddPerson(name) { id -> onChange(split.withPaidBy(id)) }; pickingPayer = false },
            onDismiss = { pickingPayer = false },
        )
    }
    if (split.onlyMyShare && split.paidBy != null) {
        EventPicker(events, split.eventId) { onChange(split.copy(eventId = it)) }
        val problem = totalPaise?.let { Splits.error(it, split.toPlan(it)) }
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        return
    }

    SectionHeading("Split with")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        // You're always in, except when you paid for the others and had no share (spec 3.3).
        FilterChip(
            selected = split.includeMe,
            onClick = { onChange(split.withMe(!split.includeMe)) },
            enabled = split.paidBy == null,
            label = { Text("You") },
        )
        split.people.forEach { id ->
            InputChip(
                selected = true,
                onClick = { onChange(split.withoutPerson(id).let { if (it.paidBy == id) it.withPaidBy(null) else it }) },
                label = { Text(names[id] ?: "Someone") },
                trailingIcon = { AppIconView(AppIcon.Close, "Remove", size = 16.dp) },
            )
        }
        AssistChip(onClick = { picking = true }, label = { Text("Add person") }, leadingIcon = { AppIconView(AppIcon.PersonAdd, null, size = 18.dp) })
    }

    SectionHeading("How to split")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SplitMethod.entries.forEach { m ->
            FilterChip(selected = split.method == m, onClick = { onChange(split.withMethod(m)) }, label = { Text(m.label) })
        }
    }

    val plan = split.toPlan(totalPaise ?: 0)
    val amounts = totalPaise?.let { Splits.amounts(it, plan) }
    split.keys.forEachIndexed { i, key ->
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (key == SplitForm.ME) "You" else names[key] ?: "Someone",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            if (split.method != SplitMethod.EQUAL) {
                // Each row keeps its own typed text, so the keyboard stays steady (issue 87).
                val (field, setField) = rememberSteadyText(split.inputs[key].orEmpty()) { v -> onChange(split.withInput(key, v)) }
                OutlinedTextField(
                    value = field,
                    onValueChange = { if (',' !in it.text) setField(it) },
                    singleLine = true,
                    prefix = rupeePrefix.takeIf { split.method == SplitMethod.EXACT },
                    suffix = when (split.method) {
                        SplitMethod.PERCENT -> percentSuffix
                        SplitMethod.SHARES -> sharesSuffix
                        else -> null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    visualTransformation = if (split.method == SplitMethod.EXACT) IndianCommas else VisualTransformation.None,
                    modifier = Modifier.width(120.dp),
                )
                Spacer(Modifier.width(Spacing.sm))
            }
            if (split.method != SplitMethod.EXACT) {
                Text(
                    amounts?.getOrNull(i)?.let(Money::formatList) ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(88.dp),
                )
            }
        }
    }
    EventPicker(events, split.eventId) { onChange(split.copy(eventId = it)) }

    // "₹200 left to assign" until it adds up. With nobody picked yet there's no red line: Save explains it in a pop-up (Darsh, 10 Dec 2026).
    val problem = totalPaise?.takeIf { plan.people.isNotEmpty() }?.let { Splits.error(it, plan) }
    problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }

    if (picking) {
        // Tick several people at once (Darsh, 11 Dec 2026).
        PeoplePickerDialog(
            people = people.filter { !it.isArchived && it.id !in split.people },
            onAddPerson = onAddPerson,
            onDone = { ids -> onChange(split.withPeople(ids)); picking = false },
            onDismiss = { picking = false },
        )
    }
}

private val rupeePrefix: @Composable () -> Unit = { Text("₹") }
private val percentSuffix: @Composable () -> Unit = { Text("%") }
private val sharesSuffix: @Composable () -> Unit = { Text("x") }

/**
 * Pick someone (spec 3.1): a search box that finds people by name, and "Add <name>" for someone new,
 * without leaving the screen. Archived people aren't offered.
 */
@Composable
fun PersonPickerDialog(people: List<PersonItem>, onPick: (String) -> Unit, onNew: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val found = people.filter { it.name.contains(query.trim(), ignoreCase = true) }.sortedBy { it.name.lowercase() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add person") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("Search or type a new name") },
                    leadingIcon = { AppIconView(AppIcon.Search, null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(found, key = { it.id }) { p ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(p.id) }.padding(vertical = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Initial(p.name, size = 32)
                            Text(p.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = Spacing.md))
                        }
                    }
                    val name = query.trim()
                    if (name.isNotEmpty() && found.none { it.name.equals(name, ignoreCase = true) }) {
                        item(key = "new") {
                            Row(
                                Modifier.fillMaxWidth().clickable { onNew(name) }.padding(vertical = Spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIconView(AppIcon.PersonAdd, null, tint = MaterialTheme.colorScheme.primary)
                                Text("Add \"$name\" as a new person", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = Spacing.md))
                            }
                        }
                    }
                    if (found.isEmpty() && name.isEmpty()) {
                        item(key = "empty") { Text("Type a name to add someone new.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Pick people for a split, several at once (Darsh, 11 Dec 2026): tick everyone, then "Add". A search box finds people
 * by name, and "Add <name>" makes someone new and ticks them. Archived people aren't offered.
 */
@Composable
fun PeoplePickerDialog(
    people: List<PersonItem>,
    onAddPerson: (String, (String) -> Unit) -> Unit,
    onDone: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(listOf<String>()) }
    /** People added from here, shown in the list straight away. */
    var added by remember { mutableStateOf(listOf<PersonItem>()) }
    val everyone = (people + added).distinctBy { it.id }
    val found = everyone.filter { it.name.contains(query.trim(), ignoreCase = true) }.sortedBy { it.name.lowercase() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Split with") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("Search or type a new name") },
                    leadingIcon = { AppIconView(AppIcon.Search, null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(found, key = { it.id }) { p ->
                        val on = p.id in picked
                        Row(
                            Modifier.fillMaxWidth().clickable { picked = if (on) picked - p.id else picked + p.id }.padding(vertical = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.Checkbox(checked = on, onCheckedChange = { picked = if (on) picked - p.id else picked + p.id })
                            Initial(p.name, size = 32)
                            Text(p.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = Spacing.md))
                        }
                    }
                    val name = query.trim()
                    if (name.isNotEmpty() && found.none { it.name.equals(name, ignoreCase = true) }) {
                        item(key = "new") {
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    onAddPerson(name) { id ->
                                        added = added + PersonItem(id = id, name = name, phone = null, note = null, isArchived = false, balancePaise = 0L, entryCount = 0)
                                        picked = picked + id
                                    }
                                    query = ""
                                }.padding(vertical = Spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIconView(AppIcon.PersonAdd, null, tint = MaterialTheme.colorScheme.primary)
                                Text("Add \"$name\" as a new person", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = Spacing.md))
                            }
                        }
                    }
                    if (found.isEmpty() && name.isEmpty()) {
                        item(key = "empty") { Text("Type a name to add someone new.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone(picked) }, enabled = picked.isNotEmpty()) {
                Text(if (picked.size <= 1) "Add" else "Add ${picked.size} people")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
