package com.darsh.expensetracker.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em

/**
 * Text styles for look C (spec 9.6b). Two fonts come with the app (both free, SIL Open Font License,
 * see docs/licenses): Space Grotesk for headings and big amounts, Manrope for everything else.
 * Each font file holds every weight, so one file per font is enough.
 * Sizes are in "sp", which grow with the phone's font size setting.
 */
@OptIn(ExperimentalTextApi::class)
private fun family(res: Int, vararg weights: Int) = FontFamily(
    weights.map { w -> Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))) },
)

val Manrope: FontFamily = family(R.font.manrope, 400, 500, 600, 700, 800)
val SpaceGrotesk: FontFamily = family(R.font.space_grotesk, 400, 500, 600, 700)

private fun TextStyle.heading(weight: FontWeight, spacing: Double = -0.01) =
    copy(fontFamily = SpaceGrotesk, fontWeight = weight, letterSpacing = spacing.em)

private fun TextStyle.body(weight: FontWeight = FontWeight.Normal) = copy(fontFamily = Manrope, fontWeight = weight)

val AppTypography: Typography = Typography().run {
    copy(
        displayLarge = displayLarge.heading(FontWeight.SemiBold, -0.03),
        displayMedium = displayMedium.heading(FontWeight.SemiBold, -0.03),
        displaySmall = displaySmall.heading(FontWeight.SemiBold, -0.02),
        headlineLarge = headlineLarge.heading(FontWeight.SemiBold, -0.02),
        headlineMedium = headlineMedium.heading(FontWeight.SemiBold, -0.02),
        headlineSmall = headlineSmall.heading(FontWeight.SemiBold),
        titleLarge = titleLarge.heading(FontWeight.SemiBold),
        titleMedium = titleMedium.heading(FontWeight.SemiBold, 0.0),
        titleSmall = titleSmall.heading(FontWeight.SemiBold, 0.0),
        bodyLarge = bodyLarge.body(FontWeight.Medium),
        bodyMedium = bodyMedium.body(FontWeight.Medium),
        bodySmall = bodySmall.body(FontWeight.Medium),
        labelLarge = labelLarge.body(FontWeight.Bold),
        labelMedium = labelMedium.body(FontWeight.Bold),
        labelSmall = labelSmall.body(FontWeight.Bold),
    )
}
