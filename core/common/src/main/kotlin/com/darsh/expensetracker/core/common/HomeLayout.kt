package com.darsh.expensetracker.core.common

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** The cards Home can show (spec 11.2), with their saved name and the name you see. */
enum class HomeCard(val key: String, val title: String) {
    SAFE("safe", "Safe to spend"),
    TOTALS("totals", "Spent and earned"),
    WHERE("where", "Where it went"),
    UPCOMING("upcoming", "Coming up"),
    ACCOUNTS("accounts", "Accounts"),
    /** Transfers still to send back (spec 21.2). Home leaves it out while nothing is marked. */
    SEND_BACK("sendback", "To send back"),
    LATEST("latest", "Latest"),
    BUDGETS("budgets", "Budgets"),
    PEOPLE("people", "People"),
    GOALS("goals", "Goals"),
    ;

    companion object {
        fun of(key: String): HomeCard? = entries.firstOrNull { it.key == key }
        /** Home as it was in v1.0. The cards added in v1.1 start hidden. */
        val V10 = listOf(SAFE, TOTALS, WHERE, UPCOMING, ACCOUNTS, LATEST)
    }
}

/** The time a Home card covers. Weeks start on Monday, as in Reports. */
enum class HomePeriod(val label: String) {
    MONTH("This month"), WEEK("This week"), TODAY("Today");

    /** First and last day, as "yyyy-MM-dd". A month (spec 18.1: it may start on payday) runs to its end; a week and today end today. */
    fun range(today: LocalDate): Pair<String, String> = when (this) {
        MONTH -> PayMonth.range(PayMonth.now(today))
        WEEK -> today.with(DayOfWeek.MONDAY).toString() to today.toString()
        TODAY -> today.toString() to today.toString()
    }
}

/** Each card's own options and which of its fields it shows (spec 11.2). The defaults are Home as it was in v1.0. */
data class HomeOptions(
    // Safe to spend
    val safeShowPerDay: Boolean = true,
    val safeShowTiles: Boolean = true,
    val safeShowHint: Boolean = true,
    // Spent and earned
    val totalsPeriod: HomePeriod = HomePeriod.MONTH,
    val totalsShowSpent: Boolean = true,
    val totalsShowEarned: Boolean = true,
    val showSalary: Boolean = true,
    /** "₹1,800 less than this time last month" under Spent (spec 13.4). */
    val totalsShowCompare: Boolean = true,
    /** "Nothing added on Tue and Wed" at the top of Home (spec 13.7). */
    val showCatchUp: Boolean = true,
    // Where it went
    val whereCount: Int = 3,
    val wherePeriod: HomePeriod = HomePeriod.MONTH,
    val whereShowBars: Boolean = true,
    val whereShowAmounts: Boolean = true,
    /** One line when a category is running well ahead of its usual (spec 13.5). */
    val whereShowAhead: Boolean = true,
    // Coming up
    val upcomingDays: Int = 30,
    val upcomingCount: Int = 3,
    // Accounts. The ones left off Home are remembered, so new accounts show until you untick them.
    val hiddenAccounts: Set<String> = emptySet(),
    val showCardLines: Boolean = true,
    val showAccountsTotal: Boolean = true,
    // Latest
    val latestCount: Int = 5,
    /** "12 days in a row" under Latest (spec 17.9). */
    val showStreak: Boolean = true,
    // Budgets: only budgets past their first alert point, and the "₹x of ₹y" amounts.
    val budgetsOnlyAlerting: Boolean = false,
    val budgetsShowAmounts: Boolean = true,
    // People
    val peopleShowTotals: Boolean = true,
    val peopleShowTop: Boolean = true,
    // Goals
    val goalsShowAmounts: Boolean = true,
) {
    fun <T> accountsShown(accounts: List<T>, id: (T) -> String): List<T> = accounts.filter { id(it) !in hiddenAccounts }

    /** "Total", or "Total shown" when some accounts are left off. */
    fun <T> totalLabel(accounts: List<T>, id: (T) -> String): String =
        if (accounts.any { id(it) in hiddenAccounts }) "Total shown" else "Total"

    companion object {
        val WHERE_COUNTS = listOf(3, 5, 8)
        val UPCOMING_DAYS = listOf(7, 14, 30)
        val UPCOMING_COUNTS = listOf(3, 5)
        val LATEST_COUNTS = listOf(3, 5, 10)
        val TOTALS_PERIODS = listOf(HomePeriod.MONTH, HomePeriod.WEEK, HomePeriod.TODAY)
        val WHERE_PERIODS = listOf(HomePeriod.MONTH, HomePeriod.WEEK)
    }
}

data class HomeCardSetting(val card: HomeCard, val shown: Boolean)

/**
 * What Home shows and in which order (spec 11.2), saved as one line of text in the `settings` table, such as
 * `cards=safe:1,totals:1,latest:0;whereCount=3;hiddenAccounts=a1|a2`. Anything unknown is skipped, so a layout
 * saved by a newer or older version always loads.
 */
data class HomeLayout(val cards: List<HomeCardSetting>, val options: HomeOptions = HomeOptions()) {

    fun visible(): List<HomeCard> = cards.filter { it.shown }.map { it.card }

    fun isShown(card: HomeCard): Boolean = cards.any { it.card == card && it.shown }

    fun withShown(card: HomeCard, shown: Boolean): HomeLayout =
        copy(cards = cards.map { if (it.card == card) it.copy(shown = shown) else it })

    /** [card] moved to position [to] (0 is the top). */
    fun move(card: HomeCard, to: Int): HomeLayout {
        val item = cards.firstOrNull { it.card == card } ?: return this
        val rest = cards - item
        return copy(cards = rest.toMutableList().apply { add(to.coerceIn(0, rest.size), item) })
    }

    /** [card] moved up (-1) or down (+1) one place. */
    fun moveBy(card: HomeCard, by: Int): HomeLayout = move(card, cards.indexOfFirst { it.card == card } + by)

    fun withOptions(change: (HomeOptions) -> HomeOptions): HomeLayout = copy(options = change(options))

    fun encode(): String {
        val o = options
        return (listOf("cards=" + cards.joinToString(",") { it.card.key + ":" + (if (it.shown) 1 else 0) }) +
            BOOLS.map { (k, get) -> "$k=" + get(o) } +
            listOf(
                "totalsPeriod=" + o.totalsPeriod.name,
                "whereCount=" + o.whereCount,
                "wherePeriod=" + o.wherePeriod.name,
                "upcomingDays=" + o.upcomingDays,
                "upcomingCount=" + o.upcomingCount,
                "hiddenAccounts=" + o.hiddenAccounts.sorted().joinToString("|"),
                "latestCount=" + o.latestCount,
            )).joinToString(";")
    }

    companion object {
        /**
         * Where a card being dragged lands (spec 11.2). [heights] are the cards' heights in Home's order, [from] is the
         * dragged card and [dragY] how far it has moved. It passes a card once its middle passes that card's middle.
         */
        fun dropIndex(heights: List<Int>, from: Int, dragY: Float): Int {
            val tops = heights.runningFold(0) { acc, h -> acc + h }
            fun middle(i: Int) = tops[i] + heights[i] / 2f
            val dragged = middle(from) + dragY
            return if (dragY >= 0) {
                (from + 1 until heights.size).lastOrNull { dragged > middle(it) } ?: from
            } else {
                (0 until from).firstOrNull { dragged < middle(it) } ?: from
            }
        }

        /** Every on/off field, by its saved name. */
        private val BOOLS: List<Pair<String, (HomeOptions) -> Boolean>> = listOf(
            "safeShowPerDay" to { it.safeShowPerDay }, "safeShowTiles" to { it.safeShowTiles }, "safeShowHint" to { it.safeShowHint },
            "totalsShowSpent" to { it.totalsShowSpent }, "totalsShowEarned" to { it.totalsShowEarned }, "showSalary" to { it.showSalary },
            "totalsShowCompare" to { it.totalsShowCompare }, "showCatchUp" to { it.showCatchUp }, "showStreak" to { it.showStreak },
            "whereShowBars" to { it.whereShowBars }, "whereShowAmounts" to { it.whereShowAmounts },
            "whereShowAhead" to { it.whereShowAhead },
            "showCardLines" to { it.showCardLines }, "showAccountsTotal" to { it.showAccountsTotal },
            "budgetsOnlyAlerting" to { it.budgetsOnlyAlerting }, "budgetsShowAmounts" to { it.budgetsShowAmounts },
            "peopleShowTotals" to { it.peopleShowTotals }, "peopleShowTop" to { it.peopleShowTop },
            "goalsShowAmounts" to { it.goalsShowAmounts },
        )

        val DEFAULT = HomeLayout(HomeCard.entries.map { HomeCardSetting(it, it in HomeCard.V10 || it == HomeCard.SEND_BACK) })

        /** A layout saved before To send back existed gets it shown, under Accounts: it only appears when something is marked (spec 21.2). */
        private fun withSendBack(saved: List<HomeCardSetting>): List<HomeCardSetting> {
            if (saved.any { it.card == HomeCard.SEND_BACK }) return saved
            val at = saved.indexOfFirst { it.card == HomeCard.ACCOUNTS }.let { if (it < 0) saved.size else it + 1 }
            return saved.toMutableList().apply { add(at, HomeCardSetting(HomeCard.SEND_BACK, true)) }
        }

        fun decode(text: String): HomeLayout {
            if (text.isBlank()) return DEFAULT
            val map = text.split(';').mapNotNull { part ->
                val i = part.indexOf('=')
                if (i <= 0) null else part.substring(0, i).trim() to part.substring(i + 1).trim()
            }.toMap()
            val saved = map["cards"].orEmpty().split(',').mapNotNull { item ->
                val (key, shown) = item.split(':').let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "1") }
                HomeCard.of(key.trim())?.let { HomeCardSetting(it, shown.trim() != "0") }
            }.distinctBy { it.card }
            val cards = if (saved.isEmpty()) DEFAULT.cards
            else withSendBack(saved) + HomeCard.entries.filter { c -> c != HomeCard.SEND_BACK && saved.none { it.card == c } }.map { HomeCardSetting(it, false) }
            val d = HomeOptions()
            fun bool(k: String, def: Boolean) = map[k]?.toBooleanStrictOrNull() ?: def
            fun int(k: String, def: Int, allowed: List<Int>) = map[k]?.toIntOrNull()?.takeIf { it in allowed } ?: def
            fun period(k: String, def: HomePeriod, allowed: List<HomePeriod>) =
                allowed.firstOrNull { it.name == map[k] } ?: def
            val options = HomeOptions(
                safeShowPerDay = bool("safeShowPerDay", d.safeShowPerDay),
                safeShowTiles = bool("safeShowTiles", d.safeShowTiles),
                safeShowHint = bool("safeShowHint", d.safeShowHint),
                totalsPeriod = period("totalsPeriod", d.totalsPeriod, HomeOptions.TOTALS_PERIODS),
                totalsShowSpent = bool("totalsShowSpent", d.totalsShowSpent),
                totalsShowEarned = bool("totalsShowEarned", d.totalsShowEarned),
                showSalary = bool("showSalary", d.showSalary),
                totalsShowCompare = bool("totalsShowCompare", d.totalsShowCompare),
                showCatchUp = bool("showCatchUp", d.showCatchUp),
                showStreak = bool("showStreak", d.showStreak),
                whereCount = int("whereCount", d.whereCount, HomeOptions.WHERE_COUNTS),
                wherePeriod = period("wherePeriod", d.wherePeriod, HomeOptions.WHERE_PERIODS),
                whereShowBars = bool("whereShowBars", d.whereShowBars),
                whereShowAmounts = bool("whereShowAmounts", d.whereShowAmounts),
                whereShowAhead = bool("whereShowAhead", d.whereShowAhead),
                upcomingDays = int("upcomingDays", d.upcomingDays, HomeOptions.UPCOMING_DAYS),
                upcomingCount = int("upcomingCount", d.upcomingCount, HomeOptions.UPCOMING_COUNTS),
                hiddenAccounts = map["hiddenAccounts"].orEmpty().split('|').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
                showCardLines = bool("showCardLines", d.showCardLines),
                showAccountsTotal = bool("showAccountsTotal", d.showAccountsTotal),
                latestCount = int("latestCount", d.latestCount, HomeOptions.LATEST_COUNTS),
                budgetsOnlyAlerting = bool("budgetsOnlyAlerting", d.budgetsOnlyAlerting),
                budgetsShowAmounts = bool("budgetsShowAmounts", d.budgetsShowAmounts),
                peopleShowTotals = bool("peopleShowTotals", d.peopleShowTotals),
                peopleShowTop = bool("peopleShowTop", d.peopleShowTop),
                goalsShowAmounts = bool("goalsShowAmounts", d.goalsShowAmounts),
            )
            return HomeLayout(cards, options)
        }
    }
}
