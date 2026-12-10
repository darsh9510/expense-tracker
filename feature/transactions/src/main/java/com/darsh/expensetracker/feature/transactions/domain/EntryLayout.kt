package com.darsh.expensetracker.feature.transactions.domain

/** How the simpler Add entry screen arranges itself (spec 9.8). Plain rules, so they can be tested without a screen. */
object EntryLayout {
    /** How many categories show before "All categories". */
    const val FEW = 8

    /** Most used first; equally used ones keep their usual order. */
    fun <T> byUse(items: List<T>, uses: Map<String, Int>, id: (T) -> String): List<T> =
        items.withIndex()
            .sortedWith(compareByDescending<IndexedValue<T>> { uses[id(it.value)] ?: 0 }.thenBy { it.index })
            .map { it.value }

    /** The first [FEW], always including the chosen one, so a picked category never hides under "All". */
    fun <T> firstFew(items: List<T>, selectedId: String?, id: (T) -> String): List<T> {
        val few = items.take(FEW)
        val chosen = items.firstOrNull { id(it) == selectedId } ?: return few
        return if (chosen in few) few else few.take(FEW - 1) + chosen
    }

    /** The line under "More options" saying what is set inside, or null when nothing is. */
    fun moreSummary(splitPeople: Int?, tags: Int): String? = listOfNotNull(
        splitPeople?.let { n -> if (n == 1) "Split with 1 person" else "Split with $n people" },
        tags.takeIf { it > 0 }?.let { n -> if (n == 1) "1 tag" else "$n tags" },
    ).joinToString(", ").ifEmpty { null }

    /** "More options" starts open if it was open last time, or if the entry being edited uses something in it. */
    fun startsOpen(openLastTime: Boolean, editing: Boolean, hasSplit: Boolean, tags: Int): Boolean =
        openLastTime || (editing && (hasSplit || tags > 0))
}
