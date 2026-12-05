package com.darsh.expensetracker.feature.reports.domain

/** Short money text for charts and the calendar (spec 5.6). */
object ReportFormat {
    private const val THOUSAND = 1_000_00L
    private const val LAKH = 1_00_000_00L
    private const val CRORE = 1_00_00_000_00L

    /** "₹840" under ₹1,000; "₹1.3k" from ₹1,000; "₹1.3L" from ₹1 lakh; "₹1.3Cr" from ₹1 crore. Rounded half up. */
    fun compact(paise: Long): String {
        val sign = if (paise < 0) "−" else ""
        val abs = Math.abs(paise)
        fun tenths(unit: Long, suffix: String): String {
            val t = (abs * 10 + unit / 2) / unit
            return sign + "₹" + (if (t % 10 == 0L) "${t / 10}" else "${t / 10}.${t % 10}") + suffix
        }
        return when {
            abs < THOUSAND -> sign + "₹" + ((abs + 50) / 100)
            abs < LAKH && (abs * 10 + THOUSAND / 2) / THOUSAND < 1000 -> tenths(THOUSAND, "k")
            abs < CRORE && (abs * 10 + LAKH / 2) / LAKH < 1000 -> tenths(LAKH, "L")
            else -> tenths(CRORE, "Cr")
        }
    }
}
