package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.AccountMoney
import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.BalanceLine
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.LoadingRows
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * A page for one account (spec 13.1): its balance, buttons to add to it, a balance line for the last 12 months and
 * one month of its entries. Credit cards keep their card page, which shows [AccountPageBody] under the bill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    viewModel: AccountPageViewModel,
    accountId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddEntry: () -> Unit,
    onTransfer: () -> Unit,
    onOpenEntry: (String) -> Unit,
    /** Fix a wrong balance (spec 13.2), or null where it isn't offered yet. */
    onFixBalance: (() -> Unit)? = null,
    /** A credit card has its own page (spec 4.2), which shows these parts under the bill. */
    onCard: () -> Unit = {},
) {
    LaunchedEffect(accountId) { viewModel.start(accountId) }
    val account by viewModel.account.collectAsStateWithLifecycle()
    LaunchedEffect(account?.type) { if (account?.id == accountId && account?.type == "CREDIT_CARD") onCard() }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(account?.name ?: "Account") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = { IconButton(onClick = onEdit, modifier = Modifier.testTag("account-edit")) { AppIconView(AppIcon.Edit, "Edit account") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            val a = account ?: run { LoadingRows(); return@Column }
            AccountTop(a)
            AccountButtons(a, onAddEntry, onTransfer, onFixBalance)
            AccountPageBody(viewModel, accountId, onOpenEntry)
        }
    }
}

/** Icon, name, type and the balance in large type. */
@Composable
private fun AccountTop(a: AccountWithBalance) {
    Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        IconBubble(AppIcon.entries.firstOrNull { it.name == a.icon } ?: AppIcon.Bank, MaterialTheme.colorScheme.primary, size = 48.dp)
        Column(Modifier.weight(1f).padding(start = Spacing.md)) {
            Text(
                AccountPage.typeLabel(a.type) + if (a.isArchived) " · Archived" else "",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                Money.formatList(com.darsh.expensetracker.core.designsystem.rememberCountUp(a.balancePaise)),
                style = MaterialTheme.typography.headlineMedium,
                color = if (a.balancePaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("account-balance"),
            )
        }
    }
}

/** Add entry, Transfer and Fix balance (spec 13.1). Archived accounts only get Fix balance. */
@Composable
fun AccountButtons(a: AccountWithBalance, onAddEntry: () -> Unit, onTransfer: () -> Unit, onFixBalance: (() -> Unit)?) {
    val haptics = LocalHaptics.current
    // Two buttons a row, so each label fits on one line (Darsh, build 495: "Transfer" broke onto two lines).
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (!a.isArchived) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PrimaryButton("Add entry", onClick = { haptics.perform(Feel.TAP); onAddEntry() }, modifier = Modifier.weight(1f).testTag("account-add"))
                SecondaryButton("Transfer", onClick = { haptics.perform(Feel.TAP); onTransfer() }, modifier = Modifier.weight(1f).testTag("account-transfer"))
            }
        }
        onFixBalance?.let { fix ->
            SecondaryButton("Fix balance", onClick = { haptics.perform(Feel.TAP); fix() }, modifier = Modifier.fillMaxWidth().testTag("account-fix"))
        }
    }
}

/**
 * The lower part of an account's page (spec 13.1): the balance line, the month's money in and out, and the month's
 * entries. Swipe sideways or use the month picker to change month. Also shown under a credit card's bill.
 */
@Composable
fun ColumnScope.AccountPageBody(viewModel: AccountPageViewModel, accountId: String, onOpenEntry: (String) -> Unit) {
    LaunchedEffect(accountId) { viewModel.start(accountId) }
    val month by viewModel.month.collectAsStateWithLifecycle()
    val lastMonth by viewModel.lastMonth.collectAsStateWithLifecycle()
    val line by viewModel.balanceLine.collectAsStateWithLifecycle()
    val entries by viewModel.monthEntries.collectAsStateWithLifecycle()
    var picked by remember(line.size) { mutableStateOf<Int?>(null) }

    if (line.size >= 2) {
        AppCard {
            Column(Modifier.padding(Spacing.md)) {
                val at = picked ?: line.lastIndex
                val (m, paise) = line[at]
                Text(
                    if (at == line.lastIndex) "Balance now" else "End of ${m.format(MONTH_SHORT)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(Money.formatList(paise), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("balance-line-value"))
                BalanceLine(
                    values = line.map { it.second },
                    picked = picked,
                    onPick = { picked = it },
                    color = MaterialTheme.colorScheme.primary,
                    description = "Balance over the last 12 months, from ${Money.formatList(line.first().second)} to ${Money.formatList(line.last().second)}",
                    modifier = Modifier.padding(top = Spacing.sm).testTag("balance-line"),
                )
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
            .testTag("account-month"),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        val list = entries ?: run { LoadingRows(); return@Column }
        val io = AccountMoney.inOut(list.map { it.changePaise })
        Row(Modifier.fillMaxWidth()) {
            Total("Money in", Money.formatList(io.inPaise), AppTheme.money.income, Modifier.weight(1f).testTag("account-in"))
            Total("Money out", Money.formatList(io.outPaise), AppTheme.money.expense, Modifier.weight(1f).testTag("account-out"))
        }
        if (list.isEmpty()) {
            Text(
                "No entries in this account in ${month.format(MONTH_LONG)}.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.lg),
            )
        }
        val today = LocalDate.now()
        com.darsh.expensetracker.core.designsystem.OfferForSelection(list.map { it.row.id })
        list.groupBy { it.row.date }.forEach { (date, day) ->
            SectionHeading(EntryList.dayLabel(date, today))
            day.forEach { e -> EntryRowView(e.row, onClick = { onOpenEntry(e.row.id) }) }
        }
        Box(Modifier.padding(bottom = 96.dp))
    }
}

/** Plain words for account types (spec 13.1). */
object AccountPage {
    fun typeLabel(type: String): String = when (type) {
        "CASH" -> "Cash"
        "BANK" -> "Bank"
        "CREDIT_CARD" -> "Credit card"
        "UPI_WALLET" -> "UPI or wallet"
        "INVESTMENT" -> "Investment"
        else -> "Account"
    }
}

private val MONTH_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy")
private val MONTH_LONG: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
