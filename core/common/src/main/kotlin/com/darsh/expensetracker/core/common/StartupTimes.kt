package com.darsh.expensetracker.core.common

/**
 * How long each step takes when the app opens (issue 76). Shown in test builds only, so Darsh can
 * read the numbers off his phone. Each step is kept the first time it happens.
 */
object StartupTimes {
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 }
    /** When the app's process started, on [clock]. Set by the app as it opens. */
    @Volatile var originMs: Long = clock()
    private val marks = LinkedHashMap<String, Long>()

    /** Records that [step] has just happened, unless it already did. */
    fun mark(step: String) {
        val at = clock() - originMs
        synchronized(marks) { if (step !in marks) marks[step] = at }
    }

    /** Every step in the order it happened, as "0.42 s  Database open". */
    fun lines(): List<String> = synchronized(marks) { marks.entries.sortedBy { it.value }.map { (step, ms) -> "%.2f s  %s".format(ms / 1000.0, step) } }

    /** For tests. */
    fun clear() = synchronized(marks) { marks.clear() }
}
