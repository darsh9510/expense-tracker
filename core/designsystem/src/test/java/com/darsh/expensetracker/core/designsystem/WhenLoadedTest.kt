package com.darsh.expensetracker.core.designsystem

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 17.5: a grey placeholder until the data is ready, then the real content, and no placeholder left behind. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WhenLoadedTest {
    @get:Rule val compose = createComposeRule()

    private var value by mutableStateOf<String?>(null)

    @Test fun placeholderThenContent() {
        compose.mainClock.autoAdvance = false
        compose.setContent { WhenLoaded(value, placeholder = { LoadingCard(96.dp) }) { Text(it) } }
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithContentDescription("Loading").assertExists()
        value = "₹4,500"
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("₹4,500").assertExists()
        compose.onNodeWithContentDescription("Loading").assertDoesNotExist()
    }
}
