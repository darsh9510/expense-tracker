package com.darsh.expensetracker.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Text styles (spec 9.6b, D-30). One font comes with the app: Inter, a clean modern font in the same
 * family of looks as Apple's and Samsung's own (free, SIL Open Font License, see docs/licenses).
 * Its one file holds every weight and two cuts: "text" for normal sizes and "display", a tighter cut
 * for headings and big amounts. Sizes are in "sp", which grow with the phone's font size setting.
 */
@OptIn(ExperimentalTextApi::class)
private fun inter(opticalSize: Float) = FontFamily(
    listOf(400, 500, 600, 700).map { w ->
        Font(
            R.font.inter,
            FontWeight(w),
            variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.Setting("opsz", opticalSize)),
        )
    },
)

val InterText: FontFamily = inter(14f)
val InterDisplay: FontFamily = inter(32f)

private fun TextStyle.heading(weight: FontWeight, spacing: Double = -0.01) =
    copy(fontFamily = InterDisplay, fontWeight = weight, letterSpacing = spacing.em)

private fun TextStyle.body(weight: FontWeight = FontWeight.Normal) = copy(fontFamily = InterText, fontWeight = weight, letterSpacing = 0.em)

val AppTypography: Typography = Typography().run {
    copy(
        displayLarge = displayLarge.heading(FontWeight.SemiBold, -0.02),
        displayMedium = displayMedium.heading(FontWeight.SemiBold, -0.02),
        displaySmall = displaySmall.heading(FontWeight.SemiBold, -0.02),
        headlineLarge = headlineLarge.heading(FontWeight.SemiBold, -0.02),
        headlineMedium = headlineMedium.heading(FontWeight.SemiBold, -0.02),
        headlineSmall = headlineSmall.heading(FontWeight.SemiBold),
        titleLarge = titleLarge.heading(FontWeight.SemiBold),
        // Clear steps between sizes (Darsh, 23 Dec 2026: "all the fonts are the same size"): a row's name is a
        // little bigger and bolder than the line explaining it, so you can tell them apart at a glance.
        titleMedium = titleMedium.body(FontWeight.SemiBold).copy(fontSize = 18.sp, lineHeight = 24.sp),
        titleSmall = titleSmall.body(FontWeight.SemiBold).copy(fontSize = 15.sp, lineHeight = 20.sp),
        bodyLarge = bodyLarge.body(FontWeight.Medium),
        bodyMedium = bodyMedium.body().copy(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = bodySmall.body().copy(fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = labelLarge.body(FontWeight.SemiBold),
        labelMedium = labelMedium.body(FontWeight.Medium),
        labelSmall = labelSmall.body(FontWeight.Medium),
    )
}
