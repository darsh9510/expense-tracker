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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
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

/**
 * The sheet that picks filters (spec 5.8), kept calm (issue 192): four folded rows, Accounts, Categories, Tags and
 * People, each saying what's picked. One opens at a time. Categories shows only main categories; a picked one shows
 * its subcategories underneath, to narrow it down.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheet(
    filter: ReportFilter,
    choices: ReportRepository.Choices?,
    categories: Map<String, CategoryInfo>,
    onToggle: (Kind, String) -> Unit,
    onSet: (ReportFilter) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val live = categories.values.filter { !it.isDeleted }
    val tops = live.filter { it.parentId == null }.sortedBy { it.name.lowercase() }
    val subsOf = tops.associate { t -> t.id to live.filter { it.parentId == t.id }.sortedBy { it.name.lowercase() } }
    fun names(list: List<Pair<String, String>>?, picked: Set<String>) = list.orEmpty().filter { it.first in picked }.map { it.second }
    val pickedCats = filter.categories.mapNotNull { id -> categories[id]?.let { c -> c.parentId?.let { p -> categories[p]?.name + " › " + c.name } ?: c.name } }.sorted()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md).padding(bottom = Spacing.lg).testTag("filter-sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = Spacing.sm)) {
                Text("Filter reports", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (!filter.isEmpty) TextButton(onClick = onClear) { Text("Clear all") }
            }
            Section("Accounts", ReportFilter.summary(names(choices?.accounts, filter.accounts), "All accounts"), open == "a", { open = if (open == "a") null else "a" }, choices?.accounts.isNullOrEmpty()) {
                Chips(choices?.accounts.orEmpty(), filter.accounts) { onToggle(Kind.ACCOUNT, it) }
            }
            Section("Categories", ReportFilter.summary(pickedCats, "All categories"), open == "c", { open = if (open == "c") null else "c" }, tops.isEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    tops.forEach { t ->
                        val subs = subsOf[t.id].orEmpty().map { it.id }
                        val pick = filter.pickOf(t.id, subs)
                        FilterChip(
                            selected = pick != ReportFilter.Pick.NONE,
                            onClick = { onSet(filter.tapTop(t.id, subs)) },
                            label = { Text(if (pick == ReportFilter.Pick.SOME) "${t.name} (part)" else t.name) },
                            modifier = Modifier.testTag("filter-cat-${t.id}"),
                        )
                    }
                }
                // Subcategories only for the main categories you picked.
                tops.forEach { t ->
                    val subs = subsOf[t.id].orEmpty()
                    if (subs.isEmpty() || filter.pickOf(t.id, subs.map { it.id }) == ReportFilter.Pick.NONE) return@forEach
                    Text("Only part of ${t.name}?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.sm))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        subs.forEach { s ->
                            FilterChip(selected = s.id in filter.categories, onClick = { onSet(filter.tapSub(t.id, s.id)) }, label = { Text(s.name) }, modifier = Modifier.testTag("filter-sub-${s.id}"))
                        }
                    }
                }
            }
            Section("Tags", ReportFilter.summary(names(choices?.tags, filter.tags).map { "#$it" }, "Any tag"), open == "t", { open = if (open == "t") null else "t" }, choices?.tags.isNullOrEmpty()) {
                Chips(choices?.tags.orEmpty().map { it.first to "#" + it.second }, filter.tags) { onToggle(Kind.TAG, it) }
            }
            Section("People", ReportFilter.summary(names(choices?.people, filter.people), "Anyone"), open == "p", { open = if (open == "p") null else "p" }, choices?.people.isNullOrEmpty()) {
                Chips(choices?.people.orEmpty(), filter.people) { onToggle(Kind.PERSON, it) }
            }
            if (!filter.isEmpty) Text(
                "Net worth always shows all your money.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.md),
            )
        }
    }
}

/** One folded row: its name and what's picked; tap to open its choices. */
@Composable
private fun Section(title: String, summary: String, isOpen: Boolean, onTap: () -> Unit, empty: Boolean, content: @Composable () -> Unit) {
    if (empty) return
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClickLabel = if (isOpen) "Fold $title" else "Open $title", onClick = onTap)
            .heightIn(min = 56.dp).padding(vertical = Spacing.sm).testTag("filter-section-$title"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.rotate(if (isOpen) 270f else 90f))
    }
    AnimatedVisibility(visible = isOpen) {
        Column(Modifier.fillMaxWidth().padding(bottom = Spacing.md)) { content() }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(items: List<Pair<String, String>>, picked: Set<String>, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        items.forEach { (id, name) -> FilterChip(selected = id in picked, onClick = { onToggle(id) }, label = { Text(name) }) }
    }
}
