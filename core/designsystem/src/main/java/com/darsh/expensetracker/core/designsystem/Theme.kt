package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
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

/** Rounder corners for look C: cards use `large` (22dp). */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalMoneyColors = staticCompositionLocalOf { DarkMoneyColors }
val LocalLookColors = staticCompositionLocalOf { DarkLookColors }

/**
 * Which look the app uses (spec 9.6b). Dark is the app's main look, so it is the default;
 * Settings can switch to light, or follow the phone.
 */
object ThemeChoice {
    const val DARK = "dark"
    const val LIGHT = "light"
    const val PHONE = "phone"
    val all = listOf(DARK, LIGHT, PHONE)

    fun label(choice: String) = when (choice) {
        LIGHT -> "Light"
        PHONE -> "Same as the phone"
        else -> "Dark"
    }

    fun isDark(choice: String, phoneIsDark: Boolean) = when (choice) {
        LIGHT -> false
        PHONE -> phoneIsDark
        else -> true
    }
}

/**
 * The app's theme. Text sizes follow the phone's font size setting.
 * When the look follows the phone, it switches straight away when the phone changes (spec 1.6).
 */
@Composable
fun ExpenseTrackerTheme(
    choice: String = ThemeChoice.DARK,
    darkTheme: Boolean = ThemeChoice.isDark(choice, isSystemInDarkTheme()),
    accent: AccentColors = Accent.OCEAN.colors,
    /** Settings > Look > Colour > From your wallpaper (spec 17.6). Ignored before Android 12. */
    wallpaper: Boolean = false,
    /** Settings > Look > Vibrations (spec 12.1). */
    haptics: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val fromWallpaper = wallpaper && Wallpaper.offered(android.os.Build.VERSION.SDK_INT)
    val scheme = when {
        fromWallpaper && android.os.Build.VERSION.SDK_INT >= Wallpaper.FIRST_SDK ->
            if (darkTheme) androidx.compose.material3.dynamicDarkColorScheme(context) else androidx.compose.material3.dynamicLightColorScheme(context)
        darkTheme -> darkColors(accent)
        else -> lightColors(accent)
    }
    CompositionLocalProvider(
        LocalMoneyColors provides if (darkTheme) DarkMoneyColors else LightMoneyColors,
        LocalLookColors provides if (fromWallpaper) wallpaperLook(scheme, darkTheme) else lookColors(accent, darkTheme),
        LocalHaptics provides rememberHaptics(haptics),
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/** Shortcuts: `AppTheme.money.expense`, `AppTheme.look.heroTop`. */
object AppTheme {
    val money: MoneyColors
        @Composable get() = LocalMoneyColors.current
    val look: LookColors
        @Composable get() = LocalLookColors.current
}

/**
 * How far the see-through tab bar reaches up from the bottom (D-31). Screens behind it end with
 * [BottomBarSpace] so their last row can scroll clear of the bar and the + button.
 */
val LocalBottomBarSpace = androidx.compose.runtime.compositionLocalOf { 0.dp }

@Composable
fun BottomBarSpace(extra: Dp = 88.dp) {
    androidx.compose.foundation.layout.Spacer(Modifier.height(LocalBottomBarSpace.current + extra))
}

/** How tall the see-through top bar is (D-33). Screens under it start with this much space. */
val LocalTopBarSpace = androidx.compose.runtime.compositionLocalOf { 0.dp }
