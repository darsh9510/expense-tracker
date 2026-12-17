package com.darsh.expensetracker.feature.transactions.domain

/**
 * The banks whose statement files the app knows (spec 16.3). Each lists the column names (by
 * [StatementColumns.key]) that its statement layouts have; a file is that bank's when its columns include
 * all of one layout's names. The columns themselves are then found by [StatementColumns.guess].
 * Looked up on 17 December 2026 from published samples and open-source statement readers.
 */
enum class StatementBank(val label: String, val short: String, private val layouts: List<Set<String>>) {
    HDFC(
        "HDFC Bank", "HDFC",
        listOf(
            setOf("date", "narration", "withdrawalamt", "depositamt"), // net banking XLS
            setOf("date", "narration", "debitamount", "creditamount"), // "Delimited" text
        ),
    ),
    SBI(
        "State Bank of India", "SBI",
        listOf(
            setOf("date", "details", "debit", "credit"), // YONO / OnlineSBI Excel (password protected)
            setOf("txndate", "description", "debit", "credit"), // older OnlineSBI XLS (text inside)
        ),
    ),
    PNB(
        "Punjab National Bank", "PNB",
        listOf(
            setOf("txndate", "description", "dramount", "cramount"),
            setOf("txndate", "description", "withdrawal", "deposit"),
            setOf("transactiondate", "narration", "withdrawal", "deposit"),
        ),
    ),
    ICICI(
        "ICICI Bank", "ICICI",
        listOf(
            setOf("transactiondate", "transactionremarks", "withdrawalamountinr", "depositamountinr"), // net banking XLS
            setOf("date", "particulars", "withdrawals", "deposits"), // iMobile CSV
        ),
    );

    /** Whether a file with these column names is one of this bank's statements. */
    fun matches(header: List<String>): Boolean {
        val keys = header.map(StatementColumns::key).toSet()
        return layouts.any { keys.containsAll(it) }
    }

    /** The layout for this bank's file: its columns, one account for the whole file. Null when it doesn't match. */
    fun layout(t: StatementTable): StatementLayout? =
        if (!matches(t.header)) null
        else StatementColumns.guess(t).copy(account = "", category = "").takeIf { it.complete }
}
