package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.darsh.expensetracker.core.designsystem.SavedGlow
import com.darsh.expensetracker.core.designsystem.savedGlow

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import com.darsh.expensetracker.core.common.ClockStyle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.SendBack
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.LoadingRows
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntrySummaries
import com.darsh.expensetracker.feature.transactions.domain.EntrySummary
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.LinkedEntry
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * The page an entry opens to (spec 10.4 item 2): everything about it, read only, with Edit at the bottom.
 * Delete, Add refund and Copy stay on the edit form.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntrySummaryScreen(
    viewModel: EntrySummaryViewModel,
    entryId: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenHistory: (String) -> Unit,
    /** Add again (spec 12.7). */
    onAddAgain: (String) -> Unit = {},
    /** Tapping an account's name opens its page (spec 13.1). */
    onOpenAccount: (String) -> Unit = {},
    /** Send back (spec 21.2): opens the transfer the other way round. */
    onSendBack: (String) -> Unit = {},
) {
    LaunchedEffect(entryId) { viewModel.show(entryId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shown = (state as? EntrySummaryViewModel.State.Shown)?.summary?.takeIf { it.id == entryId }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(shown?.let { typeTitle(it.type) } ?: "Entry") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        when {
            state is EntrySummaryViewModel.State.Gone -> Text(
                "This entry was deleted. You can find it in Trash.",
                modifier = Modifier.padding(padding).padding(Spacing.md),
            )
            shown == null -> LoadingRows(Modifier.padding(padding))
            else -> Summary(shown, Modifier.padding(padding), onEdit, onOpenEntry, onOpenHistory, onAddAgain, onOpenAccount, onSendBack)
        }
    }
}

@Composable
private fun Summary(
    s: EntrySummary,
    modifier: Modifier,
    onEdit: (String) -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenHistory: (String) -> Unit,
    onAddAgain: (String) -> Unit,
    onOpenAccount: (String) -> Unit,
    onSendBack: (String) -> Unit,
) {
    // After an edit, the values that changed glow (spec 12.10).
    val changed = remember(s) { SavedGlow.changedOnSummary(s.id, summaryValues(s)) }
    CompositionLocalProvider(LocalChanged provides changed) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md).testTag("entry-summary"),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // The amount, large, in the entry's colour.
        val moneyIn = s.type == EntryType.INCOME || s.type == EntryType.REFUND
        val amountColor = when (s.type) {
            EntryType.TRANSFER -> MaterialTheme.colorScheme.onSurface
            else -> if (moneyIn) AppTheme.money.income else AppTheme.money.expense
        }
        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
            if (s.categoryName != null) {
                IconBubble(categoryIcon(s.categoryIcon ?: "Category"), hexColor(s.categoryColor ?: "#78909C"), size = 56.dp)
                Spacer(Modifier.height(Spacing.sm))
            }
            Text(
                (if (moneyIn) "+" else "") + Money.formatList(s.amountPaise),
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold, color = amountColor,
                modifier = Modifier.savedGlow(s.id + ":amount", glowing = "Amount" in changed).padding(horizontal = Spacing.sm).semantics { contentDescription = (if (moneyIn) "in, " else "") + Money.spoken(s.amountPaise) },
            )
            val what = listOfNotNull(s.categoryName, s.subcategoryName).joinToString(" · ").ifEmpty { typeTitle(s.type) }
            Text(what, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (s.isSplit && s.mySharePaise != s.amountPaise) {
                Text("Your share " + Money.formatList(s.mySharePaise), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        AppCard {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                val day = LocalDate.parse(s.date).format(DAY)
                val time = s.time?.let { " at " + ClockStyle.time(LocalTime.parse(it)) }.orEmpty()
                Line(AppIcon.Calendar, "When", day + time)
                when {
                    s.type == EntryType.TRANSFER -> {
                        Line(AppIcon.Wallet, "From", s.accountName ?: "-", onClick = s.accountId?.let { id -> { onOpenAccount(id) } })
                        Line(AppIcon.Wallet, "To", s.toAccountName ?: "-", onClick = s.toAccountId?.let { id -> { onOpenAccount(id) } })
                    }
                    s.paidByName != null -> Line(AppIcon.People, "Paid by", s.paidByName)
                    s.accountName != null -> Line(AppIcon.Wallet, if (moneyIn) "Into" else "Paid from", s.accountName, onClick = s.accountId?.let { id -> { onOpenAccount(id) } })
                }
                s.note?.let { Line(AppIcon.Edit, "Note", it) }
                if (s.tags.isNotEmpty()) Line(AppIcon.Tag, "Tags", s.tags.joinToString(", "))
                s.source?.let { Line(AppIcon.Repeat, "Made by", it) }
            }
        }

        if (s.isSplit) {
            SectionHeading("Split")
            AppCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    s.shares.forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(line.name, style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (line.isMe) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
                            Text(Money.formatList(line.paise), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }

        // A marked transfer: what is left to send back, and the way to do it (spec 21.2).
        s.sendBackLeftPaise?.let { left ->
            AppCard {
                Row(Modifier.fillMaxWidth().padding(Spacing.md).testTag("summary-send-back"), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (left > 0) SendBack.rowText(left) else "All sent back",
                        style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(end = Spacing.sm),
                    )
                    // A planned transfer has nothing to send back until its date (spec 21.1).
                    if (left > 0 && !EntryForm.isUpcoming(s.date, java.time.LocalDate.now().toString())) TextButton(onClick = { onSendBack(s.id) }) { Text("Send back") }
                }
            }
        }
        val transfer = s.type == EntryType.TRANSFER
        if (s.refunds.isNotEmpty()) {
            SectionHeading(if (transfer) "Sent back" else "Refunds")
            AppCard { Column(Modifier.padding(vertical = Spacing.xs)) { s.refunds.forEach { r -> Linked(r, if (transfer) "Transfer" else "Refund", onOpenEntry) } } }
        }
        s.refundOf?.let { r ->
            SectionHeading(if (transfer) "Sends back" else "Refund of")
            AppCard { Column(Modifier.padding(vertical = Spacing.xs)) { Linked(r, if (transfer) "Transfer" else "Expense", onOpenEntry) } }
        }

        EntrySummaries.editsText(s.edits)?.let { text ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onOpenHistory(s.id) }.padding(horizontal = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconView(AppIcon.History, null, size = 18.dp)
                Text("  $text", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                AppIconView(AppIcon.ChevronRight, "Open edit history")
            }
        }

        // Add again sits next to Edit (spec 12.7); refunds can't be added again.
        if (com.darsh.expensetracker.feature.transactions.domain.AddAgain.allowed(s.type, inTrash = false)) {
            Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SecondaryButton(text = "Add again", onClick = { onAddAgain(s.id) }, modifier = Modifier.weight(1f).testTag("summary-add-again"))
                PrimaryButton(text = "Edit", onClick = { onEdit(s.id) }, modifier = Modifier.weight(1f).testTag("summary-edit"))
            }
        } else {
            PrimaryButton(text = "Edit", onClick = { onEdit(s.id) }, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("summary-edit"))
        }
    }
    }
}

/** Which summary lines changed in the last edit (spec 12.10), by label. */
private val LocalChanged = staticCompositionLocalOf { emptySet<String>() }

/** What the summary shows, by label, to tell which values an edit changed. */
private fun summaryValues(s: EntrySummary): Map<String, String> = buildMap {
    put("Amount", s.amountPaise.toString())
    put("When", s.date + " " + s.time.orEmpty())
    put("From", s.accountName.orEmpty()); put("To", s.toAccountName.orEmpty())
    put("Paid by", s.paidByName.orEmpty())
    put("Into", s.accountName.orEmpty()); put("Paid from", s.accountName.orEmpty())
    put("Note", s.note.orEmpty())
    put("Tags", s.tags.joinToString(","))
    put("Made by", s.source.orEmpty())
}

@Composable
private fun Line(icon: AppIcon, label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.savedGlow(label, glowing = label in LocalChanged.current)
            .then(if (onClick != null) Modifier.heightIn(min = 48.dp).clickable(onClickLabel = "Open $value", onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconView(icon, null, size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = Spacing.sm).width(84.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (onClick != null) AppIconView(AppIcon.ChevronRight, null, size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Linked(e: LinkedEntry, label: String, onOpen: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onOpen(e.id) }.padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$label · " + LocalDate.parse(e.date).format(DAY), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(Money.formatList(e.amountPaise), style = MaterialTheme.typography.titleSmall)
        AppIconView(AppIcon.ChevronRight, "Open")
    }
}

private fun typeTitle(t: EntryType): String = when (t) {
    EntryType.EXPENSE -> "Expense"
    EntryType.INCOME -> "Income"
    EntryType.TRANSFER -> "Transfer"
    EntryType.REFUND -> "Refund"
}

private val DAY = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
