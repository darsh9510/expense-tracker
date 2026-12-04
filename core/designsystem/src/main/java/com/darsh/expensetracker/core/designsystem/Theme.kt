package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing steps, so gaps look the same on every screen. */
object Spacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 16.dp
    val lg: Dp = 24.dp
    val xl: Dp = 32.dp
}

val LocalMoneyColors = staticCompositionLocalOf { LightMoneyColors }

/**
 * The app's theme. Follows the phone's light or dark setting, and switches straight away
 * when the phone changes (spec 1.6). Text sizes follow the phone's font size setting.
 */
@Composable
fun ExpenseTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMoneyColors provides if (darkTheme) DarkMoneyColors else LightMoneyColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            content = content,
        )
    }
}

/** Shortcut: `AppTheme.money.expense`. */
object AppTheme {
    val money: MoneyColors
        @Composable get() = LocalMoneyColors.current
}
