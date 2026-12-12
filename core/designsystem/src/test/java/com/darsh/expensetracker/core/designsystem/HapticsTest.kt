package com.darsh.expensetracker.core.designsystem

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.Feel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 12.1: small vibrations, and the switch that turns them off. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class HapticsTest {
    @get:Rule val compose = createComposeRule()

    /** A view that counts what it was asked to do instead of vibrating. */
    private class CountingView(context: Context) : View(context) {
        val asked = mutableListOf<Int>()
        override fun performHapticFeedback(feedbackConstant: Int): Boolean { asked += feedbackConstant; return true }
    }

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun saveAsksForConfirmAndCantSaveForReject() {
        val view = CountingView(context)
        val haptics = ViewHaptics(view)
        haptics.perform(Feel.CONFIRM)
        haptics.perform(Feel.REJECT)
        haptics.perform(Feel.HEAVY)
        assertEquals(listOf(HapticFeedbackConstants.CONFIRM, HapticFeedbackConstants.REJECT, HapticFeedbackConstants.LONG_PRESS), view.asked)
    }

    @Test fun fiveWheelStepsGiveFiveTicks() {
        val view = CountingView(context)
        var now = 0L
        val haptics = ViewHaptics(view) { now }
        repeat(5) { haptics.perform(Feel.TICK); now += 100 }
        assertEquals(5, view.asked.count { it == HapticFeedbackConstants.CLOCK_TICK })
    }

    @Test fun aFastFlingTicksNoMoreThanOnceEvery40ms() {
        val view = CountingView(context)
        var now = 0L
        val haptics = ViewHaptics(view) { now }
        repeat(20) { haptics.perform(Feel.TICK); now += 10 }
        // 200 ms of steps every 10 ms: at most one tick per 40 ms.
        assertTrue(view.asked.size <= 5)
    }

    @Test fun withTheSwitchOffTheThemeGivesNoVibrations() {
        var given: Haptics? = null
        compose.setContent { ExpenseTrackerTheme(haptics = false) { given = LocalHaptics.current } }
        compose.waitForIdle()
        assertSame(Haptics.None, given)
    }

    @Test fun withTheSwitchOnTheThemeGivesRealVibrations() {
        var given: Haptics? = null
        compose.setContent { ExpenseTrackerTheme(haptics = true) { given = LocalHaptics.current } }
        compose.waitForIdle()
        assertTrue(given is ViewHaptics)
    }

    @Test fun tappingAChipAsksForATap() {
        val asked = mutableListOf<Feel>()
        var tapped = false
        compose.setContent {
            ExpenseTrackerTheme {
                CompositionLocalProvider(LocalHaptics provides Haptics { asked += it }) {
                    FilterChip(selected = false, onClick = { tapped = true }, label = { Text("Food") })
                }
            }
        }
        compose.onNodeWithText("Food").performClick()
        compose.waitForIdle()
        assertTrue(tapped)
        assertEquals(listOf(Feel.TAP), asked)
    }
}
