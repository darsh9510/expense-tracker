package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money

/** Templates as buttons on the home screen widget (spec 12.4). Plain rules, tested without a phone. */
object WidgetTemplates {
    /** At most this many buttons. */
    const val MAX = 4

    /** How many buttons each widget size shows: large 4, medium 2, small none. */
    fun shownOn(size: String): Int = when (size) {
        "LARGE" -> 4
        "MEDIUM" -> 2
        else -> 0
    }

    /** The saved setting is the chosen template ids in order, comma separated. */
    fun decode(text: String): List<String> = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX)

    fun encode(ids: List<String>): String = ids.distinct().take(MAX).joinToString(",")

    /** Turns a button on (at the end) or off. A fifth can't be turned on: the list comes back unchanged. */
    fun toggle(ids: List<String>, id: String, on: Boolean): List<String> = when {
        !on -> ids - id
        id in ids -> ids
        ids.size >= MAX -> ids
        else -> ids + id
    }

    /** Moves [id] to position [to]. */
    fun move(ids: List<String>, id: String, to: Int): List<String> {
        if (id !in ids) return ids
        val rest = ids - id
        return rest.toMutableList().apply { add(to.coerceIn(0, rest.size), id) }
    }

    /** Only templates that still exist, in the chosen order. */
    fun <T> pick(ids: List<String>, templates: List<T>, idOf: (T) -> String): List<T> {
        val byId = templates.associateBy(idOf)
        return ids.mapNotNull { byId[it] }
    }

    private val AMOUNT = Regex("""\s*₹\s*[\d,]+(\.\d+)?\s*$""")

    /**
     * A button's words: "Chai ₹20", or "Metro ₹…" with no amount. A name that already ends in an amount is left as it is.
     * With [hide], the name only: "Chai".
     */
    fun label(name: String, amountPaise: Long?, hide: Boolean): String {
        val bare = name.replace(AMOUNT, "").trim().ifEmpty { name.trim() }
        if (hide) return bare
        if (AMOUNT.containsMatchIn(name)) return name.trim()
        return "$bare " + (amountPaise?.let(Money::formatList) ?: "₹…")
    }

    /** The line under the buttons: "Added Chai ₹20 at 4:15 PM", or "Added Chai" with amounts hidden. */
    fun addedText(name: String, amountPaise: Long, time: String, hide: Boolean): String =
        if (hide) "Added ${label(name, null, true)}" else "Added ${label(name, amountPaise, false)} at $time"

    /** One tap makes one entry: a second tap on the same button within this long is ignored. */
    const val REPEAT_MS = 3_000L
}

/** Remembers each button's last tap, so a double tap by mistake adds one entry (spec 12.4). */
class RepeatGuard(private val windowMs: Long = WidgetTemplates.REPEAT_MS) {
    private val last = mutableMapOf<String, Long>()

    @Synchronized
    fun allow(id: String, nowMs: Long): Boolean {
        val before = last[id]
        if (before != null && nowMs - before < windowMs) return false
        last[id] = nowMs
        return true
    }
}
