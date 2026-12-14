package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.ClockStyle
import com.darsh.expensetracker.core.designsystem.OpeningDateNote
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.BigAmountField
import com.darsh.expensetracker.core.designsystem.EvenGrid
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryLayout
import com.darsh.expensetracker.feature.transactions.domain.EntryPrefill
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.QuickAdd
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * The quick add card (spec 9.1): opens over whatever is on screen, with the amount ready and the number
 * keyboard up, your most used categories, and Save. [onSaved] gets the line to show, such as "Added ₹250 to Food".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddScreen(
    viewModel: QuickAddViewModel,
    type: EntryType,
    onSaved: (String) -> Unit,
    onMoreDetails: (EntryPrefill) -> Unit,
    onClose: () -> Unit,
) {
    LaunchedEffect(type) { viewModel.start(type) }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val uses by viewModel.uses.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val line by viewModel.line.collectAsStateWithLifecycle()
    // Spec 12.1: a tick when Save works, a double buzz when it can't.
    val haptics = LocalHaptics.current
    LaunchedEffect(message) { if (message != null) haptics.perform(Feel.REJECT) }
    val clash by viewModel.openingClash.collectAsStateWithLifecycle()

    var askDiscard by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    var newAccount by remember { mutableStateOf(false) }
    /** "New category" is open, with the name typed in the search so far. */
    var newCategory by remember { mutableStateOf<String?>(null) }
    val amountFocus = remember { FocusRequester() }

    val leave = { if (form?.let(QuickAdd::asksToDiscard) == true) askDiscard = true else onClose() }
    BackHandler(onBack = leave)

    // Tapping outside the card closes it (spec 9.1).
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = leave),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val f = form ?: return@Box
        LaunchedEffect(Unit) { runCatching { amountFocus.requestFocus() } }
        Surface(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().imePadding().testTag("quick-add")
                // Taps on the card stay on the card.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            val tints = RowTints.of(MaterialTheme.colorScheme.background.luminance() < 0.5f)
            Column(
                Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (f.type == EntryType.INCOME) "Add income" else "Add expense",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = leave) { AppIconView(AppIcon.Close, "Close") }
                }

                // Type it (spec 15.2): "120 chai cash" fills in the fields below. The keyboard's mic works too.
                androidx.compose.material3.OutlinedTextField(
                    value = line,
                    onValueChange = viewModel::typeLine,
                    modifier = Modifier.fillMaxWidth().testTag("one-line"),
                    singleLine = true,
                    label = { Text("Type it") },
                    placeholder = { Text("120 chai cash") },
                    leadingIcon = { AppIconView(AppIcon.Edit, null) },
                    shape = MaterialTheme.shapes.large,
                )

                BigAmountField(
                    value = f.amountText,
                    onValueChange = { v -> viewModel.update { it.copy(amountText = v) } },
                    modifier = Modifier.focusRequester(amountFocus),
                    sums = true,
                )
                // Saved twice? (spec 15.5): never stops Save.
                val twice by viewModel.savedTwice.collectAsStateWithLifecycle()
                twice?.let { com.darsh.expensetracker.core.designsystem.SavedTwiceNote(it, onOpen = null) }

                // Your eight most used categories; "All categories" opens the rest.
                val groups = QuickAdd.topCategories(categories, uses[f.type].orEmpty(), f.type)
                val shown = EntryLayout.firstFew(groups, f.categoryId, QuickAdd.CHIPS) { it.category.id }
                EvenGrid(shown) { g ->
                    val c = g.category
                    val on = c.id == f.categoryId
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                            .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { viewModel.update { it.withCategory(c.id) } }
                            .padding(vertical = Spacing.xs, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconBubble(categoryIcon(c.icon), hexColor(c.color), size = 40.dp)
                        Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
                // All categories, where a new one can be added too (D-42).
                TextButton(onClick = { sheet = Sheet.CATEGORY }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(if (groups.size > shown.size) "All categories" else "All categories or a new one")
                }

                AppCard {
                    val account = accounts.firstOrNull { it.id == f.accountId }
                    PickRowCard(
                        accountIcon(account?.type), tints.account,
                        if (f.type == EntryType.INCOME) "Into" else "Paid from",
                        account?.name, "Pick an account",
                    ) { sheet = Sheet.ACCOUNT }
                    RowDivider()
                    PickRowCard(
                        icon = AppIcon.Calendar,
                        tint = tints.date,
                        label = "When",
                        value = EntryLayout.whenText(LocalDate.parse(f.date), LocalDate.parse(EntryViewModel.today()), f.time?.let { ClockStyle.time(LocalTime.parse(it)) }),
                        placeholder = "",
                    ) { sheet = Sheet.WHEN }
                    RowDivider()
                    NoteRow(f.note, tints.note) { v -> viewModel.update { it.copy(note = v) } }
                }

                // Dated before the account's opening date (spec 10.1).
                clash?.let { c -> OpeningDateNote(c, onUse = viewModel::useOpeningDate, onCountFrom = { viewModel.countFromEntryDate() }) }

                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { onMoreDetails(QuickAdd.prefillOf(f)) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                        Text("More details", maxLines = 1)
                    }
                    PrimaryButton(
                        text = EntryLayout.saveLabel(f.type),
                        onClick = { viewModel.save { id -> haptics.perform(Feel.CONFIRM); onSaved(id) } },
                        enabled = QuickAdd.canSave(f),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    val f = form ?: return
    when (sheet) {
        Sheet.CATEGORY -> {
            val groups = QuickAdd.topCategories(categories, uses[f.type].orEmpty(), f.type)
            CategorySheet(groups, f.categoryId, onClose = { sheet = null }, onNew = { typed -> sheet = null; newCategory = typed }) { id ->
                viewModel.update { it.withCategory(id) }; sheet = null
            }
        }
        Sheet.ACCOUNT, Sheet.TO_ACCOUNT -> AccountSheet(
            if (f.type == EntryType.INCOME) "Into" else "Paid from", accounts, f.accountId,
            onNew = { sheet = null; newAccount = true },
            onClose = { sheet = null },
        ) { id -> viewModel.update { it.copy(accountId = id) }; sheet = null }
        Sheet.WHEN -> WhenSheet(
            day = LocalDate.parse(f.date),
            today = LocalDate.parse(EntryViewModel.today()),
            time = f.time?.let { ClockStyle.time(LocalTime.parse(it)) },
            onDay = { d -> viewModel.update { it.copy(date = d.toString()) } },
            onPickDate = { pickingDate = true },
            onPickTime = { pickingTime = true },
            onClose = { sheet = null },
        )
        null -> Unit
    }

    if (pickingDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = LocalDate.parse(f.date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val day = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        viewModel.update { it.copy(date = day) }
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }

    if (pickingTime) {
        val now = f.time?.let(LocalTime::parse) ?: LocalTime.now()
        var picked by remember { mutableStateOf(now.hour to now.minute) }
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("Time") },
            text = { com.darsh.expensetracker.core.designsystem.WheelTimePicker(now.hour, now.minute, onChange = { h, m -> picked = h to m }) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.update { it.copy(time = LocalTime.of(picked.first, picked.second).format(EntryViewModel.TIME)) }
                    pickingTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancel") } },
        )
    }

    if (newAccount) {
        NewAccountDialog(
            onAdd = { name, t, opening, done -> viewModel.addAccount(name, t, opening, done) },
            onClose = { newAccount = false },
        )
    }

    newCategory?.let { typed ->
        NewCategoryDialog(
            parentName = null,
            startName = typed,
            onAdd = { name, icon, color, done -> viewModel.addCategory(name, icon, color, done) },
            onClose = { newCategory = null },
        )
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text("Discard this entry?") },
            text = { Text("What you typed won't be saved.") },
            confirmButton = { TextButton(onClick = { askDiscard = false; onClose() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text("Keep editing") } },
        )
    }

    message?.let { m ->
        AlertDialog(
            onDismissRequest = viewModel::clearMessage,
            title = { Text("Can't save yet") },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = viewModel::clearMessage) { Text("OK") } },
        )
    }
}
