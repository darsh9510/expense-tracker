package com.darsh.expensetracker.feature.investments.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.investments.domain.FundMath
import java.time.LocalDate

/** Account chips: pick one of [accounts]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountChips(accounts: List<AccountWithBalance>, selected: String?, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        accounts.forEach { a -> FilterChip(selected = a.id == selected, onClick = { onPick(a.id) }, label = { Text(a.name) }) }
    }
}

/** Search the AMFI list and add a fund (spec 6.5). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFundScreen(viewModel: InvestmentsViewModel, onDone: () -> Unit) {
    val form by viewModel.fundForm.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val state by viewModel.searchState.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.startAddFund() }
    val investAccounts = accounts.filter { it.type == "INVESTMENT" && !it.isArchived }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Add fund") },
                navigationIcon = { IconButton(onClick = onDone) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            val picked = form.picked
            if (picked == null) {
                AppTextField(form.query, { q -> viewModel.editFundForm { it.copy(query = q) } }, "Search, for example parag flexi")
                state?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium)
                    if (msg.startsWith("Couldn't")) TextButton(onClick = viewModel::loadSchemes) { Text("Try again") }
                }
                results.forEach { s ->
                    Column(Modifier.fillMaxWidth().clickable { viewModel.pick(s) }.padding(vertical = Spacing.sm)) {
                        Text(s.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            listOfNotNull(s.fundHouse, s.navX10000?.let { "NAV ₹" + FundMath.fourDecimals(it) }).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (state == null && form.query.isNotBlank() && results.isEmpty()) Text("No fund matches. Try fewer words.")
            } else {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.md)) {
                        Text(picked.name, style = MaterialTheme.typography.titleMedium)
                        picked.fundHouse?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        TextButton(onClick = { viewModel.pick(null) }) { Text("Pick another fund") }
                    }
                }
                Text("Investment account it sits in", style = MaterialTheme.typography.labelLarge)
                if (investAccounts.isEmpty()) {
                    Text("You have no investment account yet. Add one under Settings > Accounts, for example Groww or Zerodha, then come back.", color = MaterialTheme.colorScheme.error)
                } else {
                    AccountChips(investAccounts, form.accountId) { id -> viewModel.editFundForm { it.copy(accountId = id) } }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tax saving fund (ELSS)", style = MaterialTheme.typography.bodyLarge)
                        Text("Purchases count towards 80C.", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = form.isElss, onCheckedChange = { v -> viewModel.editFundForm { it.copy(isElss = v) } })
                }
                SectionHeading("Already own some?")
                Text("Enter the units and what you put in, from your fund statement. Leave both empty if you're just starting.", style = MaterialTheme.typography.bodySmall)
                AppTextField(form.unitsText, { t -> viewModel.editFundForm { it.copy(unitsText = t) } }, "Units you own", keyboardType = KeyboardType.Decimal)
                AmountField(form.investedText, { t -> viewModel.editFundForm { it.copy(investedText = t) } }, "Money you put in")
                form.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                PrimaryButton("Add fund", onClick = { viewModel.saveFund(onDone) }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** One fund: what you hold, its purchases with units you can correct, and a Buy button (spec 6.5). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FundScreen(viewModel: InvestmentsViewModel, fundId: String, onBack: () -> Unit) {
    val funds by viewModel.funds.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val buy by viewModel.buy.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<String?>(null) }
    var unitsText by remember { mutableStateOf("") }
    LaunchedEffect(fundId) { viewModel.openFund(fundId) }
    val f = funds.firstOrNull { it.fund.id == fundId }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Fund") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        if (f == null) return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(f.fund.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(Money.formatList(f.valuePaise), style = MaterialTheme.typography.headlineSmall)
                    Text(gainText(f.gainPaise, f.gainTenths), color = gainColor(f.gainPaise))
                    Text(FundMath.fourDecimals(f.unitsX10000) + " units · put in " + Money.formatList(f.investedPaise), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        f.navX10000?.let { "NAV ₹" + FundMath.fourDecimals(it) + " on " + f.navDate!!.format(DAY) } ?: "No NAV yet: showing what you put in",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(onClick = { viewModel.startBuy(fundId) }) { Text("Buy (lump sum)") }
            Text("Investment account", style = MaterialTheme.typography.labelLarge)
            AccountChips(accounts.filter { it.type == "INVESTMENT" && !it.isArchived }, f.fund.accountId) { id -> viewModel.updateFund(fundId, id, f.fund.isElss) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tax saving fund (ELSS)", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = f.fund.isElss, onCheckedChange = { v -> viewModel.updateFund(fundId, f.fund.accountId, v) })
            }
            SectionHeading("Purchases")
            Text("Tap a purchase to correct its units from your statement.", style = MaterialTheme.typography.bodySmall)
            purchases.forEach { p ->
                Row(
                    Modifier.fillMaxWidth().clickable { editing = p.id; unitsText = if (p.unitsX10000 > 0) FundMath.fourDecimals(p.unitsX10000) else "" }
                        .padding(vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(LocalDate.parse(p.date).format(DAY) + if (p.kind == "SELL") " · sold" else "", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (p.unitsX10000 == 0L) "Units come when that day's NAV is out" else FundMath.fourDecimals(p.unitsX10000) + " units at ₹" + FundMath.fourDecimals(p.navX10000),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(Money.formatList(p.amountPaise))
                }
            }
        }
    }

    editing?.let { rowId ->
        var bad by remember(rowId) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Units bought") },
            text = {
                Column {
                    AppTextField(unitsText, { unitsText = it; bad = false }, "Units, up to 4 decimals", keyboardType = KeyboardType.Decimal)
                    if (bad) Text("Enter units above 0, with up to 4 decimals", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { TextButton(onClick = { if (viewModel.setUnits(rowId, unitsText)) editing = null else bad = true }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }

    buy?.let { b ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBuy,
            title = { Text("Buy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    AmountField(b.amountText, { t -> viewModel.editBuy { it.copy(amountText = t) } }, "Amount")
                    Text("Paid from", style = MaterialTheme.typography.labelLarge)
                    AccountChips(viewModel.payingAccounts(), b.accountId) { id -> viewModel.editBuy { it.copy(accountId = id) } }
                    Text("Recorded today, as a transfer into the fund's account.", style = MaterialTheme.typography.bodySmall)
                    b.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(onClick = viewModel::saveBuy) { Text("Buy") } },
            dismissButton = { TextButton(onClick = viewModel::dismissBuy) { Text("Cancel") } },
        )
    }
}
