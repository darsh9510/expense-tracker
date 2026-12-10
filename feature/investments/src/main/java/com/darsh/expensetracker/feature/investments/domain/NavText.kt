package com.darsh.expensetracker.feature.investments.domain

import com.darsh.expensetracker.core.common.ClockStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How the last NAV update went (spec 6.7). [missing] are AMFI codes of your funds that weren't in the file. */
data class NavStatus(val lastTriedAt: Long? = null, val lastOkAt: Long? = null, val failed: Boolean = false, val missing: Set<String> = emptySet())

/** The line under your investments that says how fresh the NAVs are (spec 6.7). */
object NavText {
    private val TIME: DateTimeFormatter get() = ClockStyle.formatter()
    private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    fun status(s: NavStatus, newestNav: LocalDate?, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val shown = newestNav?.let { "NAV of " + it.format(DAY) } ?: "what you put in"
        val ok = s.lastOkAt
        return when {
            s.failed -> "Couldn't update, showing $shown"
            ok != null -> {
                val at = Instant.ofEpochMilli(ok).atZone(zone)
                val day = if (at.toLocalDate() == Instant.ofEpochMilli(now).atZone(zone).toLocalDate()) "today" else at.toLocalDate().format(DAY)
                "Updated $day " + at.format(TIME) + ", " + shown
            }
            else -> "Showing $shown"
        }
    }
}
