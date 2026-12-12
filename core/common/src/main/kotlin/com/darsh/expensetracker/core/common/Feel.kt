package com.darsh.expensetracker.core.common

/** The kinds of vibration the app gives (spec 12.1). */
enum class Feel {
    /** Save worked. */
    CONFIRM,
    /** "Can't save yet". */
    REJECT,
    /** Moved to Trash: one firmer tick. */
    HEAVY,
    /** A wheel step or a month change. */
    TICK,
    /** A chip or switch tapped. */
    TAP,
    /** Something picked up with a press and hold, such as a Home card or an entry's menu. */
    LONG_PRESS,
    /** A held Home card dropped. */
    DROP,
}

/**
 * Lets a tick through at most once every [gapMs] (spec 12.1), so a wheel flung fast hums gently
 * instead of buzzing hard. Other feels are never held back.
 */
class TickGate(private val gapMs: Long = 40) {
    private var last = Long.MIN_VALUE

    fun allow(nowMs: Long): Boolean {
        if (last != Long.MIN_VALUE && nowMs - last < gapMs) return false
        last = nowMs
        return true
    }
}
