package com.darsh.expensetracker.feature.investments.ui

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
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.OpeningDateNote
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.investments.domain.Sips
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** A date row with a picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateRow(label: String, date: LocalDate?, onPick: (LocalDate?) -> Unit, clearable: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label + ": " + (date?.format(DAY) ?: "none"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = { open = true }) { Text(if (date == null) "Pick" else "Change") }
        if (clearable && date != null) TextButton(onClick = { onPick(null) }) { Text("Clear") }
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}

/** Add or change a SIP (specs 6.5 and 6.6). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SipEditScreen(viewModel: InvestmentsViewModel, sipId: String?, onDone: (String?) -> Unit) {
    val form by viewModel.sipForm.collectAsStateWithLifecycle()
    val funds by viewModel.funds.collectAsStateWithLifecycle()
    LaunchedEffect(sipId) { if (sipId == null) viewModel.startNewSip() else viewModel.startEditSip(sipId) }
    val f = form?.takeIf { it.id == sipId } ?: return
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (sipId == null) "New SIP" else "Change SIP") },
                navigationIcon = { IconButton(onClick = { onDone(sipId) }) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppTextField(f.name, { t -> viewModel.editSip { it.copy(name = t) } }, "Name, for example Index SIP")
            AmountField(f.totalText, { t -> viewModel.editSip { it.copy(totalText = t) } }, "Monthly amount")
            AppTextField(f.dayText, { t -> viewModel.editSip { it.copy(dayText = t.filter(Char::isDigit).take(2)) } }, "Debit day (1 to 31)", keyboardType = KeyboardType.Number)
            Text("Paid from", style = MaterialTheme.typography.labelLarge)
            AccountChips(viewModel.payingAccounts(), f.accountId) { id -> viewModel.editSip { it.copy(accountId = id) } }
            Text("Each month", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FilterChip(selected = f.mode == Sips.AUTO, onClick = { viewModel.editSip { it.copy(mode = Sips.AUTO) } }, label = { Text("Record it for me") })
                FilterChip(selected = f.mode == Sips.REMIND, onClick = { viewModel.editSip { it.copy(mode = Sips.REMIND) } }, label = { Text("Remind me") })
            }

            SectionHeading("Funds")
            Text("How the amount is split. It must add up to the monthly amount.", style = MaterialTheme.typography.bodySmall)
            funds.forEach { fv ->
                val share = f.split.firstOrNull { it.first == fv.fund.id }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = share != null,
                        onClick = {
                            viewModel.editSip { s ->
                                if (share != null) s.copy(split = s.split.filter { it.first != fv.fund.id })
                                else s.copy(split = s.split + (fv.fund.id to if (s.split.isEmpty()) s.totalText else ""))
                            }
                        },
                        label = { Text(fv.fund.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (share != null) {
                    AmountField(share.second, { t -> viewModel.editSip { s -> s.copy(split = s.split.map { if (it.first == fv.fund.id) it.first to t else it }) } }, "Amount to this fund")
                }
            }

            if (sipId == null) {
                DateRow("First instalment from", f.startDate, { d -> d?.let { viewModel.editSip { s -> s.copy(startDate = it) } } })
                val clash by viewModel.sipOpeningClash.collectAsStateWithLifecycle()
                clash?.let { c -> OpeningDateNote(c, onUse = viewModel::sipUseOpeningDate, onCountFrom = { viewModel.sipCountFromStart() }) }
            } else {
                SectionHeading("If the amount or split changed")
                DateRow("From", f.changeFrom, { d -> viewModel.editSip { it.copy(changeFrom = d) } })
                AppTextField(f.changeNote, { t -> viewModel.editSip { it.copy(changeNote = t) } }, "Note, for example Step up after appraisal")
                Text("Earlier instalments keep the old amount and split.", style = MaterialTheme.typography.bodySmall)
            }
            DateRow("Last instalment", f.endDate, { d -> viewModel.editSip { it.copy(endDate = d) } }, clearable = true)
            f.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton("Save", onClick = { viewModel.saveSip { id -> onDone(id) } }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** One SIP: what's next, record or skip a due instalment, pause, resume or stop, and its history (specs 6.5 and 6.6). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SipScreen(viewModel: InvestmentsViewModel, sipId: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val sips by viewModel.sips.collectAsStateWithLifecycle()
    val funds by viewModel.funds.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val s = sips.firstOrNull { it.sip.id == sipId }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(s?.sip?.name ?: "SIP") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = { IconButton(onClick = onEdit) { AppIconView(AppIcon.Edit, "Change") } },
            )
        },
    ) { padding ->
        if (s == null) return@Scaffold
        val names = funds.associate { it.fund.id to it.fund.name }
        val next = LocalDate.parse(s.sip.nextDate)
        val today = viewModel.today()
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(Money.formatList(s.current?.totalPaise ?: 0) + " a month", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "From " + (accounts.firstOrNull { it.id == s.sip.accountId }?.name ?: "") + " on day " + s.sip.dayOfMonth +
                            (if (s.sip.mode == Sips.AUTO) ", recorded for you" else ", with a reminder"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        when (s.sip.status) {
                            Sips.PAUSED -> "Paused"
                            Sips.STOPPED -> "Stopped"
                            else -> "Next instalment " + next.format(DAY)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (s.sip.status == Sips.ACTIVE && s.sip.mode == Sips.REMIND && next <= today) {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text("Due on " + next.format(DAY), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            PrimaryButton("Record it", onClick = { viewModel.record(sipId, next) })
                            TextButton(onClick = { viewModel.skip(sipId) }) { Text("Skip this month") }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                when (s.sip.status) {
                    Sips.ACTIVE -> OutlinedButton(onClick = { viewModel.setStatus(sipId, Sips.PAUSED) }) { Text("Pause") }
                    else -> OutlinedButton(onClick = { viewModel.setStatus(sipId, Sips.ACTIVE) }) { Text("Resume") }
                }
                if (s.sip.status != Sips.STOPPED) TextButton(onClick = { viewModel.setStatus(sipId, Sips.STOPPED) }) { Text("Stop", color = MaterialTheme.colorScheme.error) }
            }
            SectionHeading("Split")
            s.current?.split?.forEach { share ->
                Row(Modifier.fillMaxWidth()) {
                    Text(names[share.fundId] ?: "Fund", Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(Money.formatList(share.amountPaise))
                }
            }
            SipHistory(s, names)
        }
    }
}
