package com.darsh.expensetracker.feature.transactions.domain

/**
 * Changing many entries at once (spec 13.8): which entries a change can apply to, and the line that says
 * what happened. Plain rules, so they can be tested without a phone.
 */
object BulkEdit {
    /** What kind of entry this is, for "left as they were" lines. */
    enum class Kind(val one: String, val many: String) {
        EXPENSE("expense", "expenses"),
        INCOME("income entry", "income entries"),
        REFUND("refund", "refunds"),
        TRANSFER("transfer", "transfers"),
        DEBT("loan or settle up", "loans and settle ups"),
        FIX("balance fix", "balance fixes"),
        PAID_BY_OTHER("bill someone else paid", "bills someone else paid"),
    }

    fun kindOf(type: String, paidByOther: Boolean): Kind = when {
        type == "EXPENSE" && paidByOther -> Kind.PAID_BY_OTHER
        type == "EXPENSE" -> Kind.EXPENSE
        type == "INCOME" -> Kind.INCOME
        type == "REFUND" -> Kind.REFUND
        type == "TRANSFER" -> Kind.TRANSFER
        type == "DEBT" -> Kind.DEBT
        else -> Kind.FIX
    }

    /**
     * A category applies to entries of its own kind: an expense category to expenses (a bill someone else paid
     * is still an expense), an income category to income. Refunds follow their expense; transfers have none.
     */
    fun canSetCategory(type: String, categoryKind: String): Boolean =
        (type == "EXPENSE" && categoryKind == "EXPENSE") || (type == "INCOME" && categoryKind == "INCOME")

    /** An account applies to expenses, income and refunds; never transfers, loans, fixes or bills someone else paid. */
    fun canSetAccount(type: String, paidByOther: Boolean): Boolean =
        type in setOf("EXPENSE", "INCOME", "REFUND") && !paidByOther

    /**
     * "Changed 5. 2 transfers left as they were." With nothing skipped, just "Changed 5.". [skipped] lists
     * each entry that was left alone, by kind.
     */
    fun line(changed: Int, skipped: List<Kind>): String {
        val first = "Changed $changed."
        if (skipped.isEmpty()) return first
        val parts = skipped.groupingBy { it }.eachCount().entries.sortedBy { it.key.ordinal }
            .map { (k, n) -> "$n ${if (n == 1) k.one else k.many}" }
        val joined = if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        return "$first $joined left as ${if (skipped.size == 1) "it was" else "they were"}."
    }

    /** "Move 7 entries to Trash?" */
    fun trashQuestion(n: Int): String = if (n == 1) "Move 1 entry to Trash?" else "Move $n entries to Trash?"

    /** "3 chosen" */
    fun chosen(n: Int): String = "$n chosen"
}
