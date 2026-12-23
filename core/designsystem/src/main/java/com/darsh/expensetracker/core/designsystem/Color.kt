package com.darsh.expensetracker.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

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

/** The colours one colour theme gives the app: a ready-made [Accent] or your own ([OwnColour], spec 20.1). */
data class AccentColors(
    val dark: Color,
    val light: Color,
    val darkTint: Color,
    val lightTint: Color,
    val soft: Color,
    val heroDarkTop: Color,
    val heroDarkBottom: Color,
    val heroLightTop: Color,
    val heroLightBottom: Color,
    /** The bright colour on the dark hero card. */
    val heroAccent: Color,
)

/**
 * The main colour, picked in Settings > Look (D-31). It colours buttons, chosen chips, the + button and
 * the hero card. Money keeps its own colours whatever is picked: red for spending, green for income.
 */
enum class Accent(
    val key: String,
    val label: String,
    val dark: Color,
    val light: Color,
    /** Soft fills behind chosen chips and rows. */
    val darkTint: Color,
    val lightTint: Color,
    /** Pale text on deep fills. */
    val soft: Color,
    val heroDarkTop: Color,
    val heroDarkBottom: Color,
    val heroLightTop: Color,
    val heroLightBottom: Color,
) {
    MINT(
        "mint", "Mint", Palette.Mint, Palette.Forest, Palette.MintTint, Palette.ForestTint, Palette.MintSoft,
        Palette.HeroDarkTop, Palette.HeroDarkBottom, Palette.HeroLightTop, Palette.HeroLightBottom,
    ),
    OCEAN(
        "ocean", "Ocean", Color(0xFF7AB8FF), Color(0xFF1F5FBF), Color(0xFF1C2A3D), Color(0xFFDCE8FB), Color(0xFFA9CBF5),
        Color(0xFF1B2738), Color(0xFF141C28), Color(0xFF173A6B), Color(0xFF0F2748),
    ),
    VIOLET(
        "violet", "Violet", Color(0xFFB9A4FF), Color(0xFF5B3FD0), Color(0xFF2A2440), Color(0xFFE7E0FB), Color(0xFFCFC2FF),
        Color(0xFF251F38), Color(0xFF1A1628), Color(0xFF3A2A7A), Color(0xFF271C55),
    ),
    GOLD(
        "gold", "Gold", Color(0xFFF5C26B), Color(0xFF8A5A00), Color(0xFF3A2E17), Color(0xFFFBEBCB), Color(0xFFF3D9A6),
        Color(0xFF2F2617), Color(0xFF211B10), Color(0xFF5A3D08), Color(0xFF3D2905),
    ),
    GRAPHITE(
        "graphite", "Graphite", Palette.NightInk, Palette.Ink, Palette.NightHighest, Palette.PaperHighest, Color(0xFFB8BEC8),
        Color(0xFF1F2329), Color(0xFF16191E), Color(0xFF2A2F36), Color(0xFF1A1D22),
    ),
    ;

    val colors: AccentColors get() = AccentColors(
        dark, light, darkTint, lightTint, soft, heroDarkTop, heroDarkBottom, heroLightTop, heroLightBottom,
        heroAccent = if (this == GRAPHITE) Palette.NightInk else dark,
    )

    companion object {
        fun of(key: String): Accent = entries.firstOrNull { it.key == key } ?: OCEAN
    }
}

/**
 * Your own colour theme (spec 20.1): one colour, picked with a rainbow slider (hue, 0 to 360) and how strong it is
 * (0 to 100). Every other shade is worked out from it, and the bright and deep shades are nudged until text on them
 * passes the readability rule (contrast 4.5), so no pick can make the app hard to read.
 */
object OwnColour {
    const val KEY = "custom"
    const val DEFAULT = "200,70"

    data class Pick(val hue: Int, val strength: Int) {
        fun encode() = "$hue,$strength"
    }

    fun decode(text: String): Pick {
        val p = text.split(',').mapNotNull { it.trim().toIntOrNull() }
        return if (p.size == 2) Pick(p[0].mod(360), p[1].coerceIn(0, 100)) else decode(DEFAULT)
    }

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return maxOf(la, lb) / minOf(la, lb)
    }

    private fun hsl(h: Int, s: Float, l: Float) = Color.hsl(h.toFloat(), s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))

    /** The lightness closest to [start] at which [text] on the colour reads well, moving [step] each try. */
    private fun readable(h: Int, s: Float, start: Float, step: Float, text: Color, also: Color? = null): Color {
        var l = start
        while (l in 0f..1f) {
            val c = hsl(h, s, l)
            if (contrast(c, text) >= 4.6f && (also == null || contrast(c, also) >= 4.6f)) return c
            l += step
        }
        return hsl(h, s, if (step > 0) 1f else 0f)
    }

    fun colors(pick: Pick): AccentColors {
        val h = pick.hue
        val s = 0.15f + 0.8f * pick.strength / 100f
        // Bright enough for dark text on it, and to read as a heading on the dark page.
        val dark = readable(h, s, 0.70f, 0.02f, Palette.Night, DarkColors.surface)
        // Deep enough for white text on it, and to read as a heading on the light page.
        val light = readable(h, s, 0.40f, -0.02f, Color.White, LightColors.surface)
        // Hero cards: light text reads on both (pale ink in dark, white in light).
        val heroDarkTop = readable(h, s * 0.35f, 0.15f, -0.01f, Palette.NightInk)
        val heroLightTop = readable(h, s * 0.6f, 0.28f, -0.02f, Color.White)
        return AccentColors(
            dark = dark,
            light = light,
            darkTint = hsl(h, s * 0.35f, 0.18f),
            lightTint = hsl(h, s * 0.6f, 0.91f),
            soft = readable(h, s * 0.6f, 0.80f, 0.02f, heroDarkTop, heroLightTop),
            heroDarkTop = heroDarkTop,
            heroDarkBottom = hsl(h, s * 0.35f, 0.11f),
            heroLightTop = heroLightTop,
            heroLightBottom = hsl(h, s * 0.6f, 0.20f),
            heroAccent = dark,
        )
    }

    /** The colours for the saved choice: a ready-made colour, or your own when [key] is [KEY]. */
    fun forChoice(key: String, own: String): AccentColors = if (key == KEY) colors(decode(own)) else Accent.of(key).colors
}

fun darkColors(accent: Accent): ColorScheme = darkColors(accent.colors)
fun lightColors(accent: Accent): ColorScheme = lightColors(accent.colors)
fun lookColors(accent: Accent, dark: Boolean): LookColors = lookColors(accent.colors, dark)

fun darkColors(accent: AccentColors): ColorScheme = DarkColors.copy(
    primary = accent.dark,
    onPrimary = Palette.Night,
    primaryContainer = accent.darkTint,
    onPrimaryContainer = accent.soft,
    secondary = accent.soft,
    secondaryContainer = accent.darkTint,
    onSecondaryContainer = accent.soft,
    surfaceTint = accent.dark,
)

fun lightColors(accent: AccentColors): ColorScheme = LightColors.copy(
    primary = accent.light,
    onPrimary = Color.White,
    primaryContainer = accent.lightTint,
    onPrimaryContainer = accent.heroLightBottom,
    secondaryContainer = accent.lightTint,
    onSecondaryContainer = accent.heroLightBottom,
    surfaceTint = accent.light,
)

fun lookColors(accent: AccentColors, dark: Boolean): LookColors = (if (dark) DarkLookColors else LightLookColors).copy(
    heroTop = if (dark) accent.heroDarkTop else accent.heroLightTop,
    heroBottom = if (dark) accent.heroDarkBottom else accent.heroLightBottom,
    onHeroSoft = accent.soft,
    heroAccent = accent.heroAccent,
)

/**
 * "From your wallpaper" (spec 17.6): the app's main colours come from the phone's wallpaper (Material You). It's one
 * more value of the colour setting, next to the [Accent]s. Phones before Android 12 can't share wallpaper colours, so
 * there the choice is hidden and a saved value falls back to the default colour.
 */
object Wallpaper {
    const val KEY = "wallpaper"
    /** Android 12, the first with wallpaper colours. */
    const val FIRST_SDK = 31

    fun offered(sdk: Int): Boolean = sdk >= FIRST_SDK

    fun inUse(choice: String, sdk: Int): Boolean = choice == KEY && offered(sdk)
}

/**
 * The hero card's colours taken from a wallpaper colour scheme (spec 17.6). Money colours (the hero's spending red)
 * keep their meaning.
 */
fun wallpaperLook(scheme: ColorScheme, dark: Boolean): LookColors = (if (dark) DarkLookColors else LightLookColors).copy(
    heroTop = scheme.primaryContainer,
    heroBottom = scheme.secondaryContainer,
    onHero = scheme.onPrimaryContainer,
    onHeroSoft = scheme.onPrimaryContainer.copy(alpha = 0.8f),
    heroAccent = scheme.onPrimaryContainer,
)
