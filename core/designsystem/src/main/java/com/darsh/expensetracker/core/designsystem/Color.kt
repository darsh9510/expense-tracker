package com.darsh.expensetracker.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The app's colours: look C, "dark and premium" (spec 9.6b, chosen by Darsh on 10 Dec 2026).
 * A near-black background with soft grey cards, mint for the main colour and amber as a second accent.
 * A light version with the same mint and amber stays available in Settings.
 * Wallpaper colours (Material You) are deliberately not used, so red always means spending
 * and green always means income.
 */
internal object Palette {
    // Dark
    val Night = Color(0xFF0D0F12)
    val NightLowest = Color(0xFF0A0C0E)
    val NightLow = Color(0xFF121519)
    val NightCard = Color(0xFF171A1F)
    val NightHigh = Color(0xFF1D2127)
    val NightHighest = Color(0xFF23272E)
    val NightBright = Color(0xFF2A2E35)
    val NightLine = Color(0xFF2A2E35)
    val NightOutline = Color(0xFF4A505A)
    val NightInk = Color(0xFFF3F4F6)
    val NightSub = Color(0xFF9AA1AC)
    val Mint = Color(0xFF7EE2A8)
    val MintDeep = Color(0xFF1E3A2C)
    val MintPale = Color(0xFFB8F3CF)
    val MintSoft = Color(0xFFA7D9BF)
    val MintTint = Color(0xFF23302A)
    val Amber = Color(0xFFF5B54A)
    val AmberDeep = Color(0xFF4A3510)
    val AmberPale = Color(0xFFFFDDA3)
    val Coral = Color(0xFFFF8A7A)
    val CoralDeep = Color(0xFF5C1A12)
    val CoralPale = Color(0xFFFFDAD4)

    // Light
    val Paper = Color(0xFFF4F5F2)
    val PaperLow = Color(0xFFFAFBF9)
    val PaperHigh = Color(0xFFECEEEA)
    val PaperHighest = Color(0xFFE4E7E2)
    val PaperLine = Color(0xFFDDE1DB)
    val PaperOutline = Color(0xFF7A818A)
    val Ink = Color(0xFF14171A)
    val InkSub = Color(0xFF545B64)
    val Forest = Color(0xFF14744A)
    val ForestPale = Color(0xFFCDEFD9)
    val ForestTint = Color(0xFFD9EFE1)
    val ForestDark = Color(0xFF0B3A23)
    val Sage = Color(0xFF3E6A53)
    val Ochre = Color(0xFF8F5A00)
    val OchrePale = Color(0xFFFFE2B0)
    val OchreDark = Color(0xFF2E1C00)
    val Brick = Color(0xFFBA2D1F)
    val BrickPale = Color(0xFFFFDAD4)
    val BrickDark = Color(0xFF410002)

    // The hero card at the top of Home: deep green in both looks.
    val HeroDarkTop = Color(0xFF1F2D26)
    val HeroDarkBottom = Color(0xFF151E1A)
    val HeroLightTop = Color(0xFF15402F)
    val HeroLightBottom = Color(0xFF0E2C21)
}

val LightColors: ColorScheme = lightColorScheme(
    primary = Palette.Forest,
    onPrimary = Color.White,
    primaryContainer = Palette.ForestPale,
    onPrimaryContainer = Palette.ForestDark,
    secondary = Palette.Sage,
    onSecondary = Color.White,
    secondaryContainer = Palette.ForestTint,
    onSecondaryContainer = Palette.ForestDark,
    tertiary = Palette.Ochre,
    onTertiary = Color.White,
    tertiaryContainer = Palette.OchrePale,
    onTertiaryContainer = Palette.OchreDark,
    error = Palette.Brick,
    onError = Color.White,
    errorContainer = Palette.BrickPale,
    onErrorContainer = Palette.BrickDark,
    background = Palette.Paper,
    onBackground = Palette.Ink,
    surface = Palette.Paper,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.PaperHigh,
    onSurfaceVariant = Palette.InkSub,
    surfaceTint = Palette.Forest,
    surfaceBright = Color.White,
    surfaceDim = Palette.PaperHighest,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Palette.PaperLow,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Palette.PaperHigh,
    surfaceContainerHighest = Palette.PaperHighest,
    outline = Palette.PaperOutline,
    outlineVariant = Palette.PaperLine,
)

val DarkColors: ColorScheme = darkColorScheme(
    primary = Palette.Mint,
    onPrimary = Palette.Night,
    primaryContainer = Palette.MintDeep,
    onPrimaryContainer = Palette.MintPale,
    secondary = Palette.MintSoft,
    onSecondary = Palette.Night,
    secondaryContainer = Palette.MintTint,
    onSecondaryContainer = Palette.MintPale,
    tertiary = Palette.Amber,
    onTertiary = Palette.Night,
    tertiaryContainer = Palette.AmberDeep,
    onTertiaryContainer = Palette.AmberPale,
    error = Palette.Coral,
    onError = Palette.Night,
    errorContainer = Palette.CoralDeep,
    onErrorContainer = Palette.CoralPale,
    background = Palette.Night,
    onBackground = Palette.NightInk,
    surface = Palette.Night,
    onSurface = Palette.NightInk,
    surfaceVariant = Palette.NightHighest,
    onSurfaceVariant = Palette.NightSub,
    surfaceTint = Palette.Mint,
    surfaceBright = Palette.NightBright,
    surfaceDim = Palette.Night,
    surfaceContainerLowest = Palette.NightLowest,
    surfaceContainerLow = Palette.NightLow,
    surfaceContainer = Palette.NightCard,
    surfaceContainerHigh = Palette.NightHigh,
    surfaceContainerHighest = Palette.NightHighest,
    outline = Palette.NightOutline,
    outlineVariant = Palette.NightLine,
)

/** Colours for money: red for spending, green for income. */
data class MoneyColors(val expense: Color, val income: Color)

val LightMoneyColors = MoneyColors(expense = Palette.Brick, income = Palette.Forest)
val DarkMoneyColors = MoneyColors(expense = Palette.Coral, income = Palette.Mint)

/**
 * The few colours Material's scheme has no place for: the hero card on Home (a deep green
 * in both looks, with light text), and the amber accent used for warnings and highlights.
 */
data class LookColors(
    val heroTop: Color,
    val heroBottom: Color,
    val onHero: Color,
    val onHeroSoft: Color,
    val heroAccent: Color,
    val heroSpend: Color,
    val accent2: Color,
)

val LightLookColors = LookColors(
    heroTop = Palette.HeroLightTop,
    heroBottom = Palette.HeroLightBottom,
    onHero = Color.White,
    onHeroSoft = Palette.MintSoft,
    heroAccent = Palette.Mint,
    heroSpend = Palette.Coral,
    accent2 = Palette.Ochre,
)

val DarkLookColors = LookColors(
    heroTop = Palette.HeroDarkTop,
    heroBottom = Palette.HeroDarkBottom,
    onHero = Palette.NightInk,
    onHeroSoft = Palette.MintSoft,
    heroAccent = Palette.Mint,
    heroSpend = Palette.Coral,
    accent2 = Palette.Amber,
)
