package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A small line of values, oldest on the left (spec 13.1: an account's balance month by month). The [picked] point
 * gets a dot, and a tap picks the nearest point. [description] is what TalkBack reads.
 */
@Composable
fun BalanceLine(
    values: List<Long>,
    picked: Int?,
    onPick: (Int) -> Unit,
    color: Color,
    description: String,
    modifier: Modifier = Modifier,
) {
    if (values.size < 2) return
    val min = values.min()
    val max = values.max()
    val span = (max - min).takeIf { it > 0 } ?: 1L
    Canvas(
        modifier.fillMaxWidth().height(96.dp)
            .semantics { contentDescription = description }
            .pointerInput(values.size) {
                detectTapGestures { at -> onPick(((at.x / size.width) * (values.size - 1) + 0.5f).toInt().coerceIn(0, values.lastIndex)) }
            },
    ) {
        val pad = 6.dp.toPx()
        fun point(i: Int) = Offset(
            pad + (size.width - 2 * pad) * i / (values.size - 1),
            pad + (size.height - 2 * pad) * (1f - (values[i] - min).toFloat() / span),
        )
        val path = Path().apply {
            moveTo(point(0).x, point(0).y)
            for (i in 1..values.lastIndex) lineTo(point(i).x, point(i).y)
        }
        drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        val dot = picked ?: values.lastIndex
        drawCircle(color, radius = 5.dp.toPx(), center = point(dot))
    }
}
