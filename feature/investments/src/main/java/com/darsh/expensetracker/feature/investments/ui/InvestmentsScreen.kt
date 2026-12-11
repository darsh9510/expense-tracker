package com.darsh.expensetracker.feature.investments.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.investments.data.FundView
import com.darsh.expensetracker.feature.investments.data.SipView
import com.darsh.expensetracker.feature.investments.domain.FundMath
import com.darsh.expensetracker.feature.investments.domain.NavText
import com.darsh.expensetracker.feature.investments.domain.Sips
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")

@Composable
internal fun gainColor(gainPaise: Long): Color = when {
    gainPaise > 0 -> AppTheme.money.income
    gainPaise < 0 -> AppTheme.money.expense
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** "+₹500 (+12.5%)". */
internal fun gainText(gainPaise: Long, tenths: Long?): String =
    (if (gainPaise > 0) "+" else if (gainPaise < 0) "−" else "") + Money.formatList(kotlin.math.abs(gainPaise)) +
        (tenths?.let { " (" + FundMath.percentText(it) + ")" } ?: "")

/** Your funds and SIPs, with what they're worth (specs 6.5 and 6.7). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvestmentsScreen(
    viewModel: InvestmentsViewModel,
    onBack: () -> Unit,
    onAddFund: () -> Unit,
    onOpenFund: (String) -> Unit,
    onAddSip: () -> Unit,
    onOpenSip: (String) -> Unit,
) {
    val funds by viewModel.funds.collectAsStateWithLifecycle()
    val sips by viewModel.sips.collectAsStateWithLifecycle()
    val totals by viewModel.totals.collectAsStateWithLifecycle()
    val nav by viewModel.navStatus.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { if (nav.lastOkAt == null) viewModel.refreshNavs() }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Investments") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            item {
                AppCard(Modifier.fillMaxWidth().padding(bottom = Spacing.sm)) {
                    Column(Modifier.padding(Spacing.md)) {
                        Text("Your funds are worth", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Money.formatList(totals.valuePaise), style = MaterialTheme.typography.headlineSmall)
                        Text("Put in " + Money.formatList(totals.investedPaise), style = MaterialTheme.typography.bodyMedium)
                        Text(gainText(totals.gainPaise, totals.gainTenths), color = gainColor(totals.gainPaise), style = MaterialTheme.typography.bodyLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                NavText.status(nav, funds.mapNotNull { it.navDate }.maxOrNull(), System.currentTimeMillis()),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (nav.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (funds.isNotEmpty()) TextButton(onClick = viewModel::refreshNavs, enabled = !refreshing) { Text(if (refreshing) "Updating…" else "Refresh") }
                        }
                    }
                }
            }
            item { SectionHeading("Funds") }
            if (funds.isEmpty()) item { Text("No funds yet. Add the mutual funds you own or invest in.", style = MaterialTheme.typography.bodyMedium) }
            items(funds, key = { it.fund.id }) { f -> FundRow(f, missing = f.fund.amfiCode in nav.missing, onClick = { onOpenFund(f.fund.id) }) }
            item {
                OutlinedButton(onClick = onAddFund) {
                    AppIconView(AppIcon.Add, null, size = 18.dp)
                    Text("Add fund", Modifier.padding(start = Spacing.sm))
                }
            }
            item { SectionHeading("SIPs", Modifier.padding(top = Spacing.md)) }
            if (sips.isEmpty()) item { Text("No SIPs yet. Add one to have each month's instalment recorded for you.", style = MaterialTheme.typography.bodyMedium) }
            items(sips, key = { "sip:" + it.sip.id }) { s -> SipRow(s, onClick = { onOpenSip(s.sip.id) }) }
            item {
                OutlinedButton(onClick = onAddSip, enabled = funds.isNotEmpty()) {
                    AppIconView(AppIcon.Add, null, size = 18.dp)
                    Text("Add SIP", Modifier.padding(start = Spacing.sm))
                }
            }
            item { Spacer(Modifier.size(80.dp)) }
        }
    }
}

@Composable
private fun FundRow(f: FundView, missing: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        AppIconView(AppIcon.Investment, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.sm)) {
            Text(f.fund.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                FundMath.fourDecimals(f.unitsX10000) + " units" + if (missing) " · NAV not found" else "",
                style = MaterialTheme.typography.bodySmall,
                color = if (missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Money.formatList(f.valuePaise), style = MaterialTheme.typography.bodyLarge)
            Text(gainText(f.gainPaise, f.gainTenths), color = gainColor(f.gainPaise), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SipRow(s: SipView, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        AppIconView(AppIcon.Repeat, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.sm)) {
            Text(s.sip.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when (s.sip.status) {
                    Sips.PAUSED -> "Paused"
                    Sips.STOPPED -> "Stopped"
                    else -> "Next on " + LocalDate.parse(s.sip.nextDate).format(DAY) + if (s.sip.mode == Sips.REMIND) " · reminder" else " · automatic"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(Money.formatList(s.current?.totalPaise ?: 0) + " a month", style = MaterialTheme.typography.bodyMedium)
    }
}
