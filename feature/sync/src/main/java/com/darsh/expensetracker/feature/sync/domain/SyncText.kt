package com.darsh.expensetracker.feature.sync.domain

import java.text.NumberFormat
import java.util.Locale

/** Wording for sync progress (specs 7.5 to 7.7). */
object SyncText {
    private val indian = NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN"))

    /** 3500 → "3,500", 150000 → "1,50,000" (Indian grouping, like money in the app). */
    fun count(n: Int): String = indian.format(n)
}
