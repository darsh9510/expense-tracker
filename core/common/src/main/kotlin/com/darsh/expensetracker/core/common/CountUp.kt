package com.darsh.expensetracker.core.common

import kotlin.math.roundToLong

/**
 * Numbers that roll to their new value (spec 17.2). The in-between amounts are only for show; at the end the exact
 * paise amount is shown.
 */
object CountUp {
    /** How long a roll takes, in milliseconds. */
    const val MILLIS = 500

    /** The amount to show [fraction] of the way (0 to 1) from [from] to [to]. At 1 it's exactly [to]. */
    fun at(from: Long, to: Long, fraction: Float): Long = when {
        fraction >= 1f -> to
        fraction <= 0f -> from
        else -> from + ((to - from).toDouble() * fraction).roundToLong()
    }
}
