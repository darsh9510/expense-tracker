package com.darsh.expensetracker.feature.sync.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.sync.domain.PartnerRules
import com.darsh.expensetracker.feature.sync.domain.PartnerSnapshot
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Partner mode on the People tab (spec 19.3): one row, only when your partner shares something. */
@Composable
fun PartnerPeopleRow(viewModel: PartnerViewModel, onOpen: () -> Unit) {
    val link by viewModel.link.collectAsStateWithLifecycle()
    val view by viewModel.view.collectAsStateWithLifecycle()
    LaunchedEffect(link) { viewModel.loadView() }
    val summary = view?.snapshot?.summary ?: return
    if (link == null) return
    AppCard(Modifier.fillMaxWidth().padding(bottom = Spacing.sm)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(Spacing.md).testTag("partner-row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            IconBubble(AppIcon.People, MaterialTheme.colorScheme.tertiary)
            Text(summary, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Your partner's page (spec 19.3): only for looking, never mixed into your own numbers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerPageScreen(viewModel: PartnerViewModel, onBack: () -> Unit) {
    val view by viewModel.view.collectAsStateWithLifecycle()
    val link by viewModel.link.collectAsStateWithLifecycle()
    var openAccount by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { viewModel.loadView() }
    val snapshot = view?.snapshot
    val account = snapshot?.accounts?.firstOrNull { it.id == openAccount }
    val back = { if (openAccount != null) openAccount = null else onBack() }
    androidx.activity.compose.BackHandler(enabled = openAccount != null) { openAccount = null }
    val grey = MaterialTheme.colorScheme.onSurfaceVariant

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(account?.name ?: snapshot?.name ?: link?.partnerName ?: "Partner", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = back) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md).testTag("partner-page"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            val v = view
            if (v?.offline == true && snapshot != null) {
                Text(PartnerRules.offlineText(snapshot.name, snapshot.updatedAt, System.currentTimeMillis()), style = MaterialTheme.typography.bodyMedium, color = grey)
            }
            when {
                snapshot == null -> Text(
                    if (v == null) "Loading…" else if (v.offline) "Connect to the internet to see what ${link?.partnerName ?: "your partner"} shares." else "${link?.partnerName ?: "Your partner"} isn't sharing anything yet.",
                    color = grey,
                )
                account != null -> AccountEntries(snapshot, account)
                else -> Overview(snapshot, onOpenAccount = { openAccount = it })
            }
        }
    }
}

@Composable
private fun Overview(s: PartnerSnapshot, onOpenAccount: (String) -> Unit) {
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    if (s.accounts.isNotEmpty()) {
        SectionHeading("Accounts")
        AppCard(Modifier.fillMaxWidth()) {
            Column {
                s.accounts.forEach { a ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenAccount(a.id) }.padding(horizontal = Spacing.md, vertical = Spacing.sm + Spacing.xs).testTag("partner-account-${a.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        IconBubble(accountIcon(a.type), MaterialTheme.colorScheme.primary)
                        Text(a.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Money.formatList(a.balancePaise), style = MaterialTheme.typography.titleMedium)
                        AppIconView(AppIcon.ChevronRight, null, tint = grey)
                    }
                }
            }
        }
    }
    s.month?.let { m ->
        SectionHeading("This month")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(m.label, style = MaterialTheme.typography.bodyMedium, color = grey)
                m.dates?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = grey) }
                Text(Money.formatList(m.spentPaise) + " spent", style = MaterialTheme.typography.headlineSmall)
                m.top.forEach { line ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(line.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(Money.formatList(line.paise), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    if (s.budgets.isNotEmpty()) {
        SectionHeading("Budgets")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                s.budgets.forEach { b ->
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(b.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text("${Money.formatList(b.spentPaise)} of ${Money.formatList(b.limitPaise)}", style = MaterialTheme.typography.bodyMedium)
                        }
                        val share = if (b.limitPaise > 0) (b.spentPaise.toFloat() / b.limitPaise).coerceIn(0f, 1f) else 0f
                        LinearProgressIndicator(
                            progress = { share },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = if (b.spentPaise > b.limitPaise) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                        b.paceText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = grey) }
                    }
                }
            }
        }
    }
    Text(PartnerRules.updatedText(s.updatedAt, System.currentTimeMillis()), style = MaterialTheme.typography.bodySmall, color = grey, modifier = Modifier.testTag("partner-updated"))
}

/** One shared account's entries, a month at a time; swipe sideways or use the arrows to change month. */
@Composable
private fun AccountEntries(s: PartnerSnapshot, a: PartnerSnapshot.Account) {
    val months = remember(s, a.id) { PartnerRules.months(s.entries, a.id) }
    var index by remember(a.id) { mutableStateOf(0) }
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Text("Balance " + Money.formatList(a.balancePaise), style = MaterialTheme.typography.titleMedium)
    if (months.isEmpty()) { Text("No entries in the last year", color = grey); return }
    val month: YearMonth = months[index.coerceIn(0, months.lastIndex)]
    Row(
        Modifier.fillMaxWidth().pointerInput(months) {
            var moved = 0f
            detectHorizontalDragGestures(
                onDragStart = { moved = 0f },
                onDragEnd = {
                    if (moved > 120f && index < months.lastIndex) index++
                    else if (moved < -120f && index > 0) index--
                },
            ) { _, dx -> moved += dx }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { index++ }, enabled = index < months.lastIndex) { AppIconView(AppIcon.ChevronRight, "Earlier month", modifier = Modifier.rotate(180f)) }
        Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton(onClick = { index-- }, enabled = index > 0) { AppIconView(AppIcon.ChevronRight, "Later month") }
    }
    AppCard(Modifier.fillMaxWidth()) {
        Column {
            PartnerRules.entriesIn(s.entries, a.id, month).forEach { e ->
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val day = runCatching { LocalDate.parse(e.date).format(DateTimeFormatter.ofPattern("d MMM")) }.getOrDefault(e.date)
                        Text(listOfNotNull(day, e.note?.takeIf { it.isNotBlank() }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = grey, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        (if (e.changePaise > 0) "+" else "") + Money.formatList(e.changePaise),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (e.changePaise > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

private fun accountIcon(type: String): AppIcon = when (type.uppercase()) {
    "CASH" -> AppIcon.Cash
    "BANK" -> AppIcon.Bank
    "CARD", "CREDIT_CARD" -> AppIcon.CreditCard
    "INVESTMENT" -> AppIcon.Investment
    else -> AppIcon.Wallet
}
