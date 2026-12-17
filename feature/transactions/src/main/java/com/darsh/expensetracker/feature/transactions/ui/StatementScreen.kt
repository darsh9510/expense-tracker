package com.darsh.expensetracker.feature.transactions.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.AmountWay
import com.darsh.expensetracker.feature.transactions.domain.StatementBank
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.StatementChoice
import com.darsh.expensetracker.feature.transactions.domain.StatementColumns
import com.darsh.expensetracker.feature.transactions.domain.StatementLayout
import com.darsh.expensetracker.feature.transactions.domain.StatementLine
import com.darsh.expensetracker.feature.transactions.domain.StatementRow
import com.darsh.expensetracker.feature.transactions.domain.StatementRows
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * Settings > Your data > Add from a statement (spec 16.1): pick a CSV, Excel or JSON file, match its columns and
 * names once, tick the rows, and add them all at once. Nothing is saved until Add.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementScreen(viewModel: StatementViewModel, onBack: () -> Unit, onOpenEntries: () -> Unit) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { viewModel.open(it) } }
    val launch: (StatementSource) -> Unit = { source -> viewModel.begin(source); pick.launch(FILE_TYPES) }
    val leave = { viewModel.reset(); onBack() }
    BackHandler(onBack = leave)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (s.step == StatementStep.PICK || s.fileName.isEmpty()) "Add from a statement" else s.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = leave) { AppIconView(AppIcon.Back, "Back") } },
                actions = {
                    if (s.step == StatementStep.LIST) TextButton(onClick = viewModel::changeMatching) { Text("Change matching") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (s.step) {
                StatementStep.PICK -> PickPage(viewModel, s, StatementRows.formats(memories), accounts, launch)
                StatementStep.BANK_ACCOUNT -> BankAccountPage((s.source as StatementSource.Bank).bank, accounts) { bank, id ->
                    viewModel.setBankAccount(bank, id); launch(StatementSource.Bank(bank))
                }
                StatementStep.PASSWORD -> PasswordPage(s.message, onOpen = viewModel::unlock, onCancel = viewModel::reset)
                StatementStep.READING, StatementStep.ADDING -> Waiting(if (s.step == StatementStep.READING) "Reading the file" else "Adding the entries")
                StatementStep.COLUMNS -> ColumnsPage(viewModel, s.table!!.header, s.memory.layout, viewModel.preview(s))
                StatementStep.VALUES -> ValuesPage(viewModel, s, accounts, categories)
                StatementStep.LIST -> ListPage(viewModel, s, accounts, categories)
                StatementStep.DONE -> DonePage(s, onUndo = viewModel::undo, onOpenEntries = { viewModel.reset(); onOpenEntries() }, onAnother = viewModel::reset)
            }
        }
    }
}

/** Every file the picker offers: CSV, text, JSON and Excel; old Excel and PDF too, so the app can say what to do with them. */
private val FILE_TYPES = arrayOf(
    "text/*", "application/json", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-excel", "application/pdf", "application/octet-stream",
)

/** "Which statement?" (spec 16.3): the banks built in, your own formats, then any file. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickPage(
    viewModel: StatementViewModel, s: StatementState, formats: List<Pair<String, String>>,
    accounts: List<AccountWithBalance>, launch: (StatementSource) -> Unit,
) {
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        s.message?.let {
            AppCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("statement-message"))
                    if (s.mismatch) OutlinedButton(onClick = viewModel::matchMyself, modifier = Modifier.fillMaxWidth()) { Text("Match the columns myself") }
                }
            }
        }
        SectionHeading("Which statement?")
        AppCard {
            Column {
                StatementBank.entries.forEach { bank ->
                    val account = viewModel.bankAccount(bank)?.let { id -> accounts.firstOrNull { it.id == id }?.name }
                    val change: (@Composable () -> Unit)? =
                        if (account == null) null else { { TextButton(onClick = { viewModel.askBankAccount(bank) }) { Text("Change") } } }
                    SourceRow(
                        bank.label, account?.let { "Into $it" } ?: "Pick its account first", AppIcon.Bank,
                        onClick = { if (account != null) launch(StatementSource.Bank(bank)) else viewModel.askBankAccount(bank) },
                        action = change,
                        tag = "bank-${bank.name}",
                    )
                }
            }
        }
        if (formats.isNotEmpty()) {
            SectionHeading("Your formats")
            AppCard {
                Column {
                    formats.forEach { (key, name) ->
                        SourceRow(
                            name, "Your saved columns and choices", AppIcon.Template,
                            onClick = { launch(StatementSource.Format(key, name)) },
                            action = { IconButton(onClick = { editing = key to name }) { AppIconView(AppIcon.Edit, "Rename or delete $name") } },
                            tag = "format-$name",
                        )
                    }
                }
            }
        }
        AppCard {
            SourceRow("Another file", "CSV, Excel or JSON: match its columns yourself", AppIcon.Add, onClick = { launch(StatementSource.Any) }, tag = "pick-statement")
        }
        Hint(
            "Download your statement as Excel or CSV from your bank's app or net banking (PDF can't be read). " +
                "Nothing is saved until you tap Add, and rows already in the app start unticked. The file isn't kept, synced or sent anywhere.",
        )
    }
    editing?.let { (key, name) -> FormatSheet(name, onClose = { editing = null }, onRename = { viewModel.renameFormat(key, it); editing = null }, onDelete = { viewModel.deleteFormat(key); editing = null }) }
}

@Composable
private fun SourceRow(title: String, detail: String, icon: AppIcon, onClick: () -> Unit, action: (@Composable () -> Unit)? = null, tag: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = Spacing.md, vertical = Spacing.sm).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconView(icon, null)
        Column(Modifier.weight(1f).padding(start = Spacing.md)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        action?.invoke()
    }
}

/** Rename or delete one of your formats. Entries already added stay as they are. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormatSheet(name: String, onClose: () -> Unit, onRename: (String) -> Unit, onDelete: () -> Unit) {
    var text by remember { mutableStateOf(name) }
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md).padding(bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedTextField(text, { text = it.take(40) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onRename(text) }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Save name") }
            TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) { Text("Delete this format", color = MaterialTheme.colorScheme.error) }
            Hint("Deleting a format doesn't change any entries.")
        }
    }
}

/** Which account a bank's statements are for, asked once (spec 16.3). */
@Composable
private fun BankAccountPage(bank: StatementBank, accounts: List<AccountWithBalance>, onPick: (StatementBank, String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        item { SectionHeading("Which account are your ${bank.short} statements for?") }
        item { Hint("Asked once. Change it later from the list.") }
        items(accounts, key = { it.id }) { a ->
            AppCard { SourceRow(a.name, Money.formatList(a.balancePaise), AppIcon.Wallet, onClick = { onPick(bank, a.id) }, tag = "account-${a.id}") }
        }
    }
}

/** SBI's Excel statements are locked with a password. It opens the file once and is never saved. */
@Composable
private fun PasswordPage(message: String?, onOpen: (String) -> Unit, onCancel: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text("This file is locked with a password.", style = MaterialTheme.typography.titleMedium)
        Hint("SBI's email or download page says what it is. It's used once to open the file and never saved.")
        OutlinedTextField(
            text, { text = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("statement-password"),
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
        )
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = { onOpen(text) }, enabled = text.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Open") }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }
}

@Composable
private fun Waiting(text: String) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator()
        Text(text, modifier = Modifier.padding(top = Spacing.md), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---- Match the columns ----

@Composable
private fun ColumnsPage(viewModel: StatementViewModel, header: List<String>, layout: StatementLayout, preview: List<StatementLine>) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    fun set(l: StatementLayout) = viewModel.setLayout(l)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Which column is which? Filled in where the app could tell.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            ColumnPick("Date", layout.date, header, optional = false) { set(layout.copy(date = it)) }
            Text("Amount", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.sm))
            val ways = listOf(AmountWay.DEBIT_CREDIT to "Debit and credit", AmountWay.SIGNED to "One column", AmountWay.WITH_FLAG to "Amount and type")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ways.forEachIndexed { i, (w, label) ->
                    SegmentedButton(
                        selected = layout.way == w, onClick = { set(layout.copy(way = w)) },
                        shape = SegmentedButtonDefaults.itemShape(i, ways.size),
                        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
            when (layout.way) {
                AmountWay.DEBIT_CREDIT -> {
                    ColumnPick("Money out (debit, withdrawal)", layout.debit, header, optional = false) { set(layout.copy(debit = it)) }
                    ColumnPick("Money in (credit, deposit)", layout.credit, header, optional = false) { set(layout.copy(credit = it)) }
                }
                AmountWay.SIGNED -> {
                    ColumnPick("Amount", layout.amount, header, optional = false) { set(layout.copy(amount = it)) }
                    Hint("A minus sign, or \"Dr\" after the number, means money out. \"Cr\" or a plus sign means money in.")
                }
                AmountWay.WITH_FLAG -> {
                    ColumnPick("Amount", layout.amount, header, optional = false) { set(layout.copy(amount = it)) }
                    ColumnPick("Which way", layout.flag, header, optional = false) { set(layout.copy(flag = it, inValues = emptySet())) }
                    if (layout.flag.isNotEmpty()) {
                        Hint("Tick the values that mean money came in:")
                        val values = state.table?.let { StatementColumns.flagValues(it, layout.flag) }.orEmpty()
                        values.forEach { v ->
                            val k = StatementColumns.key(v)
                            Row(
                                Modifier.fillMaxWidth().clickable { set(layout.copy(inValues = if (k in layout.inValues) layout.inValues - k else layout.inValues + k)) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = k in layout.inValues, onCheckedChange = null, modifier = Modifier.padding(Spacing.sm))
                                Text(v.ifBlank { "(empty)" })
                            }
                        }
                    }
                }
            }
            Text("Optional", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.sm))
            ColumnPick("Description (becomes the note)", layout.description, header, optional = true) { set(layout.copy(description = it)) }
            ColumnPick("Add to the note", layout.extra, header, optional = true) { set(layout.copy(extra = it)) }
            ColumnPick("Bank or account", layout.account, header, optional = true, noneText = "One account for the whole file") { set(layout.copy(account = it)) }
            ColumnPick("Category", layout.category, header, optional = true) { set(layout.copy(category = it)) }

            Text("First rows", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.sm))
            if (preview.isEmpty()) Hint("No rows can be read with these columns yet.")
            preview.forEach { l ->
                Text(
                    "${DAY.format(l.date)} · ${l.note.ifBlank { "No description" }} · " +
                        (l.paise?.let { Money.formatList(it) + if (l.moneyIn) " in" else " out" } ?: "can't read the amount"),
                    style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        BottomButton("Next", enabled = layout.complete && preview.isNotEmpty(), tag = "statement-columns-next", onClick = viewModel::columnsDone)
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** A field that opens a list: the column names, plus None for optional ones. */
@Composable
private fun ColumnPick(label: String, value: String, header: List<String>, optional: Boolean, noneText: String = "None", onPick: (String) -> Unit) {
    val options = (if (optional) listOf("" to noneText) else emptyList()) + header.filter { it.isNotBlank() }.map { it to it }
    PickField(label, if (value.isEmpty()) (if (optional) noneText else "Pick a column") else value, options, onPick)
}

@Composable
private fun <T> PickField(label: String, valueText: String, options: List<Pair<T, String>>, onPick: (T) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        Surface(
            onClick = { open = true },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(valueText, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                AppIconView(AppIcon.ExpandMore, null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 420.dp)) {
            options.forEach { (v, text) ->
                DropdownMenuItem(text = { Text(text, maxLines = 2) }, onClick = { open = false; onPick(v) })
            }
        }
    }
}

@Composable
private fun BottomButton(text: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Button(
            onClick = onClick, enabled = enabled,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(Spacing.md).testTag(tag),
        ) { Text(text, maxLines = 1) }
    }
}

// ---- Match the names ----

/** The choices for a file category: your categories (both kinds, subcategories under them), Transfer to, Skip, or each row. */
private fun choiceOptions(categories: List<CategoryItem>, accounts: List<AccountWithBalance>, forEachRow: Boolean, kind: CategoryKind? = null): List<Pair<StatementChoice?, String>> {
    val live = categories.filter { !it.isArchived }
    val out = mutableListOf<Pair<StatementChoice?, String>>()
    if (forEachRow) out += null to "Pick for each row"
    for (k in listOfNotNull(kind).ifEmpty { CategoryKind.entries }) {
        live.filter { it.kind == k && !it.isSubcategory }.sortedBy { it.sortOrder }.forEach { top ->
            out += StatementChoice.Category(top.id) to (if (kind == null) "${top.name} (${k.label.lowercase()})" else top.name)
            live.filter { it.parentId == top.id }.sortedBy { it.sortOrder }.forEach { sub ->
                out += StatementChoice.Category(top.id, sub.id) to "    ${top.name} › ${sub.name}"
            }
        }
    }
    if (kind == null) {
        accounts.forEach { a -> out += StatementChoice.TransferTo(a.id) to "Transfer to ${a.name}" }
        out += StatementChoice.Skip to "Skip these rows"
    }
    return out
}

private fun choiceText(c: StatementChoice?, categories: List<CategoryItem>, accounts: List<AccountWithBalance>): String = when (c) {
    null -> "Pick for each row"
    StatementChoice.Skip -> "Skip these rows"
    is StatementChoice.TransferTo -> "Transfer to " + (accounts.firstOrNull { it.id == c.accountId }?.name ?: "an account")
    is StatementChoice.Category -> {
        val top = categories.firstOrNull { it.id == c.categoryId }?.name ?: "A category"
        c.subcategoryId?.let { id -> categories.firstOrNull { it.id == id }?.name }?.let { "$top › $it" } ?: top
    }
}

@Composable
private fun ValuesPage(viewModel: StatementViewModel, s: StatementState, accounts: List<AccountWithBalance>, categories: List<CategoryItem>) {
    val accountOptions = accounts.map { it.id to it.name }
    fun accountName(id: String?) = accounts.firstOrNull { it.id == id }?.name
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            item { SectionHeading(if (s.memory.layout.account.isNotEmpty()) "Which account is each bank?" else "Which account is this file?") }
            if (s.memory.layout.account.isNotEmpty()) {
                items(StatementRows.banks(s.lines), key = { "bank:$it" }) { bank ->
                    PickField(bank, accountName(s.memory.banks[StatementColumns.key(bank)]) ?: "Pick an account", accountOptions, { viewModel.setBank(bank, it) })
                }
            } else {
                item { PickField("One account for the whole file", accountName(s.memory.oneAccount) ?: "Pick an account", accountOptions, viewModel::setOneAccount) }
            }
            if (s.memory.layout.category.isNotEmpty()) {
                item { SectionHeading("What is each category?") }
                item { Hint("Your choices are remembered for files with these columns.") }
                items(StatementRows.categories(s.lines), key = { "cat:${it.first}" }) { (name, count) ->
                    PickField(
                        "$name · $count ${if (count == 1) "row" else "rows"}",
                        choiceText(s.memory.categories[StatementColumns.key(name)], categories, accounts),
                        choiceOptions(categories, accounts, forEachRow = true),
                        { viewModel.setCategory(name, it) },
                    )
                }
            }
        }
        if (s.source == StatementSource.Any && s.memory.name == null) {
            Surface(tonalElevation = 1.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { viewModel.setSaveAs(if (s.saveAs == null) s.fileName.substringBeforeLast('.').take(40) else null) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Save as a format", modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(checked = s.saveAs != null, onCheckedChange = null)
                    }
                    if (s.saveAs != null) {
                        OutlinedTextField(s.saveAs, { viewModel.setSaveAs(it.take(40)) }, label = { Text("Name, such as My payments file") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        BottomButton("Show the rows", enabled = viewModel.canFinishValues(s), tag = "statement-values-next", onClick = viewModel::valuesDone)
    }
}

// ---- The list ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListPage(viewModel: StatementViewModel, s: StatementState, accounts: List<AccountWithBalance>, categories: List<CategoryItem>) {
    val shown = s.rows.filter { !it.skipped }
    val months = shown.map { YearMonth.from(it.line.date) }.distinct()
    var month by rememberSaveable { mutableStateOf<String?>(null) }
    val visible = shown.filter { month == null || YearMonth.from(it.line.date).toString() == month }
    var editing by remember { mutableStateOf<Int?>(null) }
    var setMany by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        if (months.size > 1) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FilterChip(selected = month == null, onClick = { month = null }, label = { Text("All") })
                months.forEach { m -> FilterChip(selected = month == m.toString(), onClick = { month = m.toString() }, label = { Text(MONTH.format(m)) }) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            val already = visible.count { it.already }
            Text(
                "${visible.size} rows" + (if (already > 0) " · $already already in the app" else ""),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
            )
            val allOn = visible.filter { it.line.readable && !it.already }.all { it.line.index in s.ticked }
            TextButton(onClick = { viewModel.tickAll(visible.map { it.line.index }, !allOn) }) { Text(if (allOn) "Untick all" else "Tick all") }
        }
        if (s.skippedCount > 0) {
            Text(
                "${s.skippedCount} rows skipped (${s.skippedNames.joinToString(", ")})",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.md), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = Spacing.md)) }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.sm)) {
            var last: YearMonth? = null
            visible.forEach { r ->
                val m = YearMonth.from(r.line.date)
                if (m != last) {
                    last = m
                    item(key = "m:$m") { SectionHeading(MONTH.format(m)) }
                }
                item(key = r.line.index) {
                    StatementRowView(r, ticked = r.line.index in s.ticked, categories, accounts, onTick = { viewModel.toggle(r.line.index) }, onOpen = { editing = r.line.index })
                }
            }
        }
        Surface(tonalElevation = 3.dp) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (s.needCategory > 0) {
                    OutlinedButton(onClick = { setMany = true }, modifier = Modifier.fillMaxWidth().testTag("statement-set-category")) {
                        Text("Set category for ${s.needCategory} ticked ${if (s.needCategory == 1) "row" else "rows"}")
                    }
                }
                val (out, inn) = StatementRows.totals(s.tickedRows)
                val n = s.tickedRows.size
                Button(onClick = viewModel::add, enabled = s.canAdd, modifier = Modifier.fillMaxWidth().testTag("statement-add")) {
                    Text(
                        if (n == 0) "Tick rows to add"
                        else "Add $n ${if (n == 1) "entry" else "entries"} · ${Money.formatList(out)} out" + if (inn > 0) ", ${Money.formatList(inn)} in" else "",
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    editing?.let { i -> s.row(i)?.let { r -> RowSheet(r, categories, accounts, onClose = { editing = null }) { edit -> viewModel.editRow(i, edit); editing = null } } }
    if (setMany) SetManySheet(s, categories, onClose = { setMany = false }) { choice, kind -> viewModel.setCategoryForTicked(choice, kind); setMany = false }
}

@Composable
private fun StatementRowView(r: StatementRow, ticked: Boolean, categories: List<CategoryItem>, accounts: List<AccountWithBalance>, onTick: () -> Unit, onOpen: () -> Unit) {
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    val canTick = r.line.readable && !r.skipped
    Row(Modifier.fillMaxWidth().clickable(enabled = r.line.readable, onClick = onOpen).padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = ticked, onCheckedChange = if (canTick) ({ onTick() }) else null, enabled = canTick)
        Column(Modifier.weight(1f)) {
            Text(r.line.note.ifBlank { "No description" }, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (canTick) MaterialTheme.colorScheme.onSurface else grey)
            val detail = when {
                !r.line.readable -> "Can't read this row"
                r.already -> "Already in the app"
                r.choice == null -> "Pick a category"
                else -> choiceText(r.choice, categories, accounts) + (accounts.firstOrNull { it.id == r.accountId }?.let { " · ${it.name}" } ?: "")
            }
            Text(
                "${DAY_SHORT.format(r.line.date)} · $detail", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (r.line.readable && r.choice == null && !r.already) MaterialTheme.colorScheme.error else grey,
            )
        }
        Spacer(Modifier.width(Spacing.sm))
        r.line.paise?.let { p ->
            Text(
                (if (r.line.moneyIn) "+" else "") + Money.formatList(p),
                color = when {
                    r.choice is StatementChoice.TransferTo -> grey
                    r.line.moneyIn -> AppTheme.money.income
                    else -> AppTheme.money.expense
                },
                fontWeight = FontWeight.SemiBold, maxLines = 1,
            )
        }
    }
}

/** One row's own category, account and note. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RowSheet(r: StatementRow, categories: List<CategoryItem>, accounts: List<AccountWithBalance>, onClose: () -> Unit, onSave: (StatementRowEdit) -> Unit) {
    var choice by remember { mutableStateOf(r.choice?.takeIf { it != StatementChoice.Skip }) }
    var account by remember { mutableStateOf(r.accountId) }
    var note by remember { mutableStateOf(r.line.note) }
    val kind = if (r.line.moneyIn) CategoryKind.INCOME else CategoryKind.EXPENSE
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md).padding(bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(
                "${DAY.format(r.line.date)} · " + Money.formatList(r.line.paise ?: 0) + if (r.line.moneyIn) " in" else " out",
                style = MaterialTheme.typography.titleMedium,
            )
            val options = choiceOptions(categories, accounts, forEachRow = false, kind = kind) +
                accounts.filter { it.id != account }.map { StatementChoice.TransferTo(it.id) to "Transfer ${if (r.line.moneyIn) "from" else "to"} ${it.name}" }
            PickField("Category", choice?.let { choiceText(it, categories, accounts) } ?: "Pick a category", options, { choice = it })
            PickField("Account", accounts.firstOrNull { it.id == account }?.name ?: "Pick an account", accounts.map { it.id to it.name }, { account = it })
            OutlinedTextField(note, { note = it.take(StatementRows.NOTE_MAX) }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Button(
                onClick = { onSave(StatementRowEdit(choice = choice, accountId = account, note = note.takeIf { it != r.line.note })) },
                enabled = choice != null && account != null, modifier = Modifier.fillMaxWidth(),
            ) { Text("Done") }
        }
    }
}

/** "Set category" for many ticked rows: spending rows and money-in rows get their own kind. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetManySheet(s: StatementState, categories: List<CategoryItem>, onClose: () -> Unit, onSet: (StatementChoice, CategoryKind) -> Unit) {
    val waiting = s.tickedRows.filter { it.line.readable && it.choice == null }
    val outCount = waiting.count { !it.line.moneyIn }
    val inCount = waiting.count { it.line.moneyIn }
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md).padding(bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Set category", style = MaterialTheme.typography.titleMedium)
            if (outCount > 0) PickField("For $outCount money-out ${if (outCount == 1) "row" else "rows"}", "Pick a category", choiceOptions(categories, emptyList(), false, CategoryKind.EXPENSE).mapNotNull { (c, t) -> c?.let { it to t } }, { onSet(it, CategoryKind.EXPENSE) })
            if (inCount > 0) PickField("For $inCount money-in ${if (inCount == 1) "row" else "rows"}", "Pick a category", choiceOptions(categories, emptyList(), false, CategoryKind.INCOME).mapNotNull { (c, t) -> c?.let { it to t } }, { onSet(it, CategoryKind.INCOME) })
            HorizontalDivider()
            Hint("Only the ticked rows that still need a category change.")
        }
    }
}

@Composable
private fun DonePage(s: StatementState, onUndo: () -> Unit, onOpenEntries: () -> Unit, onAnother: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        AppCard {
            Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (s.undone) "Moved the ${s.added.size} entries to Trash." else "Added ${s.added.size} ${if (s.added.size == 1) "entry" else "entries"} from the statement.",
                    modifier = Modifier.weight(1f).testTag("statement-done"),
                )
                if (!s.undone) TextButton(onClick = onUndo, modifier = Modifier.testTag("statement-undo")) { Text("Undo") }
            }
        }
        if (!s.undone) Button(onClick = onOpenEntries, modifier = Modifier.fillMaxWidth()) { Text("See them in Entries") }
        OutlinedButton(onClick = onAnother, modifier = Modifier.fillMaxWidth()) { Text("Add from another file") }
    }
}

private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val DAY_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy")
