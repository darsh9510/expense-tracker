package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.LoadingRows
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import com.darsh.expensetracker.core.designsystem.ProgressLine
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.CategoryPage
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * One page per category (spec 13.3), the same from Home, Where it went, Reports and a budget: this month's amount,
 * how it compares, the budget, six months of bars, subcategories and the entries. Everything follows the month.
 * [budget] draws the category's budget line (from Plan), shown for the current month only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    viewModel: CategoryPageViewModel,
    categoryId: String,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    budget: @Composable (categoryId: String) -> Unit = {},
) {
    LaunchedEffect(categoryId) { viewModel.start(categoryId) }
    val category by viewModel.category.collectAsStateWithLifecycle()
    val month by viewModel.month.collectAsStateWithLifecycle()
    val lastMonth by viewModel.lastMonth.collectAsStateWithLifecycle()
    val sub by viewModel.sub.collectAsStateWithLifecycle()
    val view by viewModel.view.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(category?.name ?: "Category") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            val c = category ?: run { LoadingRows(); return@Column }
            val income = c.kind == "INCOME"
            val color = hexColor(c.color)
            val v = view?.takeIf { it.month == month }
            Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                IconBubble(categoryIcon(c.icon), color, size = 48.dp)
                Column(Modifier.weight(1f).padding(start = Spacing.md)) {
                    Text(
                        (if (income) "Received in " else "Spent in ") + month.format(MONTH_LONG) + (sub?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        v?.let { Money.formatList(it.totalPaise) } ?: "…",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.testTag("category-total"),
                    )
                }
            }
            if (v != null && v.hasAny) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (v.lastPaise != 0L || v.totalPaise != 0L) {
                        val less = v.totalPaise < v.lastPaise
                        Text(
                            CategoryPage.compareLine(v.totalPaise, v.lastPaise),
                            style = MaterialTheme.typography.bodyMedium,
                            color = when {
                                v.totalPaise == v.lastPaise -> MaterialTheme.colorScheme.onSurfaceVariant
                                less != income -> AppTheme.money.income
                                else -> AppTheme.money.expense
                            },
                            modifier = Modifier.testTag("category-compare"),
                        )
                    }
                    v.usual?.let { Text(CategoryPage.usualLine(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            if (!income && sub == null && month == com.darsh.expensetracker.core.common.PayMonth.now()) budget(categoryId)
            if (v != null && v.hasAny) SixMonths(v.bars, month, color)
            sub?.let { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Only $s", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.setSub(null) }, modifier = Modifier.testTag("category-show-all")) { Text("Show all of ${c.name}") }
                }
            }
            if (v != null && v.parts.size > 1) {
                AppCard {
                    // Each row is 48 dp tall to tap and already has 10 dp under its bar, so the card's bottom
                    // padding is smaller to match the space above (Darsh, 23 Dec 2026: cards evenly spaced).
                    Column(Modifier.padding(start = Spacing.md, end = Spacing.md, top = Spacing.md, bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text("Subcategories", style = MaterialTheme.typography.titleSmall)
                        val top = v.parts.maxOf { it.paise }.coerceAtLeast(1)
                        v.parts.forEach { p ->
                            val tappable = p.name != EntryList.REFUNDS
                            Column(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .then(if (tappable) Modifier.clickable(onClickLabel = "Show only ${p.name}") { viewModel.setSub(p.name) } else Modifier)
                                    // 10 dp above and below makes the row 48 dp tall with no empty strip under the bar,
                                    // at any text size.
                                    .padding(vertical = 10.dp),
                            ) {
                                Row {
                                    Text(p.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                                    Text((if (p.paise < 0) "-" else "") + Money.formatList(kotlin.math.abs(p.paise)), style = MaterialTheme.typography.bodyMedium)
                                }
                                if (p.paise > 0) ProgressLine(p.paise.toFloat() / top, color.copy(alpha = 0.7f), Modifier.padding(top = 4.dp), height = 4.dp)
                            }
                        }
                    }
                }
            }
            MonthPicker(month, lastMonth, onPick = viewModel::setMonth)
            val haptics = LocalHaptics.current
            val drag = remember { Animatable(0f) }
            Column(
                Modifier.fillMaxWidth()
                    .monthSwipe(month, lastMonth, drag) { m -> haptics.perform(Feel.TICK); viewModel.setMonth(m) }
                    .graphicsLayer { translationX = drag.value }
                    .testTag("category-month"),
            ) {
                if (v == null) { LoadingRows(); return@Column }
                if (v.entries.isEmpty()) {
                    Text(
                        if (!v.hasAny) "Nothing ${if (income) "received" else "spent"} on ${c.name} yet." else "Nothing in ${month.format(MONTH_LONG)}.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Spacing.lg),
                    )
                }
                val today = LocalDate.now()
                com.darsh.expensetracker.core.designsystem.OfferForSelection(v.entries.map { it.id })
                v.entries.groupBy { it.date }.forEach { (date, day) ->
                    SectionHeading(EntryList.dayLabel(date, today))
                    day.forEach { e -> EntryRowView(e, onClick = { onOpenEntry(e.id) }) }
                }
                Box(Modifier.padding(bottom = 96.dp))
            }
        }
    }
}

/** Small bars for the last 6 months, the month on screen in full colour (spec 13.3). */
@Composable
private fun SixMonths(bars: List<Pair<YearMonth, Long>>, month: YearMonth, color: androidx.compose.ui.graphics.Color) {
    val top = bars.maxOf { it.second }.coerceAtLeast(1)
    AppCard {
        // The title's line has room above its letters, so the top padding is a little less to look even.
        Column(Modifier.padding(start = Spacing.md, end = Spacing.md, top = Spacing.md - 6.dp, bottom = Spacing.md)) {
            Text("Last 6 months", style = MaterialTheme.typography.titleSmall)
            Row(
                Modifier.fillMaxWidth().height(120.dp).padding(top = Spacing.sm)
                    .semantics { contentDescription = bars.joinToString(", ") { (m, p) -> "${m.format(MONTH_SHORT)} ${Money.formatList(p)}" } }
                    .testTag("category-bars"),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.Bottom,
            ) {
                bars.forEach { (m, p) ->
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        val f = (p.coerceAtLeast(0).toFloat() / top).coerceIn(0.02f, 1f)
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight(f * 0.8f).clip(RoundedCornerShape(6.dp))
                                .background(if (m == month) color else color.copy(alpha = 0.35f)),
                        )
                        Text(m.format(MONTH_SHORT), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

private val MONTH_LONG: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
private val MONTH_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM")
