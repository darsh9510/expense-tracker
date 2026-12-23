package com.darsh.expensetracker.core.common

/**
 * Red and green never stand alone (spec 17.3): each comparing or warning figure also has an arrow or a word, so it
 * reads the same without colour.
 */
object Arrows {
    enum class Dir { UP, DOWN, NONE }

    /** Up for more, down for less, none for no change. */
    fun of(differencePaise: Long): Dir = when {
        differencePaise > 0 -> Dir.UP
        differencePaise < 0 -> Dir.DOWN
        else -> Dir.NONE
    }

    /** The arrow for the "compared with last month" line (spec 13.4): none when it's about the same. */
    fun of(way: VsLastMonth.Way): Dir = when (way) {
        VsLastMonth.Way.MORE -> Dir.UP
        VsLastMonth.Way.LESS -> Dir.DOWN
        VsLastMonth.Way.SAME -> Dir.NONE
    }

    /** What TalkBack says for the arrow. */
    fun spoken(dir: Dir): String? = when (dir) {
        Dir.UP -> "up"
        Dir.DOWN -> "down"
        Dir.NONE -> null
    }

    /** "₹2,100 left" or "₹300 over", next to a budget's bar. */
    fun budgetWord(leftPaise: Long): String =
        if (leftPaise >= 0) Money.formatList(leftPaise) + " left" else Money.formatList(-leftPaise) + " over"

    /** An account's balance in a list: "₹4,500", or "₹1,200 owed" below zero (a card you owe on). */
    fun balance(paise: Long): String = if (paise < 0) Money.formatList(-paise) + " owed" else Money.formatList(paise)
}
