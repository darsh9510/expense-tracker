package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.EvenGrid
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.CategoryGroup
import com.darsh.expensetracker.feature.transactions.domain.EntryLayout
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The parts of the Add entry screen in summary rows (D-35): one row per thing to fill, each with its own coloured icon. */

internal enum class Sheet { CATEGORY, ACCOUNT, TO_ACCOUNT, WHEN }

/** Where a row's text starts: past the icon, so chips under a row line up with its text. */
internal val RowIndent = 16.dp + 36.dp + 16.dp

/** Fixed colours for the rows that aren't a category, so each part looks different at a glance. */
internal class RowTints(val account: Color, val date: Color, val note: Color) {
    companion object {
        fun of(dark: Boolean) = if (dark) {
            RowTints(account = Color(0xFF7EE2A8), date = Color(0xFFFFD76A), note = Color(0xFFB9A6FF))
        } else {
            RowTints(account = Color(0xFF14744A), date = Color(0xFF8A6100), note = Color(0xFF5B45C2))
        }
    }
}

internal fun accountIcon(type: String?): AppIcon = when (type?.uppercase()) {
    "CASH" -> AppIcon.Cash
    "BANK" -> AppIcon.Bank
    "CARD", "CREDIT_CARD" -> AppIcon.CreditCard
    "INVESTMENT" -> AppIcon.Investment
    else -> AppIcon.Wallet
}

/** Expense, Income, Transfer as one pill switch in the top bar. */
@Composable
internal fun TypeSwitch(selected: EntryType, onPick: (EntryType) -> Unit) {
    Row(
        Modifier.clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(EntryType.EXPENSE, EntryType.INCOME, EntryType.TRANSFER).forEach { t ->
            val on = t == selected
            val fill = when (t) {
                EntryType.EXPENSE -> AppTheme.money.expense
                EntryType.INCOME -> AppTheme.money.income
                else -> MaterialTheme.colorScheme.primary
            }
            Box(
                Modifier.clip(MaterialTheme.shapes.extraLarge)
                    .background(if (on) fill else Color.Transparent)
                    .clickable(role = Role.Tab) { onPick(t) }
                    .heightIn(min = 36.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    t.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** One row: coloured icon, a small label, what's chosen, and an arrow. Tapping opens its sheet. */
@Composable
internal fun PickRowCard(icon: AppIcon, tint: Color, label: String, value: String?, placeholder: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().testTag("row-" + label.substringBefore(" ·")).clickable(onClickLabel = "Change $label", onClick = onClick).heightIn(min = 64.dp).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconBubble(icon, tint, size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value ?: placeholder,
                style = MaterialTheme.typography.titleMedium,
                color = if (value != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AppIconView(AppIcon.ChevronRight, null, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = RowIndent), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

/** The note, typed straight into its row. */
@Composable
internal fun NoteRow(note: String, tint: Color, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconBubble(AppIcon.Edit, tint, size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text("Note", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface)
            BasicTextField(
                value = note,
                onValueChange = onChange,
                textStyle = style,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box {
                        if (note.isEmpty()) Text("Add a note (optional)", style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                        inner()
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntrySheet(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
            Spacer(Modifier.height(Spacing.md))
        }
    }
}

/** Every category as a grid of icons, most used first, with a search box. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategorySheet(groups: List<CategoryGroup>, selected: String?, onClose: () -> Unit, onNew: ((String) -> Unit)? = null, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    EntrySheet("Category", onClose) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search categories") },
            leadingIcon = { AppIconView(AppIcon.Search, null, size = 20.dp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val shown = groups.filter { g -> EntryLayout.matches(g.category.name, query) || g.subcategories.any { EntryLayout.matches(it.name, query) } }
        if (shown.isEmpty()) Text("No category called \"${query.trim()}\".", color = MaterialTheme.colorScheme.onSurfaceVariant)
        EvenGrid(shown) { g ->
            val c = g.category
            val on = c.id == selected
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                    .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onPick(c.id) }
                    .padding(vertical = Spacing.sm, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconBubble(categoryIcon(c.icon), hexColor(c.color), size = 44.dp)
                Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
        // A new category without leaving the entry (D-42).
        if (onNew != null) {
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onNew(query.trim()) }.heightIn(min = 56.dp).padding(horizontal = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                IconBubble(AppIcon.Add, MaterialTheme.colorScheme.primary, size = 36.dp)
                Text(if (query.isBlank()) "New category" else "New category \"${query.trim()}\"", style = MaterialTheme.typography.titleMedium)
            }
        }
        Text("Most used come first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The accounts as a list, the chosen one ticked, and "New account" at the end. */
@Composable
internal fun AccountSheet(
    title: String,
    accounts: List<AccountWithBalance>,
    selected: String?,
    onNew: () -> Unit,
    onClose: () -> Unit,
    onPick: (String) -> Unit,
) {
    EntrySheet(title, onClose) {
        Column {
            accounts.forEach { a ->
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onPick(a.id) }.heightIn(min = 56.dp).padding(horizontal = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    IconBubble(accountIcon(a.type), MaterialTheme.colorScheme.primary, size = 36.dp)
                    Text(a.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (a.id == selected) AppIconView(AppIcon.Check, "Chosen", tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (accounts.isEmpty()) Text("No other account yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.sm))
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onNew).heightIn(min = 56.dp).padding(horizontal = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                IconBubble(AppIcon.Add, MaterialTheme.colorScheme.onSurfaceVariant, size = 36.dp)
                Text("New account", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Today, Yesterday or another day, and the time. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WhenSheet(
    day: LocalDate,
    today: LocalDate,
    time: String?,
    onDay: (LocalDate) -> Unit,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
    onClose: () -> Unit,
) {
    EntrySheet("When", onClose) {
        Text("Day", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            FilterChip(selected = day == today, onClick = { onDay(today) }, label = { Text("Today") })
            FilterChip(selected = day == today.minusDays(1), onClick = { onDay(today.minusDays(1)) }, label = { Text("Yesterday") })
            val other = day != today && day != today.minusDays(1)
            FilterChip(
                selected = other,
                onClick = onPickDate,
                label = { Text(if (other) day.format(DateTimeFormatter.ofPattern("d MMM yyyy")) else "Pick a date") },
                leadingIcon = { AppIconView(AppIcon.Calendar, null, size = 18.dp) },
            )
        }
        Text("Time", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilterChip(
            selected = time != null,
            onClick = onPickTime,
            label = { Text(time ?: "No time") },
            leadingIcon = { AppIconView(AppIcon.Time, null, size = 18.dp) },
        )
        Text(
            "Without a time, the entry goes at the end of its day.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * A new category, or a subcategory of [parentName], from inside an entry (D-42). A category gets a name, an
 * icon and a colour; a subcategory only a name (it takes its parent's look). [onAdd] calls back with an error or null.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NewCategoryDialog(
    parentName: String?,
    startName: String = "",
    onAdd: (name: String, icon: String, color: String, done: (String?) -> Unit) -> Unit,
    onClose: () -> Unit,
) {
    var name by remember { mutableStateOf(startName) }
    var icon by remember { mutableStateOf(AppIcon.Category) }
    var color by remember { mutableStateOf(categoryColors[10]) }
    var error by remember { mutableStateOf<String?>(null) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (parentName == null) "New category" else "New subcategory of $parentName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Name") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { e -> { Text(e) } },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (parentName == null) {
                    Text("Icon", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        categoryIcons.forEach { i ->
                            Box(
                                Modifier.clip(MaterialTheme.shapes.small)
                                    .background(if (i == icon) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                                    .clickable { icon = i }.padding(4.dp),
                            ) { IconBubble(i, hexColor(color), size = 32.dp) }
                        }
                    }
                    Text("Colour", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        categoryColors.forEach { c ->
                            Box(
                                Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape).background(hexColor(c))
                                    .clickable(onClickLabel = "Colour $c") { color = c },
                                contentAlignment = Alignment.Center,
                            ) { if (c == color) AppIconView(AppIcon.Check, "Chosen", size = 18.dp, tint = Color.White) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onAdd(name, icon.name, color) { e -> if (e == null) onClose() else error = e } }) { Text("Add") }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onClose) { Text("Cancel") } },
    )
}
