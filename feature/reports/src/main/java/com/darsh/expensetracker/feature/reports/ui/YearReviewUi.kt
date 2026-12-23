package com.darsh.expensetracker.feature.reports.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.LoadingCard
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.reports.domain.YearReview
import java.time.LocalDate

/** The route of the year in review page: "year_review:2026" (spec 18.5). */
const val ROUTE_YEAR_REVIEW = "year_review"

/**
 * Your year in review (spec 18.5): one idea a page, swiped sideways with dots below. The close button and Back return
 * to where you were.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YearReviewScreen(viewModel: ReportsViewModel, year: Int, onClose: () -> Unit) {
    LaunchedEffect(year) { viewModel.openReview(year) }
    val review by viewModel.review.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(YearReview.title(year, LocalDate.now())) },
                navigationIcon = { IconButton(onClick = onClose) { AppIconView(AppIcon.Close, "Close") } },
            )
        },
    ) { padding ->
        val pages = review?.takeIf { it.first == year }?.second
        Column(Modifier.padding(padding).fillMaxSize().padding(Spacing.md).testTag("year-review")) {
            when {
                pages == null -> LoadingCard(320.dp)
                pages.isEmpty() -> Text("No entries in $year yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> {
                    val pager = rememberPagerState { pages.size }
                    HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f), pageSpacing = Spacing.md) { i -> ReviewPage(pages[i]) }
                    Dots(pages.size, pager.currentPage)
                }
            }
        }
    }
}

@Composable
private fun ReviewPage(page: YearReview.Page) {
    AppCard(Modifier.fillMaxSize().testTag("review-${page.key}")) {
        Column(
            Modifier.fillMaxSize().padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(page.heading, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Text(page.big, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            page.lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun Dots(count: Int, current: Int) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.md).semantics { contentDescription = "Page ${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        repeat(count) { i ->
            val on = i == current
            Box(Modifier.size(8.dp).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape))
        }
    }
}

/** "Your 2026 in review" on Reports with the Year period (spec 18.5). */
@Composable
internal fun YearReviewButton(year: Int, onOpen: (Int) -> Unit) {
    TextButton(onClick = { onOpen(year) }, modifier = Modifier.fillMaxWidth().testTag("year-review-open")) {
        AppIconView(AppIcon.Reports, null, modifier = Modifier.padding(end = Spacing.sm))
        Text(YearReview.title(year, LocalDate.now()))
    }
}

/**
 * Through January, one line on Home under Latest (spec 18.5): "Your 2026 in review is ready" with Open, and a close
 * button that hides it until next January. Nothing at other times.
 */
@Composable
fun YearReviewHomeLine(viewModel: ReportsViewModel, onOpen: (Int) -> Unit) {
    val year by viewModel.homeReviewYear.collectAsStateWithLifecycle()
    val y = year ?: return
    Row(Modifier.fillMaxWidth().testTag("year-review-home"), verticalAlignment = Alignment.CenterVertically) {
        Text("Your $y in review is ready", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = { onOpen(y) }) { Text("Open") }
        IconButton(onClick = { viewModel.hideHomeReview(y) }) { AppIconView(AppIcon.Close, "Hide until next year") }
    }
}
