package com.darsh.expensetracker.feature.transactions.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How the simpler Add entry screen arranges itself (spec 9.8). Plain rules, so they can be tested without a screen. */
object EntryLayout {
    /** How many categories show before "All categories". */
    const val FEW = 8

    /** Most used first; equally used ones keep their usual order. */
    fun <T> byUse(items: List<T>, uses: Map<String, Int>, id: (T) -> String): List<T> =
        items.withIndex()
            .sortedWith(compareByDescending<IndexedValue<T>> { uses[id(it.value)] ?: 0 }.thenBy { it.index })
            .map { it.value }

    /** How many quick category chips sit under the Category row (D-35). */
    const val QUICK = 4

    /** The first [count], always including the chosen one, so a picked category never hides under "All". */
    fun <T> firstFew(items: List<T>, selectedId: String?, count: Int = FEW, id: (T) -> String): List<T> {
        val few = items.take(count)
        val chosen = items.firstOrNull { id(it) == selectedId } ?: return few
        return if (chosen in few) few else few.take(count - 1) + chosen
    }

    /** The "When" row's line: "Today, 14:30", "Yesterday", "Fri 4 Dec", or with the year when it isn't this year. [time] is already written the phone's way. */
    fun whenText(day: LocalDate, today: LocalDate, time: String?): String {
        val date = when {
            day == today -> "Today"
            day == today.minusDays(1) -> "Yesterday"
            day == today.plusDays(1) -> "Tomorrow"
            day.year == today.year -> day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH))
            else -> day.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
        }
        return if (time == null) date else "$date, $time"
    }

    /** The Save button says what it saves. */
    fun saveLabel(type: EntryType): String = "Save " + type.label.lowercase()

    /** The category sheet's search: any part of the name, ignoring case and spaces around it. */
    fun matches(name: String, query: String): Boolean = name.contains(query.trim(), ignoreCase = true)

    /** The line under "More options" saying what is set inside, or null when nothing is. */
    fun moreSummary(splitPeople: Int?, tags: Int): String? = listOfNotNull(
        splitPeople?.let { n -> if (n == 1) "Split with 1 person" else "Split with $n people" },
        tags.takeIf { it > 0 }?.let { n -> if (n == 1) "1 tag" else "$n tags" },
    ).joinToString(", ").ifEmpty { null }

    /** "More options" starts open if it was open last time, or if the entry being edited uses something in it. */
    fun startsOpen(openLastTime: Boolean, editing: Boolean, hasSplit: Boolean, tags: Int): Boolean =
        openLastTime || (editing && (hasSplit || tags > 0))
}
