package com.darsh.expensetracker.feature.accounts.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.CardCycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.accounts.domain.AccountType
import com.darsh.expensetracker.feature.accounts.domain.BalanceDisplay

/** The list of accounts, grouped by type, with the total at the top (spec 2.1). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    /** A credit card opens its bill (spec 4.2). */
    onOpenCard: (String) -> Unit = onEdit,
    /** Opens every transfer, to mark the ones to send back (spec 21.2). Always here, as Home's card shows only once one is marked. */
    onTransfersToSendBack: () -> Unit = {},
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val cards by viewModel.cardViews.collectAsStateWithLifecycle()
    var reordering by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }

    val active = accounts.filter { !it.isArchived }
    val archived = accounts.filter { it.isArchived }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Accounts") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = {
                    if (active.size > 1) TextButton(onClick = { reordering = !reordering }) { Text(if (reordering) "Done" else "Reorder") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) { AppIconView(AppIcon.Add, "Add account") }
        },
    ) { padding ->
        if (accounts.isEmpty()) {
            // One line and one button (spec 17.8).
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                com.darsh.expensetracker.core.designsystem.EmptyState(com.darsh.expensetracker.core.designsystem.AppIcon.Bank, "No accounts yet. Add Cash or your bank account to start.", actionLabel = "Add an account", onAction = onAdd)
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            item {
                Column(Modifier.fillMaxWidth().padding(bottom = Spacing.md)) {
                    Text("Total", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.formatList(active.sumOf { it.balancePaise }), style = MaterialTheme.typography.headlineMedium)
                }
            }
            if (active.size > 1 && !reordering) item(key = "send-back") {
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onTransfersToSendBack)
                        .heightIn(min = 48.dp).padding(horizontal = Spacing.sm).testTag("accounts-send-back"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Transfers to send back", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    AppIconView(AppIcon.ChevronRight, contentDescription = null, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (reordering) {
                items(active, key = { it.id }) { a ->
                    AccountRow(a, trailing = {
                        IconButton(onClick = { viewModel.move(a.id, up = true) }) { AppIconView(AppIcon.ArrowUp, "Move up") }
                        IconButton(onClick = { viewModel.move(a.id, up = false) }) { AppIconView(AppIcon.ArrowDown, "Move down") }
                    })
                }
            } else {
                AccountType.entries.forEach { type ->
                    val ofType = active.filter { AccountType.from(it.type) == type }
                    if (ofType.isNotEmpty()) {
                        item(key = "h-${type.name}") { SectionHeading(type.label) }
                        items(ofType, key = { it.id }) { a ->
                            val isCard = type == AccountType.CREDIT_CARD
                            AccountRow(
                                a,
                                onClick = { if (isCard) onOpenCard(a.id) else onEdit(a.id) },
                                subtitle = cards[a.id]?.status?.let { CardCycle.billedText(it) },
                            )
                        }
                    }
                }
            }
            if (archived.isNotEmpty() && !reordering) {
                item(key = "archived") {
                    TextButton(onClick = { showArchived = !showArchived }) {
                        Text(if (showArchived) "Hide archived (${archived.size})" else "Show archived (${archived.size})")
                    }
                }
                if (showArchived) items(archived, key = { it.id }) { a -> AccountRow(a, onClick = { onEdit(a.id) }, dimmed = true) }
            }
            item { Spacer(Modifier.size(80.dp)) }
        }
    }
}

@Composable
private fun AccountRow(
    a: AccountWithBalance,
    onClick: (() -> Unit)? = null,
    dimmed: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
) {
    val type = AccountType.from(a.type)
    val shown = BalanceDisplay.show(type, a.balancePaise)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = Spacing.sm, horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(colorFromHex(a.color)),
            contentAlignment = Alignment.Center,
        ) { AppIconView(iconFromName(a.icon, type), null, tint = Color.White, size = 22.dp) }
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            Text(subtitle ?: type.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) {
            trailing()
        } else {
            Text(
                shown.text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (shown.isNegative) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
