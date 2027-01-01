package com.darsh.expensetracker.core.common

/** Transfers you still have to send back (spec 21.2), marked with one tag and kept in one list whatever their month. */
object SendBack {
    /** The tag's name. Made the first time it's used, like any tag. */
    const val TAG = "Send back"

    /** Whether a tag called [name] is the mark: "  send   BACK " counts, as tag names are compared. */
    fun isTag(name: String): Boolean = name.trim().replace(Regex("\\s+"), " ").equals(TAG, ignoreCase = true)

    /** What is still to send back. Sending back more than the transfer leaves nothing, never less than nothing. */
    fun left(amountPaise: Long, returnedPaise: Long): Long = (amountPaise - returnedPaise).coerceAtLeast(0)

    /** "₹6,000 to send back", under a marked transfer in any list. */
    fun rowText(leftPaise: Long): String = Money.formatList(leftPaise) + " to send back"

    /**
     * The line on the form while sending money back: "₹6,000 left to send back.", or how far [typedPaise] goes
     * past it. It never stops Save. Null until the amount left is known.
     */
    fun formLine(typedPaise: Long?, leftPaise: Long?): String? = when {
        leftPaise == null -> null
        typedPaise != null && typedPaise > leftPaise ->
            "That's ${Money.formatList(typedPaise - leftPaise)} more than the ${Money.formatList(leftPaise)} left to send back."
        else -> Money.formatList(leftPaise) + " left to send back."
    }
}
