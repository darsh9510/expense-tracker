package com.darsh.expensetracker.feature.reports.domain

/**
 * Reports shows one thing at a time (spec 17.7): three tabs under the period and filter. Each section of the old
 * long page lives on exactly one tab. Export moved to an icon by the period.
 */
enum class ReportTab(val label: String, val sections: List<String>) {
    SPENDING("Spending", listOf("categories", "top spends")),
    TREND("Trend", listOf("trend", "income vs spending")),
    NET_WORTH("Net worth", listOf("net worth")),
    ;

    companion object {
        /** Reports opens here after a restart, and the weekly recap opens it here (spec 13.6). */
        val FIRST = SPENDING

        fun at(index: Int): ReportTab = entries.getOrElse(index) { FIRST }
    }
}
