package com.darsh.expensetracker.feature.ai.ui

import com.darsh.expensetracker.core.designsystem.EmptyState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.database.dao.AiConversationRow
import com.darsh.expensetracker.core.database.entity.AiReportEntity
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.ai.data.AiReportRepository
import com.darsh.expensetracker.feature.ai.domain.AiPeriodChoice
import com.darsh.expensetracker.feature.ai.domain.AiPeriods
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Reports > AI (specs 8.4 and 8.5): write a review, open saved ones, ask a question, see what is sent. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AiScreen(
    viewModel: AiViewModel,
    onBack: () -> Unit,
    onOpenReview: (String) -> Unit,
    onOpenSees: () -> Unit,
    onOpenChat: (() -> Unit)? = null,
    chats: List<AiConversationRow> = emptyList(),
    onOpenConversation: (String) -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val reviews by viewModel.reviews.collectAsStateWithLifecycle()
    val writing by viewModel.writing.collectAsStateWithLifecycle()
    val problem by viewModel.problem.collectAsStateWithLifecycle()
    val opened by viewModel.opened.collectAsStateWithLifecycle()
    var choice by remember { mutableStateOf(AiPeriodChoice.LAST_MONTH) }
    var pickingDates by remember { mutableStateOf(false) }

    LaunchedEffect(opened) {
        opened?.let { viewModel.clearOpened(); onOpenReview(it) }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("AI") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            AppCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppIconView(AppIcon.Ai, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Write a review", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Where your money went, compared with the period before, with three ideas on where to cut back.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AiPeriodChoice.entries.forEach { c ->
                            FilterChip(
                                selected = c == choice,
                                onClick = { choice = c; if (c == AiPeriodChoice.CUSTOM) pickingDates = true },
                                label = { Text(c.label) },
                                enabled = writing == null,
                            )
                        }
                    }
                    val w = writing
                    if (w != null) {
                        Text("Writing your review of $w…", style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else if (choice != AiPeriodChoice.CUSTOM) {
                        PrimaryButton("Write a review", onClick = { viewModel.write(choice) })
                    } else {
                        PrimaryButton("Pick dates", onClick = { pickingDates = true })
                    }
                    problem?.let { p ->
                        Text(p.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            p.retry?.let { retry -> SecondaryButton("Try again", onClick = retry) }
                            if (p.needsSignIn) SecondaryButton("Sign in", onClick = onSignIn)
                        }
                    }
                }
            }

            if (onOpenChat != null) {
                AppCard(Modifier.clickable(onClick = onOpenChat)) {
                    Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppIconView(AppIcon.Chat, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text("Ask a question", style = MaterialTheme.typography.titleMedium)
                            Text("\"How much did I spend on food in October?\"", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AppIconView(AppIcon.ChevronRight, null)
                    }
                }
            }

            if (onOpenChat != null && chats.isNotEmpty()) {
                SectionHeading("Your chats")
                chats.take(10).forEach { c ->
                    AppCard(Modifier.clickable { onOpenConversation(c.conversationId) }) {
                        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                            Text(c.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            AppIconView(AppIcon.ChevronRight, null)
                        }
                    }
                }
            }

            TextButton(onClick = onOpenSees) { Text("What the AI sees") }

            SectionHeading("Your reviews")
            if (reviews.isEmpty()) {
                EmptyState(AppIcon.Ai, "No reviews yet. Pick a period above and ask for one.")
            }
            reviews.forEach { r -> ReviewRow(r) { onOpenReview(r.id) } }
        }
    }

    if (pickingDates) {
        DatesDialog(
            onDismiss = { pickingDates = false },
            onPick = { s, e ->
                AiPeriods.customProblem(s, e) ?: run {
                    pickingDates = false
                    viewModel.write(AiPeriodChoice.CUSTOM, s, e)
                    null
                }
            },
        )
    }
}

@Composable
private fun ReviewRow(r: AiReportEntity, onClick: () -> Unit) {
    AppCard(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(reviewTitle(r), style = MaterialTheme.typography.titleSmall)
                Text(reviewSubtitle(r), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AppIconView(AppIcon.ChevronRight, null)
        }
    }
}

private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")

/** "1 Nov 2026 to 30 Nov 2026". */
fun reviewTitle(r: AiReportEntity): String {
    val s = LocalDate.parse(r.periodStart)
    val e = LocalDate.parse(r.periodEnd)
    return if (s.dayOfMonth == 1 && e == s.withDayOfMonth(s.lengthOfMonth())) s.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    else s.format(DAY) + " to " + e.format(DAY)
}

/** "Monthly · Groq (openai/gpt-oss-120b) · written 1 Dec 2026". */
fun reviewSubtitle(r: AiReportEntity): String {
    val kind = if (r.kind == AiReportRepository.MONTHLY) "Monthly" else "On demand"
    val written = Instant.ofEpochMilli(r.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().format(DAY)
    return "$kind · ${r.model} · written $written"
}

/** Picks custom dates. The picker works in UTC midnight millis. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatesDialog(onDismiss: () -> Unit, onPick: (LocalDate, LocalDate) -> String?) {
    val state = rememberDateRangePickerState()
    var error by remember { mutableStateOf<String?>(null) }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedStartDateMillis != null,
                onClick = {
                    val s = state.selectedStartDateMillis?.toDate() ?: return@TextButton
                    val e = state.selectedEndDateMillis?.toDate() ?: s
                    error = onPick(s, e)
                },
            ) { Text("Write") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        Column {
            DateRangePicker(state = state, modifier = Modifier.weight(1f, fill = false))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(Spacing.md)) }
        }
    }
}

private fun Long.toDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** The way into the AI from the Reports tab. */
@Composable
fun AiEntryCard(onOpen: () -> Unit) {
    AppCard(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm).clickable(onClick = onOpen)) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppIconView(AppIcon.Ai, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text("AI review and chat", style = MaterialTheme.typography.titleMedium)
                Text("Reviews of your spending, and answers to your questions", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AppIconView(AppIcon.ChevronRight, null)
        }
    }
}
