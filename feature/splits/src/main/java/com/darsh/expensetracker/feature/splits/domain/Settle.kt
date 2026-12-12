package com.darsh.expensetracker.feature.splits.domain

import com.darsh.expensetracker.core.common.Money

/** Which way money moved, as stored in `transactions.direction`: IN to you, OUT from you. */
enum class DebtDirection { IN, OUT }

/**
 * Money between you and a person, as typed: a settle up (spec 3.8) or a loan (spec 3.6).
 * Settle up: IN they paid you, OUT you paid them. Loan: OUT you lent, IN you borrowed.
 * [personId] is empty until someone is picked.
 */
data class SettleForm(
    val personId: String,
    val direction: DebtDirection,
    val amountText: String,
    val accountId: String?,
    val date: String,
    val note: String = "",
    val kind: LedgerKind = LedgerKind.SETTLEMENT,
    /** The event it belongs to (spec 3.5): cash lent during the trip, or settling the trip. */
    val eventId: String? = null,
) {
    val isLoan: Boolean get() = kind == LedgerKind.LOAN
}

/** The settle up rules (spec 3.8). Settle ups are never spending or income. */
object Settle {

    /** A new settle up: the direction follows the balance and the amount starts at all of it. */
    fun start(personId: String, balancePaise: Long, date: String, accountId: String?) = SettleForm(
        personId = personId,
        direction = if (balancePaise < 0) DebtDirection.OUT else DebtDirection.IN,
        amountText = if (balancePaise == 0L) "" else amountText(kotlin.math.abs(balancePaise)),
        accountId = accountId,
        date = date,
    )

    /** A new loan (spec 3.6): lend or borrow, amount to type. */
    fun startLoan(personId: String?, lend: Boolean, date: String, accountId: String?) = SettleForm(
        personId = personId.orEmpty(), direction = if (lend) DebtDirection.OUT else DebtDirection.IN, amountText = "",
        accountId = accountId, date = date, kind = LedgerKind.LOAN,
    )

    /**
     * The ledger line's amount. Money in from them (they paid you back, or you borrowed) lowers what they owe you;
     * money out to them (you paid them back, or you lent) raises it. Loans and settle ups follow the same rule.
     */
    fun ledgerPaise(direction: DebtDirection, amountPaise: Long): Long = if (direction == DebtDirection.IN) -amountPaise else amountPaise

    /** Why it can't be saved yet, or null. */
    fun error(form: SettleForm): String? {
        val paise = com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText)
        return when {
            form.personId.isBlank() -> "Pick who it's with."
            form.amountText.isBlank() -> "Enter an amount."
            paise == null -> "That amount doesn't look right."
            paise <= 0 -> "The amount must be more than ₹0."
            form.accountId == null -> if (form.direction == DebtDirection.IN) "Pick the account the money came into." else "Pick the account the money left."
            else -> null
        }
    }

    /** The balance after this payment, from [balancePaise] (this payment not counted yet). */
    fun after(balancePaise: Long, form: SettleForm): Long =
        balancePaise + ledgerPaise(form.direction, com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText) ?: 0)

    /**
     * Paying more than is owed is allowed, after a warning (spec 3.8):
     * "You will then owe Rahul ₹200" or "Rahul will then owe you ₹200".
     */
    fun overpayWarning(name: String, balancePaise: Long, form: SettleForm): String? {
        if (form.isLoan) return null
        val after = after(balancePaise, form)
        if (after == 0L || (balancePaise != 0L && (after > 0) == (balancePaise > 0))) return null
        return if (after < 0) "You will then owe $name ${Money.formatList(-after)}." else "$name will then owe you ${Money.formatList(after)}."
    }

    /** "Rahul paid ₹500 · Rahul now owes you ₹750", "You paid Priya ₹300 · All settled". */
    fun confirmation(name: String, form: SettleForm, afterPaise: Long): String {
        val paid = Money.formatList(com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText) ?: 0)
        val first = when {
            form.isLoan && form.direction == DebtDirection.OUT -> "Lent $paid to $name"
            form.isLoan -> "Borrowed $paid from $name"
            form.direction == DebtDirection.IN -> "$name paid $paid"
            else -> "You paid $name $paid"
        }
        val second = when {
            afterPaise > 0 -> "$name now owes you ${Money.formatList(afterPaise)}"
            afterPaise < 0 -> "You now owe $name ${Money.formatList(-afterPaise)}"
            else -> "All settled"
        }
        return "$first · $second"
    }

    private fun amountText(paise: Long): String {
        val rest = paise % 100
        return if (rest == 0L) (paise / 100).toString() else "${paise / 100}.${rest.toString().padStart(2, '0')}"
    }
}
