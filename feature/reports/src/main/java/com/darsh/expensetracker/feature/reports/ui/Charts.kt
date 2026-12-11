package com.darsh.expensetracker.feature.reports.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.feature.reports.domain.ReportFormat
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.ColumnCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.LineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.patrykandpatrick.vico.compose.pie.PieChart
import com.patrykandpatrick.vico.compose.pie.PieChartHost
import com.patrykandpatrick.vico.compose.pie.PieSize
import com.patrykandpatrick.vico.compose.pie.data.PieChartModel
import com.patrykandpatrick.vico.compose.pie.rememberPieChart

/** A category's colour from its "#RRGGBB" text. */
internal fun hexColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)

/** A category's icon from its stored name. */
internal fun categoryIcon(name: String): AppIcon = AppIcon.entries.firstOrNull { it.name == name } ?: AppIcon.Category

/** Charts use the app's colours, in light and dark mode. */
@Composable
internal fun ChartTheme(content: @Composable () -> Unit) = ProvideVicoTheme(rememberM3VicoTheme(), content)

/** A donut of [values] (paise) in [colors], with [centre] text in the middle (spec 5.2). */
@Composable
internal fun Donut(values: List<Long>, colors: List<Color>, centre: String, caption: String, size: Dp = 200.dp) {
    val chart = rememberPieChart(
        sliceProvider = PieChart.SliceProvider.series(colors.map { PieChart.Slice(fill = Fill(it)) }),
        spacing = 2.dp,
        outerSize = PieSize.Outer.fixed(size),
        innerSize = PieSize.Inner.fixed(size * 0.62f),
    )
    val model = remember(values) { PieChartModel.build(*values.map { it.toFloat() }.toTypedArray()) }
    Box(Modifier.fillMaxWidth().height(size), contentAlignment = Alignment.Center) {
        ChartTheme { PieChartHost(chart, model, Modifier.size(size)) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(centre, style = MaterialTheme.typography.titleLarge)
        }
    }
}

/**
 * Bars of [seriesValues] (each a list of paise, one value per bar), with [labels] under them. A bar of 0 is not drawn.
 * The last bar is drawn lighter when [lastIsCurrent]. [average] draws a line across. Tapping a bar's slot calls [onTap].
 */
@Composable
internal fun Bars(
    seriesValues: List<List<Long>>,
    colors: List<Color>,
    labels: List<String>,
    lastIsCurrent: Boolean,
    average: Long? = null,
    onTap: ((Int) -> Unit)? = null,
    /** Amounts on top of each bar. Off when bars are too narrow to hold them; the screen shows them below instead. */
    amountsOnBars: Boolean = true,
) {
    val count = labels.size
    val columns = colors.map { color ->
        rememberLineComponent(Fill(color), 14.dp, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)) to
            rememberLineComponent(Fill(color.copy(alpha = 0.45f)), 14.dp, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
    }
    val provider = remember(columns, lastIsCurrent, count) {
        object : ColumnCartesianLayer.ColumnProvider {
            override fun getColumn(entry: ColumnCartesianLayerModel.Entry, extraStore: ExtraStore): LineComponent {
                val (full, light) = columns[entry.seriesIndex % columns.size]
                return if (lastIsCurrent && entry.x.toInt() == count - 1) light else full
            }

            override fun getWidestSeriesColumn(seriesKey: Any, seriesIndex: Int, extraStore: ExtraStore): LineComponent =
                columns[seriesIndex % columns.size].first
        }
    }
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dataLabel = rememberTextComponent(style = TextStyle(color = labelColor, fontSize = 10.sp))
    val moneyLabel = remember { CartesianValueFormatter { _, value, _ -> if (value <= 0.0) " " else ReportFormat.compact(Math.round(value * 100)) } }
    val xLabel = remember(labels) { CartesianValueFormatter { _, value, _ -> labels.getOrElse(value.toInt()) { " " } } }
    val lineColor = MaterialTheme.colorScheme.outline
    val averageLine = rememberLineComponent(Fill(lineColor), 1.dp)
    val averageText = rememberTextComponent(style = TextStyle(color = labelColor, fontSize = 10.sp))
    val decorations = remember(average, averageLine, averageText) {
        if (average == null || average <= 0) emptyList()
        else listOf(HorizontalLine(y = { average / 100.0 }, line = averageLine, labelComponent = averageText, label = { "Average " + Money.formatList(average) }))
    }
    val chart = rememberCartesianChart(
        rememberColumnCartesianLayer(columnProvider = provider, dataLabel = if (amountsOnBars) dataLabel else null, dataLabelValueFormatter = moneyLabel),
        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = xLabel, guideline = null),
        decorations = decorations,
    )
    val model = remember(seriesValues) {
        CartesianChartModel(ColumnCartesianLayerModel.build { seriesValues.forEach { s -> series(s.map { it / 100.0 }) } })
    }
    Box(Modifier.fillMaxWidth().height(220.dp)) {
        ChartTheme {
            CartesianChartHost(chart, model, Modifier.fillMaxSize(), scrollState = rememberVicoScrollState(scrollEnabled = false))
        }
        if (onTap != null && count > 0) {
            // One invisible tap target per bar, side by side across the chart.
            Row(Modifier.fillMaxSize()) {
                repeat(count) { i ->
                    // Named for TalkBack (spec 9.6): "Open Nov", read from the bar's label.
                    Box(Modifier.weight(1f).fillMaxSize().clickable(onClickLabel = "Open") { onTap(i) }
                        .semantics { contentDescription = "Open " + labels.getOrElse(i) { "bar ${i + 1}" } })
                }
            }
        }
    }
}

/** A line through [values] (paise), with [labels] under the points and short amounts up the side (spec 5.7). */
@Composable
internal fun Line(values: List<Long>, labels: List<String>, color: Color) {
    val xLabel = remember(labels) { CartesianValueFormatter { _, value, _ -> labels.getOrElse(value.toInt()) { " " } } }
    val yLabel = remember { CartesianValueFormatter { _, value, _ -> ReportFormat.compact(Math.round(value * 100)) } }
    val chart = rememberCartesianChart(
        rememberLineCartesianLayer(
            LineCartesianLayer.LineProvider.series(LineCartesianLayer.rememberLine(LineCartesianLayer.LineFill.single(Fill(color)))),
        ),
        startAxis = VerticalAxis.rememberStart(valueFormatter = yLabel),
        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = xLabel, guideline = null),
    )
    val model = remember(values) { CartesianChartModel(LineCartesianLayerModel.build { series(values.map { it / 100.0 }) }) }
    Box(Modifier.fillMaxWidth().height(200.dp)) {
        ChartTheme { CartesianChartHost(chart, model, Modifier.fillMaxSize(), scrollState = rememberVicoScrollState(scrollEnabled = false)) }
    }
}
