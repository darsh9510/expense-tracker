package com.darsh.expensetracker.feature.transactions.domain

import java.time.LocalDate

/** One payment read from a statement (spec 16.1), before it is matched to the app. */
data class StatementLine(
    /** Its place in the file, which stays its id on the list. */
    val index: Int,
    val date: LocalDate,
    /** Null when the amount couldn't be read: shown greyed, "Can't read this row". */
    val paise: Long?,
    val moneyIn: Boolean,
    val description: String,
    val extra: String,
    /** The Account column's value, or empty. */
    val bank: String,
    /** The Category column's value, or empty. */
    val category: String,
) {
    val readable: Boolean get() = paise != null && paise > 0
    /** "ORACLE G · lunc", or the one that is there. */
    val note: String get() = listOf(description, extra).filter { it.isNotBlank() }.joinToString(" · ")
}

/** What a file category (or one row) becomes (spec 16.1). */
sealed interface StatementChoice {
    data class Category(val categoryId: String, val subcategoryId: String? = null) : StatementChoice
    data class TransferTo(val accountId: String) : StatementChoice
    data object Skip : StatementChoice
}

/** The choices remembered for one set of column names (spec 16.1, setting `statement_layouts`). */
data class StatementMemory(
    val layout: StatementLayout,
    /** Set when the user saved these choices as their own format (spec 16.3), such as "My payments file". */
    val name: String? = null,
    /** Account column value (by [StatementColumns.key]) to account id. */
    val banks: Map<String, String> = emptyMap(),
    /** The account for the whole file, when there is no Account column. */
    val oneAccount: String? = null,
    /** Category column value (by [StatementColumns.key]) to a choice. */
    val categories: Map<String, StatementChoice> = emptyMap(),
)

/** A row as it will be added: account, kind and category resolved. */
data class StatementRow(
    val line: StatementLine,
    val accountId: String?,
    val choice: StatementChoice?,
    /** Already in the app: starts unticked (spec 16.1). */
    val already: Boolean = false,
) {
    val skipped: Boolean get() = choice == StatementChoice.Skip
    /** Ready to tick and add: readable, with an account and a choice. */
    val ready: Boolean get() = line.readable && accountId != null && choice != null && choice != StatementChoice.Skip
}

/** An entry already in the app, as one side of the money: out of or into [accountId]. */
data class StatementExisting(
    val id: String,
    val date: LocalDate,
    val paise: Long,
    val accountId: String,
    val moneyIn: Boolean,
    val note: String,
)

object StatementRows {
    /**
     * Reads the payments from [t] with [layout]. Rows without a date or without any amount, and opening or
     * closing balance lines, are left out: they aren't payments.
     */
    fun lines(t: StatementTable, layout: StatementLayout): List<StatementLine> {
        fun col(name: String): Int? = name.takeIf { it.isNotEmpty() }?.let { n -> t.header.indexOf(n).takeIf { it >= 0 } }
        val dateCol = col(layout.date) ?: return emptyList()
        val monthFirst = StatementColumns.monthFirst(t.rows.map { t.cell(it, dateCol) })
        val inValues = layout.inValues.map(StatementColumns::key).toSet()
        val out = mutableListOf<StatementLine>()
        t.rows.forEachIndexed { i, r ->
            val date = StatementColumns.date(t.cell(r, dateCol), monthFirst) ?: return@forEachIndexed
            val description = t.cell(r, col(layout.description))
            val k = StatementColumns.key(description)
            if (k.startsWith("openingbalance") || k.startsWith("closingbalance") || k.startsWith("balancebroughtforward") || k == "total") return@forEachIndexed
            var paise: Long? = null
            var moneyIn = false
            when (layout.way) {
                AmountWay.DEBIT_CREDIT -> {
                    val dText = t.cell(r, col(layout.debit))
                    val cText = t.cell(r, col(layout.credit))
                    val d = StatementColumns.amount(dText)?.takeIf { it.paise > 0 }
                    val c = StatementColumns.amount(cText)?.takeIf { it.paise > 0 }
                    if (dText.isBlank() && cText.isBlank()) return@forEachIndexed
                    when {
                        d != null && c == null -> paise = d.paise
                        c != null && d == null -> { paise = c.paise; moneyIn = true }
                        // Both filled, or neither readable: can't tell.
                        else -> paise = null
                    }
                    // A zero in both columns is no payment at all.
                    if (paise == null && d == null && c == null &&
                        listOf(dText, cText).all { it.isBlank() || StatementColumns.amount(it)?.paise == 0L }) return@forEachIndexed
                }
                AmountWay.SIGNED -> {
                    val text = t.cell(r, col(layout.amount))
                    if (text.isBlank()) return@forEachIndexed
                    val a = StatementColumns.amount(text)
                    paise = a?.paise
                    moneyIn = a != null && a.sign > 0
                }
                AmountWay.WITH_FLAG -> {
                    val text = t.cell(r, col(layout.amount))
                    if (text.isBlank()) return@forEachIndexed
                    val a = StatementColumns.amount(text)
                    paise = a?.paise
                    moneyIn = StatementColumns.key(t.cell(r, col(layout.flag))) in inValues
                }
            }
            out += StatementLine(
                index = i, date = date, paise = paise, moneyIn = moneyIn, description = description,
                extra = t.cell(r, col(layout.extra)), bank = t.cell(r, col(layout.account)), category = t.cell(r, col(layout.category)),
            )
        }
        return out
    }

    /** The different bank names in [lines], as written, first seen first. */
    fun banks(lines: List<StatementLine>): List<String> = lines.map { it.bank }.filter { it.isNotBlank() }.distinctBy(StatementColumns::key)

    /** The different category names in [lines], with how many rows each has, most first. */
    fun categories(lines: List<StatementLine>): List<Pair<String, Int>> =
        lines.filter { it.category.isNotBlank() }.groupBy { StatementColumns.key(it.category) }
            .map { (_, rows) -> rows.first().category to rows.size }.sortedByDescending { it.second }

    /**
     * File category names that are the same as one of the user's categories (case and spaces ignored) are matched
     * for them. [categories] is (id, name, isIncome) of top-level and subcategories that aren't archived.
     */
    fun autoMatch(names: List<String>, categories: List<Pair<String, String>>): Map<String, StatementChoice> {
        val byKey = categories.groupBy({ StatementColumns.key(it.second) }, { it.first })
        return names.mapNotNull { n -> byKey[StatementColumns.key(n)]?.singleOrNull()?.let { StatementColumns.key(n) to StatementChoice.Category(it) } }.toMap()
    }

    /**
     * Each line with its account and choice from [memory]. A category choice of the wrong kind for the row's
     * direction ([isIncomeCategory]) is dropped, so the row asks for a category. Transfer to the row's own
     * account is dropped too.
     */
    fun resolve(lines: List<StatementLine>, memory: StatementMemory, isIncomeCategory: (String) -> Boolean?): List<StatementRow> =
        lines.map { l ->
            val account = if (memory.layout.account.isNotEmpty()) memory.banks[StatementColumns.key(l.bank)] else memory.oneAccount
            val choice = memory.categories[StatementColumns.key(l.category)]?.let { c ->
                when (c) {
                    is StatementChoice.Category -> c.takeIf { isIncomeCategory(c.categoryId) == l.moneyIn }
                    is StatementChoice.TransferTo -> c.takeIf { it.accountId != account }
                    StatementChoice.Skip -> c
                }
            }
            StatementRow(l, account, choice)
        }

    /**
     * Marks the rows that are already in the app (spec 16.1): same date, amount, account and direction. Each
     * entry matches one row only. A row prefers the entry whose note starts with its description (or the other way). Rows are taken in file order.
     */
    fun markAlready(rows: List<StatementRow>, existing: List<StatementExisting>): List<StatementRow> {
        data class K(val date: LocalDate, val paise: Long, val account: String, val moneyIn: Boolean)
        val pool = existing.groupBy { K(it.date, it.paise, it.accountId, it.moneyIn) }.mapValues { it.value.toMutableList() }
        val taken = BooleanArray(rows.size)
        fun keyOf(r: StatementRow) = if (r.line.paise == null || r.accountId == null) null else K(r.line.date, r.line.paise, r.accountId, r.line.moneyIn)
        // First the rows with a note match, then the rest.
        rows.forEachIndexed { i, r ->
            val list = keyOf(r)?.let(pool::get) ?: return@forEachIndexed
            val desc = StatementColumns.key(r.line.description)
            if (desc.isEmpty()) return@forEachIndexed
            val hit = list.indexOfFirst { e -> StatementColumns.key(e.note).let { it.isNotEmpty() && (it.startsWith(desc) || desc.startsWith(it)) } }
            if (hit >= 0) { list.removeAt(hit); taken[i] = true }
        }
        rows.forEachIndexed { i, r ->
            if (taken[i]) return@forEachIndexed
            val list = keyOf(r)?.let(pool::get) ?: return@forEachIndexed
            if (list.isNotEmpty()) { list.removeAt(0); taken[i] = true }
        }
        return rows.mapIndexed { i, r -> r.copy(already = taken[i]) }
    }

    /** The entry form for a ready row, or null. Money out is an expense, money in is income, or a transfer. */
    fun form(r: StatementRow): EntryForm? {
        if (!r.ready) return null
        val amount = StatementColumns.amountText(r.line.paise!!)
        val date = r.line.date.toString()
        val note = r.line.note.take(NOTE_MAX)
        return when (val c = r.choice) {
            is StatementChoice.Category -> EntryForm(
                type = if (r.line.moneyIn) EntryType.INCOME else EntryType.EXPENSE, amountText = amount,
                categoryId = c.categoryId, subcategoryId = c.subcategoryId, accountId = r.accountId, date = date, note = note,
            )
            // Money out of the row's account into the chosen one; money in comes from the chosen one.
            is StatementChoice.TransferTo -> EntryForm(
                type = EntryType.TRANSFER, amountText = amount,
                accountId = if (r.line.moneyIn) c.accountId else r.accountId,
                toAccountId = if (r.line.moneyIn) r.accountId else c.accountId, date = date, note = note,
            )
            else -> null
        }
    }

    const val NOTE_MAX = 200

    /** "Add 42 entries · ₹12,345 out, ₹2,100 in" totals: (out, in) in paise of the ticked rows. */
    fun totals(rows: List<StatementRow>): Pair<Long, Long> =
        rows.filter { it.ready && it.choice is StatementChoice.Category }.partition { !it.line.moneyIn }
            .let { (o, i) -> o.sumOf { it.line.paise!! } to i.sumOf { it.line.paise!! } }

    // ---- Remembering (setting `statement_layouts`) ----

    /** The key a file's memory is kept under: its column names, sorted. */
    fun memoryKey(header: List<String>): String = header.map(StatementColumns::key).filter { it.isNotEmpty() }.sorted().joinToString(",")

    /** The key a bank's account is kept under (spec 16.3). */
    fun bankKey(bank: StatementBank) = "bank:${bank.name}"

    /** The user's own saved formats (spec 16.3): (key, name), by name. */
    fun formats(all: Map<String, StatementMemory>): List<Pair<String, String>> =
        all.mapNotNull { (k, m) -> m.name?.takeIf { it.isNotBlank() && !k.startsWith("bank:") }?.let { k to it } }.sortedBy { it.second.lowercase() }

    fun decode(text: String): Map<String, StatementMemory> {
        if (text.isBlank()) return emptyMap()
        val root = runCatching { Json.parse(text) as? Map<*, *> }.getOrNull() ?: return emptyMap()
        return root.mapNotNull { (k, v) -> (v as? Map<*, *>)?.let { memory(it) }?.let { k.toString() to it } }.toMap()
    }

    fun encode(all: Map<String, StatementMemory>): String = Json.write(all.mapValues { (_, m) -> plain(m) })

    private fun plain(m: StatementMemory): Map<String, Any?> = linkedMapOf(
        "date" to m.layout.date, "way" to m.layout.way.name, "amount" to m.layout.amount, "debit" to m.layout.debit,
        "credit" to m.layout.credit, "flag" to m.layout.flag, "in" to m.layout.inValues.toList(),
        "description" to m.layout.description, "extra" to m.layout.extra, "account" to m.layout.account, "category" to m.layout.category,
        "banks" to m.banks, "one" to m.oneAccount, "name" to m.name,
        "categories" to m.categories.mapValues { (_, c) ->
            when (c) {
                is StatementChoice.Category -> if (c.subcategoryId == null) "cat:${c.categoryId}" else "cat:${c.categoryId}/${c.subcategoryId}"
                is StatementChoice.TransferTo -> "to:${c.accountId}"
                StatementChoice.Skip -> "skip"
            }
        },
    )

    private fun memory(o: Map<*, *>): StatementMemory? {
        fun s(k: String) = (o[k] as? String).orEmpty()
        val way = AmountWay.entries.firstOrNull { it.name == s("way") } ?: return null
        val layout = StatementLayout(
            date = s("date"), way = way, amount = s("amount"), debit = s("debit"), credit = s("credit"), flag = s("flag"),
            inValues = (o["in"] as? List<*>)?.map { it.toString() }?.toSet().orEmpty(),
            description = s("description"), extra = s("extra"), account = s("account"), category = s("category"),
        )
        val banks = (o["banks"] as? Map<*, *>)?.mapNotNull { (k, v) -> (v as? String)?.let { k.toString() to it } }?.toMap().orEmpty()
        val cats = (o["categories"] as? Map<*, *>)?.mapNotNull { (k, v) ->
            val t = v as? String ?: return@mapNotNull null
            val c: StatementChoice? = when {
                t == "skip" -> StatementChoice.Skip
                t.startsWith("to:") -> StatementChoice.TransferTo(t.removePrefix("to:"))
                t.startsWith("cat:") -> t.removePrefix("cat:").split('/').let { StatementChoice.Category(it[0], it.getOrNull(1)) }
                else -> null
            }
            c?.let { k.toString() to it }
        }?.toMap().orEmpty()
        return StatementMemory(layout, o["name"] as? String, banks, o["one"] as? String, cats)
    }
}
