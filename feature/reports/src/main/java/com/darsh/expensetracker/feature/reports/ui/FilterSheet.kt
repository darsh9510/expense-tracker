package com.darsh.expensetracker.feature.reports.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.reports.data.ReportRepository
import com.darsh.expensetracker.feature.reports.domain.CategoryInfo
import com.darsh.expensetracker.feature.reports.domain.ReportFilter
import com.darsh.expensetracker.feature.reports.domain.ReportFilter.Kind

/** The picked filters as chips, each with an × to remove it, plus Clear all (spec 5.8). */
@Composable
internal fun FilterChips(
    filter: ReportFilter,
    choices: ReportRepository.Choices?,
    categories: Map<String, CategoryInfo>,
    onToggle: (Kind, String) -> Unit,
    onClear: () -> Unit,
) {
    if (filter.isEmpty) return
    fun name(list: List<Pair<String, String>>?, id: String) = list?.firstOrNull { it.first == id }?.second ?: "Unknown"
    val chips = filter.accounts.map { Triple(Kind.ACCOUNT, it, name(choices?.accounts, it)) } +
        filter.categories.map { Triple(Kind.CATEGORY, it, categories[it]?.name ?: "Unknown") } +
        filter.tags.map { Triple(Kind.TAG, it, "#" + name(choices?.tags, it)) } +
        filter.people.map { Triple(Kind.PERSON, it, name(choices?.people, it)) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEach { (kind, id, label) ->
            InputChip(
                selected = true,
                onClick = { onToggle(kind, id) },
                label = { Text(label) },
                trailingIcon = { AppIconView(AppIcon.Close, "Remove", size = 18.dp) },
            )
        }
        TextButton(onClick = onClear) { Text("Clear all") }
    }
}

/** The sheet that picks filters: accounts, categories, tags and people (spec 5.8). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheet(
    filter: ReportFilter,
    choices: ReportRepository.Choices?,
    categories: Map<String, CategoryInfo>,
    onToggle: (Kind, String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md).padding(bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filter reports", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (!filter.isEmpty) TextButton(onClick = onClear) { Text("Clear all") }
            }
            Text("Net worth always shows all your money.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Group("Accounts", choices?.accounts.orEmpty(), filter.accounts) { onToggle(Kind.ACCOUNT, it) }
            // Categories with their subcategories right after them.
            val live = categories.values.filter { !it.isDeleted }
            val tops = live.filter { it.parentId == null }.sortedBy { it.name }
            val ordered = tops.flatMap { top -> listOf(top.id to top.name) + live.filter { it.parentId == top.id }.sortedBy { it.name }.map { it.id to (top.name + " › " + it.name) } }
            Group("Categories", ordered, filter.categories) { onToggle(Kind.CATEGORY, it) }
            Group("Tags", choices?.tags.orEmpty().map { it.first to "#" + it.second }, filter.tags) { onToggle(Kind.TAG, it) }
            Group("People", choices?.people.orEmpty(), filter.people) { onToggle(Kind.PERSON, it) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Group(title: String, items: List<Pair<String, String>>, picked: Set<String>, onToggle: (String) -> Unit) {
    if (items.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.sm))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        items.forEach { (id, name) -> FilterChip(selected = id in picked, onClick = { onToggle(id) }, label = { Text(name) }) }
    }
}
