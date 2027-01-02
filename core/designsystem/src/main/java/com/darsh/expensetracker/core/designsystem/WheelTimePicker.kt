package com.darsh.expensetracker.core.designsystem

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.common.MonthChoice
import java.time.YearMonth
import kotlin.math.abs

/** The sums behind the time wheels (spec 9.6b), kept apart so they can be tested. */
object WheelTime {
    /** 0..23 to (1..12, is it PM). Midnight is 12 AM and noon is 12 PM. */
    fun to12(hour24: Int): Pair<Int, Boolean> {
        val h = ((hour24 % 24) + 24) % 24
        val twelve = if (h % 12 == 0) 12 else h % 12
        return twelve to (h >= 12)
    }

    /** (1..12, is it PM) back to 0..23. */
    fun to24(hour12: Int, pm: Boolean): Int = (hour12 % 12) + if (pm) 12 else 0

    /** A wheel that goes round and round shows item `index mod count`. */
    fun wrap(index: Int, count: Int): Int = ((index % count) + count) % count

    val hours: List<String> = (1..12).map { it.toString() }
    val hours24: List<String> = (0..23).map { it.toString().padStart(2, '0') }
    val minutes: List<String> = (0..59).map { it.toString().padStart(2, '0') }
    val halves: List<String> = listOf("AM", "PM")
}

/**
 * Picks a time with scroll wheels, like the phone's own clock app: hour and minute, plus AM/PM only when
 * the phone uses 12-hour time (Darsh, 10 Dec 2026). It replaces Material's round clock face.
 * [onChange] gets the time as 0..23 and 0..59 whenever a wheel stops on a new value.
 */
@Composable
fun WheelTimePicker(
    hour: Int,
    minute: Int,
    onChange: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier,
    is24Hour: Boolean = DateFormat.is24HourFormat(LocalContext.current),
) {
    val (startHour12, startPm) = remember { WheelTime.to12(hour) }
    var hour24 by remember { mutableIntStateOf(hour) }
    var hour12 by remember { mutableIntStateOf(startHour12) }
    var min by remember { mutableIntStateOf(minute) }
    var pm by remember { mutableStateOf(startPm) }
    val send by rememberUpdatedState(onChange)
    LaunchedEffect(hour24, hour12, min, pm) { send(if (is24Hour) hour24 else WheelTime.to24(hour12, pm), min) }

    WheelFrame(modifier) {
        if (is24Hour) {
            WheelPicker(WheelTime.hours24, hour, loop = true, name = "Hour") { hour24 = it }
        } else {
            WheelPicker(WheelTime.hours, startHour12 - 1, loop = true, name = "Hour") { hour12 = it + 1 }
        }
        Text(":", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = Spacing.xs))
        WheelPicker(WheelTime.minutes, minute, loop = true, name = "Minute") { min = it }
        if (!is24Hour) {
            Box(Modifier.width(Spacing.md))
            WheelPicker(WheelTime.halves, if (startPm) 1 else 0, loop = false, name = "AM or PM") { pm = it == 1 }
        }
    }
}

/**
 * The frame around a set of wheels: a soft band behind the chosen row, and a fade at the top and bottom
 * so the wheels look round. Put [WheelPicker]s inside.
 */
@Composable
fun WheelFrame(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val row = WheelRowHeight()
    Box(modifier.fillMaxWidth().height(row * VISIBLE), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth().height(row).clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.secondaryContainer),
        )
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)
        val bg = MaterialTheme.colorScheme.surfaceContainerHigh
        Box(Modifier.fillMaxWidth().height(row * VISIBLE).background(
            Brush.verticalGradient(0f to bg, 0.3f to Color.Transparent, 0.7f to Color.Transparent, 1f to bg),
        ))
    }
}

/**
 * Month and year wheels that list only months up to [last] (spec 21.1): with its year chosen, the month wheel stops
 * at its month. [now] is this month, which the oldest year counts from. [onPicked] gets the month under the band.
 */
@Composable
fun MonthWheels(month: YearMonth, last: YearMonth, now: YearMonth, onPicked: (YearMonth) -> Unit) {
    val years = MonthChoice.years(last, now)
    val start = minOf(month, last)
    var year by remember { mutableIntStateOf(start.year.coerceIn(years.first(), years.last())) }
    var monthIndex by remember { mutableIntStateOf(start.monthValue - 1) }
    val months = MonthChoice.months(year, last)
    val pick by rememberUpdatedState(onPicked)
    LaunchedEffect(year, monthIndex, last) { pick(MonthChoice.pick(year, monthIndex, last)) }
    WheelFrame {
        // A new wheel when the list gets shorter or longer, on the same month or the last one it still has.
        key(months.size) {
            WheelPicker(months, monthIndex.coerceAtMost(months.lastIndex), loop = months.size == 12, name = "Month", widthFactor = 3.6f) { monthIndex = it }
        }
        WheelPicker(years.map { it.toString() }, years.indexOf(year), loop = false, name = "Year", widthFactor = 2.2f) { year = years[it] }
    }
}

private const val VISIBLE = 5
private const val LOOPS = 200

@Composable
private fun WheelRowHeight(): Dp = 48.dp * LocalDensity.current.fontScale.coerceIn(1f, 2f)

/**
 * One scroll wheel. Rows grow and brighten smoothly as they near the middle, instead of jumping
 * from small to big (Darsh, 10 Dec 2026). [onSelected] gets the index in [items] once the wheel stops.
 */
@Composable
fun WheelPicker(
    items: List<String>,
    initial: Int,
    loop: Boolean,
    name: String,
    widthFactor: Float = 1.6f,
    onSelected: (Int) -> Unit,
) {
    val row = WheelRowHeight()
    val count = items.size
    val total = if (loop) count * LOOPS else count
    val start = if (loop) count * (LOOPS / 2) + initial else initial
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
    val fling = rememberSnapFlingBehavior(state, SnapPosition.Center)
    val centre by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index ?: start
        }
    }
    val pick by rememberUpdatedState(onSelected)
    LaunchedEffect(centre, state.isScrollInProgress) {
        if (!state.isScrollInProgress) pick(WheelTime.wrap(centre, count))
    }
    // A light tick for each step the wheel turns (spec 12.1), not for the first layout.
    val haptics = LocalHaptics.current
    var lastCentre by remember { mutableIntStateOf(-1) }
    LaunchedEffect(centre) {
        if (lastCentre != -1 && lastCentre != centre) haptics.perform(com.darsh.expensetracker.core.common.Feel.TICK)
        lastCentre = centre
    }
    val rowPx = with(LocalDensity.current) { row.toPx() }
    LazyColumn(
        state = state,
        flingBehavior = fling,
        contentPadding = PaddingValues(vertical = row * (VISIBLE / 2)),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(row * widthFactor).height(row * VISIBLE)
            .semantics { contentDescription = name + ": " + items[WheelTime.wrap(centre, count)] },
    ) {
        items(total) { i ->
            Box(
                Modifier.height(row).fillMaxWidth().graphicsLayer {
                    // Read during drawing only, so scrolling redraws without rebuilding the rows.
                    val info = state.layoutInfo
                    val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                    val item = info.visibleItemsInfo.firstOrNull { it.index == i }
                    val near = item?.let { 1f - (abs(it.offset + it.size / 2f - mid) / (rowPx * 2f)).coerceIn(0f, 1f) } ?: 0f
                    val scale = 0.68f + 0.32f * near
                    scaleX = scale
                    scaleY = scale
                    alpha = 0.25f + 0.75f * near
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(items[i % count], style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            }
        }
    }
}
