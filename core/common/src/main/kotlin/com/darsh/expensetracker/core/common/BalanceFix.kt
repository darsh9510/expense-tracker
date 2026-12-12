package com.darsh.expensetracker.core.common

/**
 * Fix a wrong balance (spec 13.2): the difference between what the app says and the real balance becomes one
 * balance fix entry (type ADJUSTMENT) that moves the account but is never spending or income.
 */
object BalanceFix {
    /** A fix bigger than ₹1,00,000 asks before saving. */
    const val BIG_PAISE = 1_00_000_00L

    /** The fix to add: IN raises the balance, OUT lowers it. [amountPaise] is always positive. */
    data class Fix(val direction: String, val amountPaise: Long)

    /** The fix that takes [appPaise] to [realPaise], or null when they already match. */
    fun of(appPaise: Long, realPaise: Long): Fix? {
        val d = realPaise - appPaise
        return when {
            d > 0 -> Fix("IN", d)
            d < 0 -> Fix("OUT", -d)
            else -> null
        }
    }

    /**
     * The balance the typed amount stands for. On a credit card you type what you owe, and a card that owes is
     * stored as a negative balance (spec 2.1).
     */
    fun realBalance(typedPaise: Long, isCard: Boolean): Long = if (isCard) -typedPaise else typedPaise

    /** What the app shows as the balance to compare with: on a card, what you owe. */
    fun shown(balancePaise: Long, isCard: Boolean): Long = if (isCard) -balancePaise else balancePaise

    fun isBig(fix: Fix): Boolean = fix.amountPaise > BIG_PAISE

    /** The line under the box: what Save will do. */
    fun line(fix: Fix?, isCard: Boolean): String = when {
        fix == null -> "Already matches"
        isCard && fix.direction == "IN" -> "What you owe goes down by ${Money.formatList(fix.amountPaise)}"
        isCard -> "What you owe goes up by ${Money.formatList(fix.amountPaise)}"
        fix.direction == "IN" -> "Adds a balance fix of ${Money.formatList(fix.amountPaise)} in"
        else -> "Adds a balance fix of ${Money.formatList(fix.amountPaise)} out"
    }
}
