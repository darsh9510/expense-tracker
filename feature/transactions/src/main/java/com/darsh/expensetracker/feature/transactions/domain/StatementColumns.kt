package com.darsh.expensetracker.feature.transactions.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/** How a file shows which way money went (spec 16.1). */
enum class AmountWay {
    /** A Withdrawal/Debit column and a Deposit/Credit column. */
    DEBIT_CREDIT,
    /** One Amount column: a minus sign, or "Dr"/"Cr" after the number. */
    SIGNED,
    /** One Amount column, and another column that says which way ([StatementLayout.inValues] mean money in). */
    WITH_FLAG,
}

/**
 * Which column is which, by column name, so it can be remembered for files with the same columns.
 * Empty names mean "none".
 */
data class StatementLayout(
    val date: String = "",
    val way: AmountWay = AmountWay.SIGNED,
    val amount: String = "",
    val debit: String = "",
    val credit: String = "",
    val flag: String = "",
    /** Values of [flag] that mean money came in, compared by [StatementColumns.key]. */
    val inValues: Set<String> = emptySet(),
    val description: String = "",
    /** A second column added to the note after " · ", such as a short remark. */
    val extra: String = "",
    /** A column naming the bank or account. Empty means one account for the whole file. */
    val account: String = "",
    val category: String = "",
) {
    /** The page can go on: a date, and the amount columns for the chosen way. */
    val complete: Boolean get() = date.isNotEmpty() && when (way) {
        AmountWay.DEBIT_CREDIT -> debit.isNotEmpty() && credit.isNotEmpty()
        AmountWay.SIGNED -> amount.isNotEmpty()
        AmountWay.WITH_FLAG -> amount.isNotEmpty() && flag.isNotEmpty() && inValues.isNotEmpty()
    }
}

object StatementColumns {
    /** Lower case letters and digits only: "Txn Date" -> "txndate", "in_" -> "in". */
    fun key(s: String): String = s.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    val DATE_NAMES = setOf("date", "txndate", "transactiondate", "trandate", "postingdate", "valuedate", "valuedt", "txndt", "d")
    private val DATE_ORDER = listOf("txndate", "transactiondate", "trandate", "date", "postingdate", "d", "txndt", "valuedate", "valuedt")
    private val DEBIT = listOf("withdrawalamt", "withdrawalamountinr", "withdrawalamount", "dramount", "withdrawal", "withdrawals", "debit", "debitamount", "debitamt", "dr", "amountdebited", "paidout", "moneyout")
    private val CREDIT = listOf("depositamt", "depositamountinr", "depositamount", "cramount", "deposit", "deposits", "credit", "creditamount", "creditamt", "cr", "amountcredited", "paidin", "moneyin")
    private val AMOUNT = listOf("amount", "amountinr", "amountrs", "txnamount", "transactionamount", "amt", "inr", "a")
    private val FLAG = listOf("in", "drcr", "crdr", "type", "txntype", "transactiontype", "debitcredit", "direction")
    private val DESCRIPTION = listOf("narration", "description", "particulars", "remarks", "details", "transactiondetails", "transactionremarks", "name", "payee", "merchant", "n")
    private val EXTRA = listOf("h", "note", "notes", "remark", "comment")
    private val ACCOUNT = listOf("b", "bank", "account", "accountname", "bankname")
    private val CATEGORY = listOf("c", "category", "categoryname")
    private val IN_WORDS = setOf("1", "true", "yes", "cr", "credit", "in", "deposit", "received", "income", "c")

    fun isAmountName(k: String) = k in AMOUNT || k in DEBIT || k in CREDIT

    /** A first guess at the layout from the column names and the first rows (spec 16.1). */
    fun guess(t: StatementTable): StatementLayout {
        val keys = t.header.map(::key)
        fun first(names: List<String>, except: Set<String> = emptySet()): String {
            for (n in names) {
                val i = keys.indexOf(n)
                if (i >= 0 && t.header[i] !in except) return t.header[i]
            }
            return ""
        }
        val date = first(DATE_ORDER).ifEmpty { t.header.firstOrNull { key(it).contains("date") }.orEmpty() }
        val debit = first(DEBIT)
        val credit = first(CREDIT)
        val amount = first(AMOUNT)
        val flag = first(FLAG, setOf(date, amount))
        val way = when {
            debit.isNotEmpty() && credit.isNotEmpty() -> AmountWay.DEBIT_CREDIT
            amount.isNotEmpty() && flag.isNotEmpty() -> AmountWay.WITH_FLAG
            else -> AmountWay.SIGNED
        }
        val description = first(DESCRIPTION)
        return StatementLayout(
            date = date, way = way, amount = amount, debit = debit, credit = credit,
            flag = if (way == AmountWay.WITH_FLAG) flag else "",
            inValues = if (way == AmountWay.WITH_FLAG) flagValues(t, flag).filter { key(it) in IN_WORDS }.map(::key).toSet() else emptySet(),
            description = description,
            extra = first(EXTRA, setOf(description)),
            account = first(ACCOUNT),
            category = first(CATEGORY),
        )
    }

    /** The different values in a column, as written, in the order first seen (for the "means money in" ticks). */
    fun flagValues(t: StatementTable, column: String, max: Int = 12): List<String> {
        val i = t.header.indexOf(column).takeIf { it >= 0 } ?: return emptyList()
        return t.rows.map { t.cell(it, i) }.distinctBy(::key).take(max)
    }

    // ---- Dates ----

    private fun fmt(p: String): DateTimeFormatter =
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(p).toFormatter(Locale.ENGLISH)

    private val DAY_FIRST = listOf("d/M/uuuu", "d-M-uuuu", "d.M.uuuu", "d/M/uu", "d-M-uu", "d.M.uu", "d MMM uuuu", "d-MMM-uuuu", "d MMM uu", "d-MMM-uu", "d/MMM/uuuu", "d MMMM uuuu", "d-MMMM-uuuu", "d/MMM/uu").map(::fmt)
    private val MONTH_FIRST = listOf("M/d/uuuu", "M-d-uuuu", "M/d/uu", "MMM d, uuuu", "MMM d uuuu").map(::fmt)
    private val ISO = fmt("uuuu-M-d")
    private val ISO_SLASH = fmt("uuuu/M/d")

    /**
     * One date cell. Any time after the date is ignored. Day comes before month (Indian style), unless
     * [monthFirst]. A plain number from Excel (days since 30 Dec 1899) works too.
     */
    fun date(text: String, monthFirst: Boolean = false): LocalDate? {
        val s = text.trim().substringBefore('T').let { cut ->
            // "07/12/2026 10:15:00" or "2026-12-07 10:15": keep the date part.
            Regex("^(.*?\\d)(\\s+\\d{1,2}:\\d{2}.*)$").find(cut)?.groupValues?.get(1) ?: cut
        }.trim()
        if (s.isEmpty()) return null
        s.toDoubleOrNull()?.let { n ->
            return if (n in 20000.0..80000.0) LocalDate.of(1899, 12, 30).plusDays(n.toLong()) else null
        }
        for (f in listOf(ISO, ISO_SLASH) + if (monthFirst) MONTH_FIRST + DAY_FIRST else DAY_FIRST) {
            runCatching { return LocalDate.parse(s, f) }
        }
        return null
    }

    /**
     * Whether a file's dates are month first: only when day first fails for some date and month first
     * reads every one (spec 16.1: the reading where every date makes sense).
     */
    fun monthFirst(dates: List<String>): Boolean {
        val filled = dates.filter { it.isNotBlank() }
        if (filled.all { date(it) != null }) return false
        return filled.all { date(it, monthFirst = true) != null }
    }

    // ---- Amounts ----

    /** An amount read from the text: paise (never negative) and whether the text said it was money out or in. */
    data class Amount(val paise: Long, val sign: Int)

    /**
     * "3,054.95", "₹1,00,000", "Rs. 20", "450 Dr", "-60", "(60.00)" -> paise and a sign (-1 out, +1 in, 0 not said).
     * Read through BigDecimal from the text, so it is exact. Null when it isn't an amount.
     */
    fun amount(text: String): Amount? {
        var s = text.trim().replace("\u00A0", " ")
        if (s.isEmpty()) return null
        var sign = 0
        val lower = s.lowercase(Locale.ROOT)
        when {
            lower.endsWith("dr") || lower.endsWith("dr.") -> { sign = -1; s = s.dropLastWhile { it == '.' }.dropLast(2) }
            lower.endsWith("cr") || lower.endsWith("cr.") -> { sign = 1; s = s.dropLastWhile { it == '.' }.dropLast(2) }
        }
        s = s.trim()
        if (s.startsWith("(") && s.endsWith(")")) { sign = -1; s = s.drop(1).dropLast(1) }
        s = s.replace("₹", "").replace(Regex("(?i)^(inr|rs\\.?)"), "").replace(",", "").replace(" ", "")
        if (s.startsWith("-")) { sign = -1; s = s.drop(1) } else if (s.startsWith("+")) { sign = 1; s = s.drop(1) }
        if (!Regex("^\\d+(\\.\\d+)?([eE][+-]?\\d+)?$|^\\.\\d+$").matches(s)) return null
        val paise = runCatching { BigDecimal(s).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact() }.getOrNull() ?: return null
        return Amount(paise, sign)
    }

    /** Paise as plain amount text for the entry form: 305495 -> "3054.95", 18000 -> "180". */
    fun amountText(paise: Long): String =
        if (paise % 100 == 0L) (paise / 100).toString() else "%d.%02d".format(paise / 100, paise % 100)
}
