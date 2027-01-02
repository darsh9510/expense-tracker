package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.SendBack
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.EntryHold
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import java.time.LocalDate

/** What is left to send back of each marked transfer, by id (spec 21.2), for the line on its row. */
val LocalToSendBack = staticCompositionLocalOf { emptyMap<String, Long>() }

/**
 * One entry in a list: category icon, category, note and account, and the amount
 * (red for spending, green for income, grey for transfers between your own accounts).
 */
@Composable
fun EntryRowView(e: EntryRow, onClick: () -> Unit, modifier: Modifier = Modifier, hold: Boolean = true) {
    // Press and hold opens Add again, Edit and Move to Trash (spec 12.7); not in Trash itself.
    if (!hold) {
        EntryRowContent(e, modifier.clickable(onClick = onClick))
        return
    }
    EntryHold(e.id, canAddAgain = !e.isRefund && !e.isDebt && !e.isFix, onClick = onClick) { taps -> EntryRowContent(e, modifier.then(taps)) }
}

@Composable
private fun EntryRowContent(e: EntryRow, taps: Modifier) {
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).then(taps)
            .padding(vertical = Spacing.sm, horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val plain = e.isTransfer || e.isDebt || e.isFix
        IconBubble(
            when {
                e.isTransfer -> AppIcon.Transactions
                e.isDebt -> AppIcon.People
                e.isFix -> AppIcon.Edit
                else -> categoryIcon(e.categoryIcon ?: "Category")
            },
            if (plain) grey else hexColor(e.categoryColor ?: "#78909C"),
        )
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            val title = when {
                e.isTransfer -> "Transfer"
                e.isDebt -> e.debtTitle
                e.isFix -> "Balance fix"
                e.isRefund && e.refundOfId != null -> "Refund · ${e.categoryName ?: "expense"}"
                e.subcategoryName != null -> "${e.categoryName} · ${e.subcategoryName}"
                else -> e.categoryName ?: "No category"
            }
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val detail = listOfNotNull(
                // First, so a long note never cuts it off (spec 21.2).
                if (e.isTransfer) LocalToSendBack.current[e.id]?.let(SendBack::rowText) else null,
                e.note,
                when {
                    e.isTransfer -> "${e.accountName} to ${e.toAccountName}"
                    e.paidByName != null -> "Paid by ${e.paidByName}"
                    else -> e.accountName
                },
            ).joinToString(" · ")
            Text(detail, style = MaterialTheme.typography.bodySmall, color = grey, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (EntryForm.isUpcoming(e.date, LocalDate.now().toString())) {
                Text("Upcoming", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        // Made by a recurring rule (spec 2.7).
        if (e.recurringRuleId != null) {
            AppIconView(AppIcon.Repeat, "Recurring", size = 16.dp, tint = grey)
            Spacer(Modifier.width(Spacing.xs))
        }
        // A split bill: your share, with the whole bill under it (spec 3.3).
        if (e.isSplit) {
            AppIconView(AppIcon.Split, "Split", size = 16.dp, tint = grey)
            Spacer(Modifier.width(Spacing.xs))
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                // Loans and settle ups show money in or out in grey: never spending or income.
                text = (if (e.isIncome || ((e.isDebt || e.isFix) && e.direction == "IN")) "+" else if (e.isDebt || e.isFix) "−" else "") + Money.formatList(e.mySharePaise),
                color = when {
                    e.isTransfer || e.isDebt || e.isFix -> grey
                    e.isIncome -> AppTheme.money.income
                    else -> AppTheme.money.expense
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (e.isSplit) {
                Text("of ${Money.formatList(e.amountPaise)}", style = MaterialTheme.typography.labelSmall, color = grey, maxLines = 1)
            }
        }
    }
}
