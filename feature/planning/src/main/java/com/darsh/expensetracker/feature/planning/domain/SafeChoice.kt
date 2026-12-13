package com.darsh.expensetracker.feature.planning.domain

/**
 * Safe to spend for all accounts combined, or only the ones you pick (spec 15.1). The picks are account ids kept
 * in a phone-only setting; none (or none still there) means All accounts.
 */
data class ChosenSafe(
    /** The accounts counted, or every account when [all]. */
    val accounts: List<AccountSafe>,
    /** True for All accounts: the full total, card dues and goal plans taken off. */
    val all: Boolean,
    val totalPaise: Long,
    /** Cash, bank and UPI money in the counted accounts. */
    val moneyPaise: Long,
    /** Card dues and bills: all of them for All accounts, else the counted accounts' bills. */
    val cardsAndBillsPaise: Long,
    val daysLeft: Int,
) {
    /** Per day for the days left, counting today, rounded down to the rupee. Null when over. */
    val perDayPaise: Long? get() = if (totalPaise < 0) null else totalPaise / daysLeft / 100 * 100
}

object SafeChoice {
    private const val SEP = ","
    /** Longest names part of the label before it says "3 accounts" instead. */
    const val NAMES_MAX = 22

    fun decode(text: String): Set<String> = text.split(SEP).map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun encode(ids: Set<String>): String = ids.sorted().joinToString(SEP)

    /** Ticking an account adds or removes it; the last one off goes back to All accounts. */
    fun toggle(picked: Set<String>, id: String): Set<String> = if (id in picked) picked - id else picked + id

    /** The figure for [picked]. Accounts no longer there drop out; with none left it is All accounts. */
    fun chosen(s: SafeToSpend, picked: Set<String>): ChosenSafe {
        val counted = s.accounts.filter { it.id in picked }
        if (counted.isEmpty()) {
            return ChosenSafe(s.accounts, all = true, s.totalPaise, s.moneyPaise, s.cardOwedPaise + s.billsPaise, s.daysLeft)
        }
        return ChosenSafe(
            counted, all = false,
            totalPaise = counted.sumOf { it.totalPaise },
            moneyPaise = counted.sumOf { it.balancePaise },
            cardsAndBillsPaise = counted.sumOf { it.billsPaise },
            daysLeft = s.daysLeft,
        )
    }

    /** The ids still in force, so the sheet ticks only accounts that exist. */
    fun inForce(s: SafeToSpend, picked: Set<String>): Set<String> = picked.intersect(s.accounts.map { it.id }.toSet())

    /** What's counted, after "Safe to spend · ": "HDFC, Cash" or "3 accounts". Null for All accounts. */
    fun names(c: ChosenSafe): String? {
        if (c.all) return null
        val joined = c.accounts.joinToString(", ") { it.name }
        return if (c.accounts.size == 1 || joined.length <= NAMES_MAX) joined else "${c.accounts.size} accounts"
    }
}
