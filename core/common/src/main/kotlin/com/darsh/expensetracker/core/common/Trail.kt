package com.darsh.expensetracker.core.common

/**
 * The trail of pages opened on top of the tabs (spec 12.5), so Back goes to the page you came from.
 * Pages are routes like "person:<id>" or "entry_view:<id>". The newest page is last.
 */
data class Trail(val routes: List<String> = emptyList()) {
    /** The page on screen, or null when the tabs show. */
    val top: String? get() = routes.lastOrNull()

    /** Opens a page. A page already on the trail is gone back to instead, so there are no loops. */
    fun go(to: String): Trail {
        val at = routes.lastIndexOf(to)
        return if (at >= 0) Trail(routes.take(at + 1)) else Trail((routes + to).takeLast(MAX))
    }

    /** Swaps the page on screen for another, for a form that finishes on a new page or a page that only redirects. */
    fun replace(to: String?): Trail {
        val rest = Trail(routes.dropLast(1))
        return if (to == null) rest else rest.go(to)
    }

    /**
     * One step back. With no trail (a page opened from a notification), the page's natural parent, then the tabs.
     */
    fun back(parentOf: (String) -> String?): Trail = when {
        routes.size > 1 -> Trail(routes.dropLast(1))
        else -> Trail(listOfNotNull(top?.let(parentOf)))
    }

    /** Drops every page about something that was just deleted, such as "entry_view:<id>" and "entry_edit:<id>". */
    fun dropAbout(id: String): Trail = Trail(routes.filterNot { id in it.split(":").drop(1) })

    fun encode(): String = routes.joinToString(SEPARATOR)

    companion object {
        /** At most this many pages are kept; older steps are dropped. */
        const val MAX = 20
        private const val SEPARATOR = "\n"

        fun decode(text: String): Trail = Trail(text.split(SEPARATOR).filter { it.isNotEmpty() })

        /** A fresh trail with one page, for a page opened from a notification or the widget. */
        fun of(route: String?): Trail = Trail(listOfNotNull(route))
    }
}
