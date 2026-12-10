package com.darsh.expensetracker.core.common

/**
 * Background work that runs each time the app opens (recurring entries, reminders, sync, net worth
 * history) waits this long, so Home gets the database and the processor to itself first (issue 76).
 */
object StartupWork {
    const val DELAY_SECONDS = 8L
}
