package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp

/**
 * A bottom-bar tab name that always stays on one line. On a narrow screen it shrinks a little
 * instead of breaking "Transactions" over two lines (issue #15).
 */
@Composable
fun NavLabel(text: String, modifier: Modifier = Modifier, bold: Boolean = false, onTextLayout: (TextLayoutResult) -> Unit = {}) {
    val color = LocalContentColor.current
    BasicText(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium.copy(
            color = color,
            textAlign = TextAlign.Center,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        ),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize, stepSize = 0.5.sp),
        onTextLayout = onTextLayout,
    )
}
