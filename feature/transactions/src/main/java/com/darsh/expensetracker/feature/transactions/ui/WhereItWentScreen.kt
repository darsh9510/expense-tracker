package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.EmptyState
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.ProgressLine
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * Every category you spent in this month, with the same bars as Home's "Where it went" card (spec 10.4 item 4).
 * Tapping a category shows its subcategories and its entries.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhereItWentScreen(
    viewModel: ListViewModel,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    /** Each category opens its own page (spec 13.3). Null keeps the old fold-out list. */
    onOpenCategory: ((String) -> Unit)? = null,
) {
    val thisMonth by viewModel.thisMonth.collectAsStateWithLifecycle()
    val refunds by viewModel.thisMonthRefunds.collectAsStateWithLifecycle()
    val summary = EntryList.summary(thisMonth, refunds, top = Int.MAX_VALUE)
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val month = com.darsh.expensetracker.core.common.PayMonth.now().format(DateTimeFormatter.ofPattern("MMMM"))

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Where it went") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        if (summary.topCategories.isEmpty()) {
            EmptyState(AppIcon.Category, "Nothing spent in $month yet.", Modifier.padding(padding))
            return@Scaffold
        }
        val most = summary.topCategories.maxOf { it.paise }.coerceAtLeast(1)
        LazyColumn(
            Modifier.padding(padding).fillMaxSize().testTag("where-it-went"),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item {
                Text("Spent in $month: " + Money.formatList(summary.spentPaise), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(summary.topCategories, key = { it.categoryId }) { c ->
                val color = hexColor(c.color ?: "#78909C")
                val isOpen = open == c.categoryId
                AppCard {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { if (onOpenCategory != null) onOpenCategory(c.categoryId) else open = if (isOpen) null else c.categoryId },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBubble(categoryIcon(c.icon ?: "Category"), color, size = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(Money.formatList(c.paise), style = MaterialTheme.typography.titleSmall)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                                    ProgressLine(c.paise.toFloat() / most, color, Modifier.weight(1f))
                                    Text("${EntryList.percentOf(c.paise, summary.spentPaise)}%", style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = Spacing.sm).width(40.dp))
                                }
                            }
                            if (onOpenCategory != null) AppIconView(AppIcon.ChevronRight, "Open ${c.name}") else AppIconView(if (isOpen) AppIcon.ExpandLess else AppIcon.ExpandMore, if (isOpen) "Hide ${c.name}" else "Show ${c.name}")
                        }
                        if (isOpen) {
                            val parts = EntryList.categoryParts(thisMonth, refunds, c.categoryId)
                            // Subcategories first, with the same bars, when there is more than one line.
                            if (parts.size > 1 || parts.firstOrNull()?.name != EntryList.NO_SUBCATEGORY) {
                                val top = parts.maxOf { it.paise }.coerceAtLeast(1)
                                parts.forEach { p ->
                                    Column(Modifier.padding(start = 48.dp)) {
                                        Row {
                                            Text(p.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                                            Text((if (p.paise < 0) "-" else "") + Money.formatList(kotlin.math.abs(p.paise)), style = MaterialTheme.typography.bodyMedium)
                                        }
                                        if (p.paise > 0) ProgressLine(p.paise.toFloat() / top, color.copy(alpha = 0.7f), Modifier.padding(top = 4.dp), height = 4.dp)
                                    }
                                }
                            }
                            EntryList.entriesOf(thisMonth, c.categoryId).forEach { e -> EntryRowView(e, onClick = { onOpenEntry(e.id) }) }
                        }
                    }
                }
            }
        }
    }
}
