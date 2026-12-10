package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.layout.width
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Issue #15: "Transactions" broke over two lines in the bottom bar. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w320dp-h640dp")
class NavLabelTest {
    @get:Rule val compose = createComposeRule()

    @Test fun everyTabNameFitsOnOneLineOnANarrowPhone() {
        val tabs = listOf("Home", "Transactions", "Entries", "People", "Plan", "Reports")
        val layouts = mutableMapOf<String, TextLayoutResult>()
        compose.setContent {
            ExpenseTrackerTheme {
                NavigationBar(Modifier.width(320.dp)) {
                    tabs.forEach { name ->
                        NavigationBarItem(
                            selected = name == "Home",
                            onClick = {},
                            icon = {},
                            label = { NavLabel(name, onTextLayout = { layouts[name] = it }) },
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        tabs.forEach { name ->
            val layout = layouts.getValue(name)
            assertEquals("$name should be on one line", 1, layout.lineCount)
            assertFalse("$name should not be cut off", layout.hasVisualOverflow)
        }
    }
}
