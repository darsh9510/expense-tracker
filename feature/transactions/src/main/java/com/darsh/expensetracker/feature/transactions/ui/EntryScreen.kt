package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.feature.transactions.domain.TemplateItem
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.platform.testTag
import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import com.darsh.expensetracker.core.common.ClockStyle
import androidx.activity.compose.BackHandler
import com.darsh.expensetracker.core.designsystem.BigAmountField
import com.darsh.expensetracker.core.designsystem.AppCard
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.TopAppBarDefaults
import com.darsh.expensetracker.feature.transactions.domain.EntryLayout
import com.darsh.expensetracker.core.database.accounts.DefaultAccount
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.SendBack
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.feature.splits.ui.SplitEditor
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.OpeningDateNote
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SavedGlow
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.core.designsystem.WheelTimePicker
import com.darsh.expensetracker.feature.transactions.data.SavedEntry
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryRules
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.TagRules
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Add or edit an expense or income (spec 2.4). [entryId] null means a new entry.
 * [onSaved] gets what changed, so the caller can offer Undo.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(
    viewModel: EntryViewModel,
    entryId: String?,
    onSaved: (SavedEntry) -> Unit,
    onClose: () -> Unit,
    refundOf: String? = null,
    onAddRefund: (expenseId: String) -> Unit = {},
    onOpenHistory: (entryId: String) -> Unit = {},
    /** Opens an earlier entry from the "Saved twice?" line (spec 15.5). Null leaves the line plain. */
    onOpenEntry: ((String) -> Unit)? = null,
    onMakeRecurring: ((RecurringStart) -> Unit)? = null,
    /** Opened from a "Remind me" notification: (rule id, date) to fill the entry from (spec 2.7). */
    fromRule: Pair<String, String>? = null,
    /** Shows the Split switch (spec 3.3). Off until v0.3 is released (developer switch). */
    showSplit: Boolean = true,
    /** "Lend or borrow money" for a new entry: loans have their own screen (spec 3.6). */
    onLendOrBorrow: (() -> Unit)? = null,
    /** Paying a card's bill: (card account id, amount) to fill a transfer with (spec 4.3). */
    payCard: Pair<String, Long>? = null,
    /** A new entry filled in from elsewhere, such as a subscription renewal (spec 4.4). */
    prefill: com.darsh.expensetracker.feature.transactions.domain.EntryPrefill? = null,
    /** The form is a template made or changed on its own (spec 12.4): Save keeps only the template. */
    template: TemplateEdit? = null,
    onTemplateSaved: () -> Unit = {},
    /** A new entry filled from this template (spec 12.4: a widget button that needs details). */
    fromTemplate: String? = null,
    /** Add again (spec 12.7): a new entry filled from this one. */
    copyOf: String? = null,
    /** Send back (spec 21.2): a transfer the other way round for what is left of this one. */
    sendBack: String? = null,
    /** Shows Save and add another next to Save (spec 12.8): only for a plain new entry. */
    addAnother: Boolean = false,
    /** Each entry saved with Save and add another (the form stays open). */
    onAddedAnother: (SavedEntry) -> Unit = {},
) {
    LaunchedEffect(entryId, refundOf, fromRule, payCard, prefill, template, fromTemplate, copyOf, sendBack) {
        if (template != null) viewModel.startTemplate(template.id) else viewModel.start(entryId, refundOf, fromRule, payCard, prefill, fromTemplate, copyOf, sendBack)
    }
    val templateNameText by viewModel.templateName.collectAsStateWithLifecycle()
    val recentExpenses by viewModel.recentExpenses.collectAsStateWithLifecycle()
    val refundInfo by viewModel.refundInfo.collectAsStateWithLifecycle()
    val loadedId by viewModel.loadedId.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val addedLine by viewModel.addedLine.collectAsStateWithLifecycle()
    // Spec 12.1: a tick when Save works, a double buzz when it can't, and a firmer one for Trash.
    val haptics = LocalHaptics.current
    LaunchedEffect(message) { if (message != null) haptics.perform(Feel.REJECT) }
    val savedFeel: (SavedEntry) -> Unit = { s ->
        val deleted = s.action == com.darsh.expensetracker.feature.transactions.domain.HistoryAction.DELETE
        haptics.perform(if (deleted) Feel.HEAVY else Feel.CONFIRM)
        // The saved entry glows where it lands (spec 12.10). Trash keeps its own sign: the row folds away.
        if (!deleted) SavedGlow.mark(s.id, viewModel.form.value.date)
        onSaved(s)
    }
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    var templateName by remember { mutableStateOf<String?>(null) }
    var templateError by remember { mutableStateOf<String?>(null) }
    var templateSaved by remember { mutableStateOf(false) }

    var askDiscard by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    var tagText by remember { mutableStateOf("") }
    val categoryUse by viewModel.categoryUse.collectAsStateWithLifecycle()
    val moreOpen by viewModel.moreOpen.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    /** "+ New account" is open: false for the entry's account, true for a transfer's To, null when closed. */
    var newAccountFor by remember { mutableStateOf<Boolean?>(null) }
    /** "New category" (D-42): the parent's id and name for a subcategory, or null for a category, and the name typed so far. */
    var newCategory by remember { mutableStateOf<Triple<String?, String?, String>?>(null) }
    val amountFocus = remember { FocusRequester() }

    val ready = loadedId == entryId
    var moreShown by remember(ready) {
        mutableStateOf(EntryLayout.startsOpen(moreOpen, editing = entryId != null, hasSplit = form.split != null, tags = if (form.type == EntryType.TRANSFER) 0 else form.tags.size))
    }
    val leave = { if (viewModel.hasChanges) askDiscard = true else onClose() }
    BackHandler(onBack = leave)

    // A new entry opens with the amount box focused, so the number keyboard comes up straight away.
    LaunchedEffect(ready) { if (ready && entryId == null) runCatching { amountFocus.requestFocus() } }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    // What kind of entry, as one switch in the top bar (D-35). Refunds are added from their expense, so they keep a title.
                    if (form.type == EntryType.REFUND) Text(if (entryId != null) "Edit refund" else "New refund")
                    else TypeSwitch(form.type) { t -> viewModel.update { it.withType(t) } }
                },
                navigationIcon = { IconButton(onClick = leave) { AppIconView(AppIcon.Close, "Close") } },
                actions = {
                    if (entryId != null) {
                        IconButton(onClick = { viewModel.moveToTrash(entryId) { saved -> haptics.perform(Feel.HEAVY); if (saved != null) onSaved(saved) else onClose() } }) { AppIconView(AppIcon.Delete, "Move to Trash") }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        // Save stays in sight above the keyboard (spec 9.8), and says what it saves (D-35).
        bottomBar = {
            if (ready) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Save and add another (spec 12.8): saves, then clears the form for the next one.
                        if (addAnother && template == null && entryId == null && form.type != EntryType.REFUND) {
                            com.darsh.expensetracker.core.designsystem.SecondaryButton(
                                text = "Save and add another",
                                onClick = { viewModel.saveAndAddAnother { s -> haptics.perform(Feel.CONFIRM); SavedGlow.mark(s.id, viewModel.form.value.date); onAddedAnother(s); runCatching { amountFocus.requestFocus() } } },
                                modifier = Modifier.weight(1f).testTag("save-add-another"),
                            )
                        }
                        PrimaryButton(
                            text = if (template != null) "Save template" else EntryLayout.saveLabel(form.type),
                            onClick = {
                                if (template != null) viewModel.saveTemplate(template.id) { haptics.perform(Feel.CONFIRM); onTemplateSaved() }
                                else viewModel.save(entryId, savedFeel)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (!ready) return@Scaffold
        val tints = RowTints.of(MaterialTheme.colorScheme.background.luminance() < 0.5f)
        val todayDate = LocalDate.parse(EntryViewModel.today())
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // "Saved Lunch ₹220 · 3 added" after Save and add another (spec 12.8).
            addedLine?.let { line ->
                Row(Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("added-line"), verticalAlignment = Alignment.CenterVertically) {
                    AppIconView(AppIcon.Check, null, tint = MaterialTheme.colorScheme.primary)
                    Text("  $line", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            // A template's name comes first (spec 12.4).
            if (template != null) {
                OutlinedTextField(
                    value = templateNameText,
                    onValueChange = viewModel::setTemplateName,
                    label = { Text("Name") },
                    placeholder = { Text("For example Chai ₹20") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("template-name"),
                )
                Text(
                    "Leave the amount empty if it changes each time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Quick templates for a new entry (spec 2.8): one "Use a template" button at the top opens a list, so
            // more templates don't crowd the form (D-63). Tap a name to fill the form; the + beside it adds it now.
            if (template == null && entryId == null && refundOf == null && sendBack == null && templates.isNotEmpty()) {
                TemplatePicker(
                    templates,
                    onUse = { t -> viewModel.useTemplate(t) },
                    onAddNow = { t -> viewModel.quickAdd(t, savedFeel) },
                )
            }

            // 1. The amount, huge, with the number keyboard up.
            BigAmountField(
                value = form.amountText,
                onValueChange = { v -> viewModel.update { it.copy(amountText = v) } },
                modifier = Modifier.padding(vertical = Spacing.lg).focusRequester(amountFocus),
                sums = template == null,
            )
            // Sending a transfer back: what is left of it, or how far over this goes (spec 21.2). Never stops Save.
            val sendBackLeft by viewModel.sendBackLeft.collectAsStateWithLifecycle()
            if (form.type == EntryType.TRANSFER && form.refundOfId != null) {
                SendBack.formLine(com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText), sendBackLeft)?.let { line ->
                    Text(
                        line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.sm).testTag("send-back-left"),
                    )
                }
            }
            // Saved twice? (spec 15.5): never stops Save.
            val twice by viewModel.savedTwice.collectAsStateWithLifecycle()
            if (template == null) twice?.let { (text, id) ->
                com.darsh.expensetracker.core.designsystem.SavedTwiceNote(
                    text, onOpen = if (id != null && onOpenEntry != null) ({ onOpenEntry(id) }) else null,
                    modifier = Modifier.padding(bottom = Spacing.sm),
                )
            }

            // 2. Category: one row saying what's chosen, the four most used right under it, all of them in a sheet.
            val kind = form.type.categoryKind
            if (kind != null) {
                val uses = categoryUse[form.type].orEmpty()
                val groups = EntryLayout.byUse(CategoryRules.tree(categories, kind, forPicker = true), uses) { it.category.id }
                val chosen = groups.firstOrNull { it.category.id == form.categoryId }
                val sub = chosen?.subcategories?.firstOrNull { it.id == form.subcategoryId }
                AppCard {
                    PickRowCard(
                        icon = chosen?.let { categoryIcon(it.category.icon) } ?: AppIcon.Category,
                        tint = chosen?.let { hexColor(it.category.color) } ?: MaterialTheme.colorScheme.primary,
                        label = "Category",
                        value = chosen?.let { c -> listOfNotNull(c.category.name, sub?.name).joinToString(" · ") },
                        placeholder = "Pick a category",
                        onClick = { sheet = Sheet.CATEGORY },
                    )
                    val quick = EntryLayout.firstFew(groups, form.categoryId, EntryLayout.QUICK) { it.category.id }
                    FlowRow(
                        Modifier.padding(start = RowIndent, end = Spacing.md, bottom = Spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        quick.forEach { g ->
                            FilterChip(
                                selected = form.categoryId == g.category.id,
                                onClick = { viewModel.update { it.withCategory(g.category.id) } },
                                label = { Text(g.category.name, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    val subs = chosen?.subcategories.orEmpty()
                    if (chosen != null) {
                        FlowRow(
                            Modifier.padding(start = RowIndent, end = Spacing.md, bottom = Spacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            subs.forEach { s ->
                                FilterChip(
                                    selected = form.subcategoryId == s.id,
                                    onClick = { viewModel.update { it.copy(subcategoryId = if (it.subcategoryId == s.id) null else s.id) } },
                                    label = { Text(s.name) },
                                    leadingIcon = { AppIconView(AppIcon.Subcategory, null, size = 16.dp) },
                                )
                            }
                            // A new subcategory of the chosen category (D-42).
                            FilterChip(
                                selected = false,
                                onClick = { newCategory = Triple(chosen.category.id, chosen.category.name, "") },
                                label = { Text("Subcategory") },
                                leadingIcon = { AppIconView(AppIcon.Add, null, size = 16.dp) },
                            )
                        }
                    }
                }
            }

            // 3. Account(s), When and Note: one row each, in one card.
            AppCard {
                val accountName = { id: String? -> accounts.firstOrNull { it.id == id }?.name }
                val accountIcon = { id: String? -> accountIcon(accounts.firstOrNull { it.id == id }?.type) }
                when {
                    form.type == EntryType.TRANSFER -> {
                        PickRowCard(accountIcon(form.accountId), tints.account, "From", accountName(form.accountId), "Pick an account") { sheet = Sheet.ACCOUNT }
                        RowDivider()
                        PickRowCard(accountIcon(form.toAccountId), tints.account, "To", accountName(form.toAccountId), "Pick an account") { sheet = Sheet.TO_ACCOUNT }
                        RowDivider()
                    }
                    form.type == EntryType.REFUND -> {
                        PickRowCard(accountIcon(form.accountId), tints.account, "Back to account", accountName(form.accountId), "Pick an account") { sheet = Sheet.ACCOUNT }
                        RowDivider()
                    }
                    // Someone else paid: no money left your accounts, so there's nothing to pick (spec 3.4).
                    form.split?.paidBy == null -> {
                        val label = if (form.type == EntryType.INCOME) "Into" else "Paid from"
                        PickRowCard(accountIcon(form.accountId), tints.account, label, accountName(form.accountId), "Pick an account") { sheet = Sheet.ACCOUNT }
                        RowDivider()
                    }
                }
                // A template has no date: it's dated when it's used (spec 12.4).
                if (template == null) {
                    val day = LocalDate.parse(form.date)
                    PickRowCard(
                        icon = AppIcon.Calendar,
                        tint = tints.date,
                        label = if (EntryForm.isUpcoming(form.date, EntryViewModel.today())) "When · Upcoming" else "When",
                        value = EntryLayout.whenText(day, todayDate, form.time?.let { ClockStyle.time(LocalTime.parse(it)) }),
                        placeholder = "",
                        onClick = { sheet = Sheet.WHEN },
                    )
                    RowDivider()
                }
                NoteRow(form.note, tints.note) { v -> viewModel.update { it.copy(note = v) } }
            }

            // A transfer you mean to return stays in To send back until it has gone back (spec 21.2). A return itself has no switch.
            if (form.type == EntryType.TRANSFER && template == null && form.refundOfId == null) {
                AppCard {
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            value = form.sendBackLater, role = Role.Switch,
                            onValueChange = { on -> haptics.perform(Feel.TAP); viewModel.update { it.withSendBack(on) } },
                        ).padding(Spacing.md).testTag("send-back-switch"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = Spacing.md)) {
                            Text("Send this back later", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Keeps it under To send back on Home until the money has gone back.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        androidx.compose.material3.Switch(checked = form.sendBackLater, onCheckedChange = null)
                    }
                }
            }

            // Dated before an account's opening date: say so, and offer both fixes (spec 10.1).
            val clash by viewModel.openingClash.collectAsStateWithLifecycle()
            if (template == null) clash?.let { c -> OpeningDateNote(c, onUse = viewModel::useOpeningDate, onCountFrom = { viewModel.countFromEntryDate() }) }

            if (form.type == EntryType.REFUND) {
                AppCard { Column(Modifier.padding(Spacing.md)) { RefundOfPicker(recentExpenses, categories, form.refundOfId, onPick = { viewModel.pickRefundOf(it) }) } }
            }


            // 4. Everything else, one tap away (spec 9.8). Opens by itself when an entry being edited uses any of it.
            val canSplit = form.type == EntryType.EXPENSE && (showSplit || form.split != null)
            val summary = EntryLayout.moreSummary(splitPeople = form.split?.people?.size, tags = if (form.type == EntryType.TRANSFER) 0 else form.tags.size)
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                    .clickable(onClickLabel = if (moreShown) "Hide more options" else "Show more options") { moreShown = !moreShown; viewModel.setMoreOpen(moreShown) }
                    .padding(horizontal = Spacing.md, vertical = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                AppIconView(if (moreShown) AppIcon.Remove else AppIcon.Add, null, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text("More options", style = MaterialTheme.typography.titleSmall)
                    Text(
                        summary ?: "Split, tags, time, template, repeat",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (summary != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppIconView(if (moreShown) AppIcon.ExpandLess else AppIcon.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (moreShown) {
                AppCard {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        if (canSplit) {
                            SplitEditor(
                                split = form.split,
                                totalPaise = com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText)?.takeIf { it > 0 },
                                people = people,
                                onChange = viewModel::updateSplit,
                                onAddPerson = viewModel::addPerson,
                                events = events,
                            )
                        }

                        // A transfer is just money moving between your accounts: no tags (spec 2.5).
                        if (form.type != EntryType.TRANSFER) {
                            SectionHeading("Tags")
                            if (form.tags.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                    form.tags.forEach { t ->
                                        InputChip(
                                            selected = false,
                                            onClick = { viewModel.update { it.withoutTag(t) } },
                                            label = { Text(t) },
                                            trailingIcon = { AppIconView(AppIcon.Close, "Remove $t", size = 16.dp) },
                                        )
                                    }
                                }
                            }
                            val addTag = { text: String ->
                                // "goa" picks an existing "Goa" rather than making a second tag (spec 2.3).
                                val name = TagRules.existing(text, allTags)?.name ?: text
                                viewModel.update { it.withTag(name) }
                                tagText = ""
                            }
                            OutlinedTextField(
                                value = tagText,
                                onValueChange = { tagText = it },
                                label = { Text("Add a tag") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addTag(tagText) }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            val suggestions = TagRules.suggestions(tagText, allTags).filter { s -> form.tags.none { TagRules.sameName(it, s.name) } }
                            // A Bank charge chip is always offered for expenses (spec 18.4).
                            val offerCharge = com.darsh.expensetracker.core.common.BankCharge.offer(form.type == EntryType.EXPENSE, form.tags) &&
                                suggestions.none { com.darsh.expensetracker.core.common.BankCharge.isTag(it.name) }
                            if (suggestions.isNotEmpty() || offerCharge) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                    suggestions.forEach { s -> SuggestionChip(onClick = { addTag(s.name) }, label = { Text(s.name) }) }
                                    if (offerCharge) SuggestionChip(
                                        onClick = { addTag(com.darsh.expensetracker.core.common.BankCharge.TAG) },
                                        label = { Text(com.darsh.expensetracker.core.common.BankCharge.TAG) },
                                        modifier = Modifier.testTag("bank-charge-chip"),
                                    )
                                }
                            }
                        }

                        if (refundOf == null && template == null) {
                            TextButton(
                                onClick = { templateError = null; templateSaved = false; templateName = viewModel.suggestedTemplateName() },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AppIconView(AppIcon.Template, null, size = 18.dp)
                                Text(if (templateSaved) "  Saved as template" else "  Save as template")
                            }
                        }

                        if (onMakeRecurring != null && refundOf == null && fromRule == null && form.type != EntryType.REFUND) {
                            TextButton(onClick = { onMakeRecurring(viewModel.recurringStart(savedEntry = entryId != null)) }, modifier = Modifier.fillMaxWidth()) {
                                AppIconView(AppIcon.Repeat, null, size = 18.dp)
                                Text("  Make recurring")
                            }
                        }

                        if (entryId == null && refundOf == null && onLendOrBorrow != null) {
                            TextButton(onClick = onLendOrBorrow, modifier = Modifier.fillMaxWidth()) {
                                AppIconView(AppIcon.People, null, size = 18.dp)
                                Text("  Lend or borrow money")
                            }
                        }
                    }
                }
            }

            if (entryId != null) {
                TextButton(onClick = { onOpenHistory(entryId) }, modifier = Modifier.fillMaxWidth()) {
                    AppIconView(AppIcon.History, null, size = 18.dp)
                    Text("  Edit history")
                }
            }

            // On a saved expense: how much came back, and a way to record a refund (spec 2.6).
            refundInfo?.let { (refunded, total) ->
                if (refunded > 0) {
                    Text(
                        "Refunded ${Money.formatList(refunded)} of ${Money.formatList(total)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTheme.money.income,
                    )
                }
                if (entryId != null && refunded < total) {
                    OutlinedButton(onClick = { onAddRefund(entryId) }, modifier = Modifier.fillMaxWidth()) { Text("Add refund") }
                }
            }
            Spacer(Modifier.height(Spacing.md))
        }
    }

    // The sheets that open from a row (D-35).
    when (sheet) {
        Sheet.CATEGORY -> form.type.categoryKind?.let { kind ->
            val uses = categoryUse[form.type].orEmpty()
            val groups = EntryLayout.byUse(CategoryRules.tree(categories, kind, forPicker = true), uses) { it.category.id }
            CategorySheet(groups, form.categoryId, onClose = { sheet = null }, onNew = { typed -> sheet = null; newCategory = Triple(null, null, typed) }) { id ->
                viewModel.update { it.withCategory(id) }; sheet = null
            }
        }
        Sheet.ACCOUNT, Sheet.TO_ACCOUNT -> {
            val asTo = sheet == Sheet.TO_ACCOUNT
            val title = when {
                asTo -> "To"
                form.type == EntryType.TRANSFER -> "From"
                form.type == EntryType.REFUND -> "Back to account"
                form.type == EntryType.INCOME -> "Into"
                else -> "Paid from"
            }
            val list = if (asTo) accounts.filter { it.id != form.accountId } else accounts
            AccountSheet(
                title, list, if (asTo) form.toAccountId else form.accountId,
                onNew = { sheet = null; newAccountFor = asTo },
                onClose = { sheet = null },
            ) { id -> viewModel.update { if (asTo) it.copy(toAccountId = id) else it.copy(accountId = id) }; sheet = null }
        }
        Sheet.WHEN -> {
            val day = LocalDate.parse(form.date)
            WhenSheet(
                day = day,
                today = LocalDate.parse(EntryViewModel.today()),
                time = form.time?.let { ClockStyle.time(LocalTime.parse(it)) },
                onDay = { d -> viewModel.update { it.copy(date = d.toString()) } },
                onPickDate = { pickingDate = true },
                onPickTime = { pickingTime = true },
                onClose = { sheet = null },
            )
        }
        null -> Unit
    }

    templateName?.let { name ->
        AlertDialog(
            onDismissRequest = { templateName = null },
            title = { Text("Save as template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("Leave the amount empty if it changes each time, and you'll only type the amount.")
                    OutlinedTextField(
                        value = name,
                        onValueChange = { templateName = it; templateError = null },
                        label = { Text("Name") },
                        singleLine = true,
                        isError = templateError != null,
                        supportingText = templateError?.let { e -> { Text(e) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveAsTemplate(name) { error ->
                        if (error == null) { templateName = null; templateSaved = true } else templateError = error
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { templateName = null }) { Text("Cancel") } },
        )
    }

    newCategory?.let { (parentId, parentName, typed) ->
        NewCategoryDialog(
            parentName = parentName,
            startName = typed,
            onAdd = { name, icon, color, done -> viewModel.addCategory(name, icon, color, parentId, done) },
            onClose = { newCategory = null },
        )
    }

    newAccountFor?.let { asTo ->
        NewAccountDialog(
            onAdd = { name, type, opening, done -> viewModel.addAccount(name, type, opening, asTo, done) },
            onClose = { newAccountFor = null },
        )
    }

    // Why Save didn't work, as a pop-up rather than a small red line that's easy to miss (Darsh, 10 Dec 2026).
    message?.let { m ->
        AlertDialog(
            onDismissRequest = viewModel::clearMessage,
            title = { Text("Can't save yet") },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = viewModel::clearMessage) { Text("OK") } },
        )
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("What you typed here won't be saved.") },
            confirmButton = { TextButton(onClick = { askDiscard = false; onClose() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text("Keep editing") } },
        )
    }

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.parse(form.date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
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
        val now = form.time?.let(LocalTime::parse) ?: LocalTime.now()
        var picked by remember { mutableStateOf(now.hour to now.minute) }
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("Time") },
            text = { WheelTimePicker(now.hour, now.minute, onChange = { h, m -> picked = h to m }) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.update { it.copy(time = LocalTime.of(picked.first, picked.second).format(EntryViewModel.TIME)) }
                    pickingTime = false
                }) { Text("OK") }
            },
            dismissButton = {
                // Without a time, the entry sorts to the end of its day (spec 2.4).
                TextButton(onClick = { viewModel.update { it.copy(time = null) }; pickingTime = false }) { Text("No time") }
            },
        )
    }
}

/** "+ New account" from inside an entry (spec 9.8): name, type and an optional opening balance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NewAccountDialog(onAdd: (name: String, type: DefaultAccount.Type, opening: String, done: (String?) -> Unit) -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(DefaultAccount.Type.BANK) }
    var opening by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("New account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AppTextField(value = name, onValueChange = { name = it; error = null }, label = "Name, for example HDFC or Paytm")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    DefaultAccount.Type.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                AmountField(value = opening, onValueChange = { opening = it; error = null }, label = "Money in it now (optional)")
                Text(
                    "Card details such as the statement day can be added later from Accounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(name, type, opening) { e -> if (e == null) onClose() else error = e } }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

/** Picks the expense a refund belongs to, or none for cashback on its own (spec 2.6). */
@Composable
private fun RefundOfPicker(
    expenses: List<TransactionEntity>,
    categories: List<CategoryItem>,
    selected: String?,
    onPick: (String?) -> Unit,
) {
    SectionHeading("Refund of")
    val names = categories.associate { it.id to it.name }
    Column {
        PickRow("Nothing: it's cashback or a reward", selected == null) { onPick(null) }
        expenses.take(15).forEach { e ->
            val label = listOfNotNull(names[e.categoryId], e.note).joinToString(" · ").ifEmpty { "Expense" }
            val day = LocalDate.parse(e.date).format(DateTimeFormatter.ofPattern("d MMM"))
            PickRow("$day  $label  ${Money.formatList(e.amountPaise)}", selected == e.id) { onPick(e.id) }
        }
    }
}

@Composable
private fun PickRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A template chip that knows a tap from a long press. */
/**
 * "Use a template" at the top of Add entry (D-63): a wide button with the count and an arrow, which opens a list of
 * every template. A name fills the form; the + on its right adds it straight away for today.
 */
@Composable
private fun TemplatePicker(templates: List<TemplateItem>, onUse: (TemplateItem) -> Unit, onAddNow: (TemplateItem) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
        Surface(
            onClick = { open = true },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.fillMaxWidth().testTag("template-picker"),
        ) {
            Row(Modifier.padding(horizontal = Spacing.md, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIconView(AppIcon.Template, null)
                Text("Use a template", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(start = Spacing.sm))
                Text("${templates.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = Spacing.xs))
                AppIconView(if (open) AppIcon.ExpandLess else AppIcon.ExpandMore, null)
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 360.dp).testTag("template-list"),
        ) {
            templates.forEach { t ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(t.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            Text(
                                t.draft.amountPaise?.let { Money.formatList(it) } ?: "Type the amount",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = { open = false; onUse(t) },
                    trailingIcon = {
                        // Only templates with an amount can be added without the form.
                        if (t.draft.amountPaise != null) {
                            IconButton(onClick = { open = false; onAddNow(t) }) { AppIconView(AppIcon.Add, "Add ${t.name} now") }
                        }
                    },
                )
            }
        }
    }
}

/** Add entry opened as a template (spec 12.4): [id] to change one, null for a new one. */
data class TemplateEdit(val id: String?)
