package com.darsh.expensetracker.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight

/**
 * Text styles. Based on the Material defaults (the phone's own font), with bolder headings.
 * Sizes are in "sp", which grow with the phone's font size setting.
 */
val AppTypography: Typography = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}
