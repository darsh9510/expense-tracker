package com.darsh.expensetracker.feature.investments.domain

import com.darsh.expensetracker.core.common.Money
import java.time.format.DateTimeFormatter

/** How a SIP version reads in its history (spec 6.6). */
object SipHistoryText {
    private val MONTH = DateTimeFormatter.ofPattern("MMM yyyy")

    /** "From Apr 2026: ₹7,500 (₹4,500 + ₹3,000), step up after appraisal". */
    fun line(v: SipVersion): String {
        val split = if (v.split.size > 1) " (" + v.split.joinToString(" + ") { Money.formatList(it.amountPaise) } + ")" else ""
        val note = v.note?.let { ", " + it.replaceFirstChar { c -> c.lowercase() } }.orEmpty()
        return "From " + v.effectiveFrom.format(MONTH) + ": " + Money.formatList(v.totalPaise) + split + note
    }
}
