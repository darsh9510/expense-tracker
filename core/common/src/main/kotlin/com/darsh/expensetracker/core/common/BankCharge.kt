package com.darsh.expensetracker.core.common

/** Bank and card charges (spec 18.4): fees, card interest or GST on a fee, marked with one tag. */
object BankCharge {
    /** The tag's name. Made the first time it's used, like any tag. */
    const val TAG = "Bank charge"

    /** Whether a tag called [name] is the bank charge tag: "  bank   CHARGE " counts, as tag names are compared. */
    fun isTag(name: String): Boolean = name.trim().replace(Regex("\\s+"), " ").equals(TAG, ignoreCase = true)

    /** The chip is offered for expenses that don't carry the tag yet. */
    fun offer(isExpense: Boolean, tags: List<String>): Boolean = isExpense && tags.none(::isTag)
}
