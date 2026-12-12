package com.darsh.expensetracker.core.designsystem

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.material3.SelectableChipColors
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.SelectableChipElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.common.TickGate

/** Small vibrations (spec 12.1). Screens ask for a [Feel]; whether the phone vibrates is decided here. */
fun interface Haptics {
    fun perform(feel: Feel)

    companion object {
        /** Settings > Look > Vibrations is off: nothing vibrates. */
        val None = Haptics { }
    }
}

/** The app's vibrations. [ExpenseTrackerTheme] provides the real one, or [Haptics.None] when the switch is off. */
val LocalHaptics = staticCompositionLocalOf { Haptics.None }

/**
 * Android's standard feedback on [view]. It follows the phone's own touch vibration setting,
 * so with that off on the phone the app stays quiet too. Wheel ticks are spaced by a [TickGate].
 */
class ViewHaptics(private val view: View, private val now: () -> Long = System::currentTimeMillis) : Haptics {
    private val gate = TickGate()

    override fun perform(feel: Feel) {
        if (feel == Feel.TICK && !gate.allow(now())) return
        view.performHapticFeedback(constantOf(feel))
    }

    companion object {
        fun constantOf(feel: Feel): Int = when (feel) {
            Feel.CONFIRM -> HapticFeedbackConstants.CONFIRM
            Feel.REJECT -> HapticFeedbackConstants.REJECT
            Feel.HEAVY -> HapticFeedbackConstants.LONG_PRESS
            Feel.TICK -> HapticFeedbackConstants.CLOCK_TICK
            Feel.TAP -> HapticFeedbackConstants.KEYBOARD_TAP
            Feel.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
            Feel.DROP -> HapticFeedbackConstants.CLOCK_TICK
        }
    }
}

/** The vibrations for this screen: the real ones when [enabled], otherwise none. */
@Composable
fun rememberHaptics(enabled: Boolean): Haptics {
    val view = LocalView.current
    return remember(view, enabled) { if (enabled) ViewHaptics(view) else Haptics.None }
}

/** A Material filter chip that gives a light tick when tapped (spec 12.1). Same parameters as [FilterChip]. */
@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape = FilterChipDefaults.shape,
    colors: SelectableChipColors = FilterChipDefaults.filterChipColors(),
    elevation: SelectableChipElevation? = FilterChipDefaults.filterChipElevation(),
    border: BorderStroke? = FilterChipDefaults.filterChipBorder(enabled, selected),
) {
    val haptics = LocalHaptics.current
    androidx.compose.material3.FilterChip(
        selected = selected,
        onClick = { haptics.perform(Feel.TAP); onClick() },
        label = label,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
    )
}
