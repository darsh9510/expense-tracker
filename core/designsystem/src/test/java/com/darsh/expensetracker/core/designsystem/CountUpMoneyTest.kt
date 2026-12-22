package com.darsh.expensetracker.core.designsystem

import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertTextEquals
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.Money
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 17.2: numbers show at once on first open, roll after a change, and end on the exact amount. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CountUpMoneyTest {
    @get:Rule val compose = createComposeRule()

    private var value by mutableLongStateOf(1_000_00L)

    private fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent { Text(Money.formatList(rememberCountUp(value)), Modifier.testTag("n")) }
    }

    @Test fun firstShowIsTheValueStraightAway() {
        show()
        compose.onNodeWithTag("n").assertTextEquals("₹1,000")
    }

    @Test fun aChangeRollsAndEndsExactly() {
        show()
        value = 500_50L
        compose.mainClock.advanceTimeBy(150)
        val mid = compose.onNodeWithTag("n").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        assert(mid != "₹500.50") { "expected a number on its way, got $mid" }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("n").assertTextEquals("₹500.50")
    }

    @Test fun withAnimationsOffItChangesAtOnce() {
        Settings.Global.putFloat(ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            show()
            value = 250_00L
            compose.mainClock.advanceTimeBy(100) // a few frames, far short of a roll
            compose.onNodeWithTag("n").assertTextEquals("₹250")
        } finally {
            Settings.Global.putFloat(ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }
    }
}
