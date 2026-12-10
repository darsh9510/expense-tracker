package com.darsh.expensetracker.widget

import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryRow

/** What the widget shows (spec 9.2). Null [safePaise] while it can't be worked out. */
data class WidgetNumbers(
    val todayPaise: Long,
    val monthPaise: Long,
    val safePaise: Long?,
    val hasAccounts: Boolean,
) {
    companion object {
        /** Before the first load: nothing yet. */
        val EMPTY = WidgetNumbers(0, 0, null, hasAccounts = true)

        /**
         * The same rules as Home (D-20): only your share of split bills, refunds lower spending,
         * transfers and money others owe don't count. [monthEntries] are this month's entries and
         * [refundsOfMonth] the refunds of this month's expenses.
         */
        fun of(monthEntries: List<EntryRow>, refundsOfMonth: List<EntryRow>, today: String, safePaise: Long?, hasAccounts: Boolean): WidgetNumbers {
            val month = EntryList.summary(monthEntries, refundsOfMonth).spentPaise
            val todays = monthEntries.filter { it.date == today }
            val todayIds = todays.filter { it.type == "EXPENSE" }.map { it.id }.toSet()
            val todayRefunds = refundsOfMonth.filter { it.refundOfId in todayIds }
            val day = EntryList.summary(todays, todayRefunds).spentPaise
            return WidgetNumbers(day, month, safePaise, hasAccounts)
        }
    }
}

/** How the widget writes amounts: shortened to fit (₹1.2L), or hidden (spec 9.2). */
object WidgetText {
    const val HIDDEN = "₹ •••••"

    fun amount(paise: Long, hide: Boolean): String = if (hide) HIDDEN else Money.formatShort(paise)

    /** Every line of text the widget shows, for the medium size (the small one shows the first). */
    fun lines(n: WidgetNumbers, hide: Boolean): List<String> = buildList {
        if (!n.hasAccounts) { add("Tap + to add your first expense"); return@buildList }
        add("${amount(n.todayPaise, hide)} today")
        add("${amount(n.monthPaise, hide)} this month")
        n.safePaise?.let { add("${amount(it, hide)} safe to spend") }
    }
}
