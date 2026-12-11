package com.darsh.expensetracker.feature.reports.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.painter
import com.darsh.expensetracker.feature.reports.domain.Breakdown
import com.darsh.expensetracker.feature.reports.domain.BreakdownLine
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A donut that explains itself (spec 10.4 item 3): each slice has its icon, name and percent beside the ring,
 * joined by a thin line, so you don't have to match colours with the list. Tapping a slice lifts it out and shows
 * it in the middle; tapping it again, or the middle, goes back to the total. [selected] is the slice's index.
 */
@Composable
internal fun LabelledDonut(
    slices: List<BreakdownLine>,
    caption: String,
    selected: Int?,
    onSelect: (Int?) -> Unit,
) {
    val total = slices.sumOf { it.paise }
    val percents = Breakdown.labelPercents(slices.map { it.paise })
    val colors = slices.map { hexColor(it.color) }
    val painters = slices.map { categoryIcon(it.icon).painter() }
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurface
    val lineColor = MaterialTheme.colorScheme.outline
    val labelStyle = TextStyle(fontSize = 11.sp, color = labelColor)
    val percentStyle = TextStyle(fontSize = 11.sp, color = labelColor, fontWeight = FontWeight.SemiBold)
    val described = slices.indices.joinToString(", ") { "${slices[it].name} ${percents[it]}%" }

    // Where each slice starts and ends, in degrees clockwise from the top.
    val bounds = run {
        var at = 0f
        slices.map { s ->
            val sweep = if (total == 0L) 0f else 360f * s.paise / total
            (at to at + sweep).also { at += sweep }
        }
    }

    Box(
        Modifier.fillMaxWidth().height(250.dp).testTag("labelled-donut")
            .semantics { contentDescription = "$caption by category: $described. Tap a slice to see it." },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier.matchParentSize().pointerInput(slices, selected) {
                detectTapGestures { p ->
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val outer = 72.dp.toPx()
                    val inner = outer * 0.62f
                    val d = p - c
                    val dist = sqrt(d.x * d.x + d.y * d.y)
                    if (dist < inner) { onSelect(null); return@detectTapGestures }
                    // Anywhere on the ring or the label side of it picks the slice in that direction.
                    val deg = ((atan2(d.y, d.x) * 180f / PI.toFloat()) + 90f + 360f) % 360f
                    val i = bounds.indexOfFirst { (a, b) -> deg >= a && deg < b }
                    if (i >= 0) onSelect(if (i == selected) null else i)
                }
            },
        ) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val outer = 72.dp.toPx()
            val ringWidth = outer * 0.38f
            val mid = outer - ringWidth / 2f
            val lift = 7.dp.toPx()
            val gap = if (slices.size > 1) 1.2f else 0f

            // The ring.
            slices.indices.forEach { i ->
                val (a, b) = bounds[i]
                val angle = ((a + b) / 2f - 90f) * PI.toFloat() / 180f
                val shift = if (i == selected) Offset(cos(angle) * lift, sin(angle) * lift) else Offset.Zero
                val alpha = if (selected == null || selected == i) 1f else 0.4f
                drawArc(
                    color = colors[i].copy(alpha = alpha),
                    startAngle = a - 90f + gap / 2f,
                    sweepAngle = (b - a - gap).coerceAtLeast(0.5f),
                    useCenter = false,
                    topLeft = c - Offset(mid, mid) + shift,
                    size = Size(mid * 2, mid * 2),
                    style = Stroke(width = ringWidth),
                )
            }

            // The labels: placed beside the ring on the slice's side, then nudged apart so none overlap.
            val rowH = 18.dp.toPx()
            val iconSize = 14.dp.toPx()
            val elbow = 10.dp.toPx()
            val labelR = outer + 14.dp.toPx()
            data class Label(val i: Int, val right: Boolean, val anchor: Offset, var y: Float)
            val labels = slices.indices.map { i ->
                val (a, b) = bounds[i]
                val angle = ((a + b) / 2f - 90f) * PI.toFloat() / 180f
                val p = c + Offset(cos(angle) * labelR, sin(angle) * labelR)
                Label(i, cos(angle) >= 0f, c + Offset(cos(angle) * (outer + 2.dp.toPx()), sin(angle) * (outer + 2.dp.toPx())), p.y)
            }
            listOf(true, false).forEach { side ->
                val group = labels.filter { it.right == side }.sortedBy { it.y }
                group.forEachIndexed { k, l -> if (k > 0) l.y = maxOf(l.y, group[k - 1].y + rowH) }
                val last = group.lastOrNull()
                if (last != null && last.y > size.height - rowH / 2f) {
                    last.y = size.height - rowH / 2f
                    for (k in group.size - 2 downTo 0) group[k].y = minOf(group[k].y, group[k + 1].y - rowH)
                }
                group.forEach { l -> l.y = l.y.coerceAtLeast(rowH / 2f) }
            }
            labels.forEach { l ->
                val alpha = if (selected == null || selected == l.i) 1f else 0.45f
                val bendX = if (l.right) c.x + labelR else c.x - labelR
                val endX = if (l.right) bendX + elbow else bendX - elbow
                drawLine(lineColor.copy(alpha = alpha), l.anchor, Offset(bendX, l.y), strokeWidth = 1.dp.toPx())
                drawLine(lineColor.copy(alpha = alpha), Offset(bendX, l.y), Offset(endX, l.y), strokeWidth = 1.dp.toPx())

                val pct = measurer.measure(" ${percents[l.i]}%", percentStyle.copy(color = labelColor.copy(alpha = alpha)))
                val room = (if (l.right) size.width - endX else endX) - iconSize - 6.dp.toPx() - pct.size.width
                val name = measurer.measure(
                    slices[l.i].name, labelStyle.copy(color = labelColor.copy(alpha = alpha)),
                    overflow = TextOverflow.Ellipsis, maxLines = 1,
                    constraints = Constraints(maxWidth = room.toInt().coerceAtLeast(1)),
                )
                val width = iconSize + 4.dp.toPx() + name.size.width + pct.size.width
                val left = if (l.right) endX + 2.dp.toPx() else endX - 2.dp.toPx() - width
                translate(left, l.y - iconSize / 2f) {
                    with(painters[l.i]) { draw(Size(iconSize, iconSize), alpha = alpha, colorFilter = ColorFilter.tint(colors[l.i])) }
                }
                val textLeft = left + iconSize + 4.dp.toPx()
                drawText(name, topLeft = Offset(textLeft, l.y - name.size.height / 2f))
                drawText(pct, topLeft = Offset(textLeft + name.size.width, l.y - pct.size.height / 2f))
            }
        }

        // The middle: the total, or the tapped slice.
        Column(Modifier.width(100.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val s = selected?.let { slices.getOrNull(it) }
            if (s == null) {
                Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Money.formatList(total), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            } else {
                Text(s.name, style = MaterialTheme.typography.labelMedium, color = colors[selected], maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text(Money.formatList(s.paise), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text("${percents[selected]}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
