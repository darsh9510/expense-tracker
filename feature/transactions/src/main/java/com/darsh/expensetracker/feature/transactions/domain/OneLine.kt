package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.AmountSum
import java.math.BigDecimal

/**
 * Type one line to add (spec 15.2): "120 chai cash" -> ₹120, the Chai category, the Cash account. Only your own
 * words are matched against your own category, subcategory and account names; nothing is guessed from past entries.
 */
object OneLine {
    /** What the line says. Null parts were not in it, so the form keeps what it had. */
    data class Read(
        val amountText: String?,
        val income: Boolean,
        /** The category matched, or for a subcategory its parent. */
        val categoryId: String?,
        val subcategoryId: String?,
        val accountId: String?,
        val note: String,
    )

    private val INCOME_WORDS = setOf("received", "got", "income")
    private val ACCOUNT_LEAD = setOf("in", "from")

    /** Lower case with spaces, dots and dashes taken out: "S.B.I" and "sbi" are the same. */
    fun key(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    /**
     * "1,250" -> "1250", "99.50" -> "99.50", "1.5k" -> "1500", "120+45" stays a sum (spec 12.8). Null when the
     * word isn't an amount.
     */
    fun amountOf(word: String): String? {
        val w = word.removePrefix("₹").removePrefix("+").replace(",", "")
        if (w.isEmpty()) return null
        val k = w.endsWith("k") || w.endsWith("K")
        val body = if (k) w.dropLast(1) else w
        if (k) {
            val n = body.toBigDecimalOrNull() ?: return null
            return n.multiply(BigDecimal(1000)).stripTrailingZeros().toPlainString()
        }
        if (body.all { it.isDigit() || it == '.' } && body.count { it == '.' } <= 1 && body.any { it.isDigit() }) return body
        return if (AmountSum.isSum(body) && AmountSum.paise(body) != null) body else null
    }

    fun read(line: String, categories: List<CategoryItem>, accounts: List<Pair<String, String>>): Read {
        val words = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val income = line.trimStart().startsWith("+") || words.any { it.lowercase() in INCOME_WORDS }
        val kind = if (income) CategoryKind.INCOME else CategoryKind.EXPENSE
        val live = categories.filter { !it.isArchived && it.kind == kind }
        val byKey = live.groupBy { key(it.name) }
        val accountByKey = accounts.associateBy({ key(it.second) }, { it.first })

        var amount: String? = null
        var category: CategoryItem? = null
        var account: String? = null
        val rest = mutableListOf<String>()

        // Names of two or three words ("credit card", "eating out") are tried before single words.
        var i = 0
        while (i < words.size) {
            val w = words[i]
            if (amount == null) amountOf(w)?.let { amount = it; i++; continue }
            if (w.lowercase() in INCOME_WORDS) { i++; continue }
            val afterLead = i > 0 && words[i - 1].lowercase() in ACCOUNT_LEAD
            var used = 0
            for (n in minOf(3, words.size - i) downTo 1) {
                val k = key(words.subList(i, i + n).joinToString(""))
                if (k.isEmpty()) continue
                val acc = accountByKey[k]
                val cat = byKey[k]?.firstOrNull()
                // A word that names both is the category, unless "in" or "from" comes before it.
                if (acc != null && account == null && (afterLead || cat == null || category != null)) { account = acc; used = n; break }
                if (cat != null && category == null) { category = cat; used = n; break }
                if (acc != null && account == null) { account = acc; used = n; break }
            }
            if (used > 0) {
                if (afterLead && rest.isNotEmpty() && rest.last().lowercase() in ACCOUNT_LEAD) rest.removeAt(rest.size - 1)
                i += used
            } else { rest += w; i++ }
        }
        val c = category
        val parent = c?.parentId
        return Read(
            amountText = amount,
            income = income,
            categoryId = if (parent != null) parent else c?.id,
            subcategoryId = if (parent != null) c.id else null,
            accountId = account,
            note = rest.joinToString(" "),
        )
    }

    /** The form after the line: only what the line names changes. */
    fun apply(form: EntryForm, r: Read): EntryForm {
        var f = form
        val type = if (r.income) EntryType.INCOME else EntryType.EXPENSE
        if (f.type != type && (f.type == EntryType.EXPENSE || f.type == EntryType.INCOME)) f = f.withType(type)
        r.amountText?.let { f = f.copy(amountText = it) }
        r.categoryId?.let { f = f.withCategory(it).copy(subcategoryId = r.subcategoryId) }
        r.accountId?.let { f = f.copy(accountId = it) }
        return f.copy(note = r.note)
    }
}
