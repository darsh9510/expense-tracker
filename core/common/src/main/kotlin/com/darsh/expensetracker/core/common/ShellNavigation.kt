package com.darsh.expensetracker.core.common

/** The app's top-level screens (spec specs/v0.1/1.9-app-shell.md). */
enum class Screen {
    Home, Transactions, People, Plan, Reports, Settings;

    companion object {
        /** The bottom bar tabs, in order. */
        val tabs: List<Screen> = listOf(Home, Transactions, People, Plan, Reports)
    }
}

/** What the phone's back button does. */
object ShellNavigation {
    /**
     * @param previous the screen Settings was opened from.
     * @return the screen to show, or null to leave the app.
     */
    fun back(current: Screen, previous: Screen?): Screen? = when (current) {
        Screen.Home -> null
        Screen.Settings -> previous ?: Screen.Home
        else -> Screen.Home
    }
}
