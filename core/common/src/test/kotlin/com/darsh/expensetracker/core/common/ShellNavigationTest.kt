package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Checks from specs/v0.1/1.9-app-shell.md. */
class ShellNavigationTest {
    @Test fun backFromAnyTabGoesHome() {
        for (tab in Screen.tabs - Screen.Home) assertEquals(Screen.Home, ShellNavigation.back(tab, previous = null))
    }

    @Test fun backFromHomeLeavesTheApp() = assertNull(ShellNavigation.back(Screen.Home, previous = null))

    @Test fun backFromSettingsReturnsToWhereYouCameFrom() =
        assertEquals(Screen.Plan, ShellNavigation.back(Screen.Settings, previous = Screen.Plan))

    @Test fun fiveTabsInOrder() = assertEquals(
        listOf(Screen.Home, Screen.Transactions, Screen.People, Screen.Plan, Screen.Reports),
        Screen.tabs,
    )

    @Test fun screensSurviveBeingSavedAsText() {
        for (s in Screen.entries) assertEquals(s, Screen.valueOf(s.name))
    }
}
