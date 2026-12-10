package com.darsh.expensetracker.core.common

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 12-hour ("6:05 PM") or 24-hour ("18:05") times, following the phone's own setting
 * (Darsh, 10 Dec 2026). The app sets [is24Hour] when it opens and whenever it comes back to the screen,
 * so a change in the phone's settings shows up straight away. Plain Kotlin, so any layer can use it.
 */
object ClockStyle {
    @Volatile var is24Hour: Boolean = false

    fun timePattern(h24: Boolean = is24Hour): String = if (h24) "HH:mm" else "h:mm a"

    /** A formatter for [prefix] (a date pattern such as "d MMM, ") followed by the time. */
    fun formatter(prefix: String = "", h24: Boolean = is24Hour): DateTimeFormatter =
        DateTimeFormatter.ofPattern(prefix + timePattern(h24), Locale.ENGLISH)

    fun time(t: LocalTime, h24: Boolean = is24Hour): String = t.format(formatter("", h24))
}
