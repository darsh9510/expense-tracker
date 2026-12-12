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
    /** Each account's balance, in the Accounts screen's order (D-46). */
    val accounts: List<WidgetAccount> = emptyList(),
    /** Template buttons, in the chosen order (spec 12.4). */
    val buttons: List<WidgetButton> = emptyList(),
    /** The "Added Chai ₹20 at 4:15 PM" line and the screen it opens, or null. */
    val added: WidgetAdded? = null,
) {
    companion object {
        /** Before the first load: nothing yet. */
        val EMPTY = WidgetNumbers(0, 0, null, hasAccounts = true)

        /**
         * The same rules as Home (D-20): only your share of split bills, refunds lower spending,
         * transfers and money others owe don't count. [monthEntries] are this month's entries and
         * [refundsOfMonth] the refunds of this month's expenses.
         */
        fun of(
            monthEntries: List<EntryRow>, refundsOfMonth: List<EntryRow>, today: String, safePaise: Long?, hasAccounts: Boolean,
            accounts: List<WidgetAccount> = emptyList(),
        ): WidgetNumbers {
            val month = EntryList.summary(monthEntries, refundsOfMonth).spentPaise
            val day = today(monthEntries, refundsOfMonth, today).spentPaise
            return WidgetNumbers(day, month, safePaise, hasAccounts, accounts)
        }

        /** Today's spent and income, by the same rules: the widget's "Spent today" and the daily reminder (spec 12.3). */
        fun today(monthEntries: List<EntryRow>, refundsOfMonth: List<EntryRow>, today: String) = run {
            val todays = monthEntries.filter { it.date == today }
            val todayIds = todays.filter { it.type == "EXPENSE" }.map { it.id }.toSet()
            EntryList.summary(todays, refundsOfMonth.filter { it.refundOfId in todayIds })
        }
    }
}

/**
 * One template button (spec 12.4). [label] is "Chai ₹20". With [opensCard], the template has no amount and opens
 * quick add filled from it; with [opensApp], it needs Add entry (a transfer or a split). Otherwise a tap adds it.
 */
data class WidgetButton(val id: String, val label: String, val type: String, val opensCard: Boolean, val opensApp: Boolean)

/** The line under the buttons, and the app screen it opens (spec 12.4). */
data class WidgetAdded(val text: String, val route: String)

/** One account on the widget (D-46). */
data class WidgetAccount(val name: String, val balancePaise: Long, val isCard: Boolean)

/** How see-through the widget's background is (D-46): solid, see-through or clear. */
enum class WidgetBackground(val key: String, val label: String, val alpha: Float) {
    SOLID("solid", "Solid", 1f),
    SEE_THROUGH("see_through", "See-through", 0.55f),
    CLEAR("clear", "Clear", 0f);

    companion object {
        fun of(key: String): WidgetBackground = entries.firstOrNull { it.key == key } ?: SOLID
    }
}

/** How the widget writes amounts: shortened to fit (₹1.2L), or hidden (spec 9.2). */
object WidgetText {
    const val HIDDEN = "₹ •••••"

    fun amount(paise: Long, hide: Boolean): String = if (hide) HIDDEN else Money.formatShort(paise)

    /** A card shows what you owe on it, like the Accounts screen: "Owed ₹4,200". */
    fun balance(a: WidgetAccount, hide: Boolean): String = when {
        hide -> HIDDEN
        a.isCard && a.balancePaise < 0 -> "Owed " + Money.formatShort(-a.balancePaise)
        else -> Money.formatShort(a.balancePaise)
    }

    /** Red for money owed or below zero. */
    fun isBad(a: WidgetAccount): Boolean = a.balancePaise < 0

    /** Every line of text the widget shows, for the medium size (the small one shows the first). */
    fun lines(n: WidgetNumbers, hide: Boolean): List<String> = buildList {
        if (!n.hasAccounts) { add("Tap + to add your first expense"); return@buildList }
        add("${amount(n.todayPaise, hide)} today")
        add("${amount(n.monthPaise, hide)} this month")
        n.safePaise?.let { add("${amount(it, hide)} safe to spend") }
    }
}
