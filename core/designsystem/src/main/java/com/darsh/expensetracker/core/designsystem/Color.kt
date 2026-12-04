package com.darsh.expensetracker.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The app's colours (spec 1.6). A calm green as the main colour.
 * Wallpaper colours (Material You) are deliberately not used, so red always means spending
 * and green always means income.
 */
internal object Palette {
    val Green10 = Color(0xFF002111)
    val Green20 = Color(0xFF00391F)
    val Green30 = Color(0xFF00522F)
    val Green40 = Color(0xFF006D40)
    val Green80 = Color(0xFF6CDB9C)
    val Green90 = Color(0xFF89F8B6)
    val Teal40 = Color(0xFF4D6357)
    val Teal80 = Color(0xFFB3CCBD)
    val Teal90 = Color(0xFFCFE9D9)
    val Teal30 = Color(0xFF354B40)
    val Red40 = Color(0xFFBA1A1A)
    val Red80 = Color(0xFFFFB4AB)
    val Red90 = Color(0xFFFFDAD6)
    val Red30 = Color(0xFF93000A)
    val Neutral10 = Color(0xFF191C1A)
    val Neutral90 = Color(0xFFE1E3DF)
    val Neutral95 = Color(0xFFEFF1ED)
    val Neutral99 = Color(0xFFFBFDF8)
    val Neutral6 = Color(0xFF111412)
    val Neutral12 = Color(0xFF1D201E)
    val NeutralVariant30 = Color(0xFF404943)
    val NeutralVariant50 = Color(0xFF707973)
    val NeutralVariant80 = Color(0xFFC0C9C1)
    val NeutralVariant90 = Color(0xFFDCE5DC)

    // Money colours, tuned for readable contrast on each background.
    val ExpenseLight = Color(0xFFB3261E)
    val ExpenseDark = Color(0xFFFF8A80)
    val IncomeLight = Color(0xFF146C2E)
    val IncomeDark = Color(0xFF7BE39A)
}

val LightColors: ColorScheme = lightColorScheme(
    primary = Palette.Green40,
    onPrimary = Color.White,
    primaryContainer = Palette.Green90,
    onPrimaryContainer = Palette.Green10,
    secondary = Palette.Teal40,
    onSecondary = Color.White,
    secondaryContainer = Palette.Teal90,
    onSecondaryContainer = Palette.Green10,
    error = Palette.Red40,
    onError = Color.White,
    errorContainer = Palette.Red90,
    onErrorContainer = Palette.Red30,
    background = Palette.Neutral99,
    onBackground = Palette.Neutral10,
    surface = Palette.Neutral99,
    onSurface = Palette.Neutral10,
    surfaceVariant = Palette.NeutralVariant90,
    onSurfaceVariant = Palette.NeutralVariant30,
    surfaceContainer = Palette.Neutral95,
    outline = Palette.NeutralVariant50,
)

val DarkColors: ColorScheme = darkColorScheme(
    primary = Palette.Green80,
    onPrimary = Palette.Green20,
    primaryContainer = Palette.Green30,
    onPrimaryContainer = Palette.Green90,
    secondary = Palette.Teal80,
    onSecondary = Palette.Teal30,
    secondaryContainer = Palette.Teal30,
    onSecondaryContainer = Palette.Teal90,
    error = Palette.Red80,
    onError = Palette.Red30,
    errorContainer = Palette.Red30,
    onErrorContainer = Palette.Red90,
    background = Palette.Neutral6,
    onBackground = Palette.Neutral90,
    surface = Palette.Neutral6,
    onSurface = Palette.Neutral90,
    surfaceVariant = Palette.NeutralVariant30,
    onSurfaceVariant = Palette.NeutralVariant80,
    surfaceContainer = Palette.Neutral12,
    outline = Palette.NeutralVariant50,
)

/** Colours for money: red for spending, green for income. */
data class MoneyColors(val expense: Color, val income: Color)

val LightMoneyColors = MoneyColors(expense = Palette.ExpenseLight, income = Palette.IncomeLight)
val DarkMoneyColors = MoneyColors(expense = Palette.ExpenseDark, income = Palette.IncomeDark)
