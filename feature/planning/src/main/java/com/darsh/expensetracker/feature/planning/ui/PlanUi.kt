package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.feature.planning.domain.BudgetLevel

internal val Amber = Color(0xFFF59E0B)

internal fun hexColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)

internal fun iconByName(name: String): AppIcon = AppIcon.entries.firstOrNull { it.name == name } ?: AppIcon.Category

@Composable
internal fun levelColor(level: BudgetLevel): Color = when (level) {
    BudgetLevel.OK -> AppTheme.money.income
    BudgetLevel.WARNING -> Amber
    BudgetLevel.OVER -> AppTheme.money.expense
}

/** A rounded progress bar, filled to [fraction] (0 to 1). */
@Composable
internal fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(RoundedCornerShape(5.dp)).background(color))
    }
}
