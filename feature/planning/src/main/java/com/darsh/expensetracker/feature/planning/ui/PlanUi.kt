package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.feature.planning.domain.BudgetLevel
import com.darsh.expensetracker.feature.planning.domain.BudgetPace
import com.darsh.expensetracker.feature.planning.domain.BudgetStatus
import com.darsh.expensetracker.feature.planning.domain.PaceState
import java.time.LocalDate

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

/**
 * A rounded progress bar, filled to [fraction] (0 to 1). With [paceFraction], a thin upright tick marks where an even
 * pace through the month would be today (spec 14.1).
 */
@Composable
internal fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier, paceFraction: Float? = null) {
    val tick = MaterialTheme.colorScheme.onSurface
    Box(
        modifier.fillMaxWidth().height(if (paceFraction != null) 16.dp else 10.dp).drawWithContent {
            drawContent()
            if (paceFraction != null) {
                val w = 2.dp.toPx()
                val x = (size.width * paceFraction.coerceIn(0f, 1f) - w / 2).coerceIn(0f, size.width - w)
                drawRect(tick, topLeft = Offset(x, 0f), size = Size(w, size.height))
            }
        },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(RoundedCornerShape(5.dp)).background(color))
        }
    }
}

/** A budget bar with its pace tick for [today] (spec 14.1). */
@Composable
internal fun BudgetBar(s: BudgetStatus, today: LocalDate, modifier: Modifier = Modifier) {
    ProgressBar(s.fraction, levelColor(s.level), modifier, paceFraction = BudgetPace.fraction(s.limitPaise, today))
}

/** "₹1,200 under pace" in green, "₹800 ahead of pace" in amber, or "On pace" (spec 14.1). Nothing when there's no line. */
@Composable
internal fun PaceText(s: BudgetStatus, today: LocalDate, style: TextStyle = MaterialTheme.typography.bodySmall) {
    val line = BudgetPace.line(s.limitPaise, s.spentPaise, today) ?: return
    Text(
        line.text,
        style = style,
        color = when (line.state) {
            PaceState.UNDER -> AppTheme.money.income
            PaceState.AHEAD -> Amber
            PaceState.ON -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.testTag("budget-pace"),
    )
}

/** "₹5,000 + ₹1,200 carried = ₹6,200" under a budget with carry-over (spec 14.2). Nothing when nothing carried. */
@Composable
internal fun CarryText(s: BudgetStatus, style: TextStyle = MaterialTheme.typography.bodySmall) {
    val text = com.darsh.expensetracker.feature.planning.domain.Budgets.carryText(s) ?: return
    Text(text, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("budget-carry"))
}
