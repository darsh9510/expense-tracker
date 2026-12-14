package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.AmountSum
import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Saved twice? (spec 15.5): a new entry with the same type, amount, account and day as one already there gets a
 * line saying so. It never stops Save.
 */
object SavedTwice {
    /** What to look for, or null when the form isn't a new expense, income or transfer that's ready. */
    data class Key(val type: String, val amountPaise: Long, val accountId: String, val date: String)

    /** An entry already there. [time] is shown as given ("1:10 PM"), or null when it has none. */
    data class Earlier(val id: String, val amountPaise: Long, val categoryName: String?, val time: String?)

    private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val CHECKED = setOf(EntryType.EXPENSE, EntryType.INCOME, EntryType.TRANSFER)

    fun keyOf(form: EntryForm, editing: Boolean): Key? {
        if (editing || form.type !in CHECKED) return null
        val paise = AmountSum.paise(form.amountText)?.takeIf { it > 0 } ?: return null
        val account = form.accountId ?: return null
        return Key(form.type.name, paise, account, form.date)
    }

    /** "Same as ₹450 Food at 1:10 PM today", or "Same as 2 entries today". Null when nothing matches. */
    fun line(earlier: List<Earlier>, date: LocalDate, today: LocalDate): String? {
        if (earlier.isEmpty()) return null
        val day = when (date) {
            today -> "today"
            today.minusDays(1) -> "yesterday"
            else -> "on " + date.format(DAY)
        }
        if (earlier.size > 1) return "Same as ${earlier.size} entries $day"
        val e = earlier.single()
        val what = listOfNotNull(Money.formatList(e.amountPaise), e.categoryName).joinToString(" ")
        return "Same as $what" + (e.time?.let { " at $it" } ?: "") + " $day"
    }
}
