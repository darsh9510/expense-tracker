package com.darsh.expensetracker.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.darsh.expensetracker.MainActivity
import com.darsh.expensetracker.R
import com.darsh.expensetracker.quickadd.QuickAddActivity
import dagger.hilt.android.EntryPointAccessors

/**
 * The home screen widget (spec 9.2): today's spending, and in the medium size this month's spending
 * and safe to spend, with a + that opens quick add (9.1). Follows the phone's light or dark mode.
 */
abstract class MoneyWidget(private val medium: Boolean) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).widgetData()
        val numbers = runCatching { data.load() }.getOrDefault(WidgetNumbers.EMPTY)
        val hide = runCatching { data.hideAmounts() }.getOrDefault(false)
        provideContent { Content(context, numbers, hide, medium) }
    }
}

class SmallMoneyWidget : MoneyWidget(medium = false)
class MediumMoneyWidget : MoneyWidget(medium = true)

class SmallMoneyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallMoneyWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); Widgets.started(context) }
}

class MediumMoneyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MediumMoneyWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); Widgets.started(context) }
}

/** The app's dark and light colours (D-29, D-32). */
private object WidgetColors {
    val background = ColorProvider(day = Color(0xFFF7F8FA), night = Color(0xFF161A22))
    val text = ColorProvider(day = Color(0xFF12151B), night = Color(0xFFF2F4F8))
    val muted = ColorProvider(day = Color(0xFF5B6472), night = Color(0xFF9AA4B2))
    val good = ColorProvider(day = Color(0xFF14744A), night = Color(0xFF7EE2A8))
    val bad = ColorProvider(day = Color(0xFFC62828), night = Color(0xFFFF8A80))
    val accent = ColorProvider(day = Color(0xFF0B6FA4), night = Color(0xFF5CC8FF))
}

@Composable
private fun Content(context: Context, n: WidgetNumbers, hide: Boolean, medium: Boolean) {
    Row(
        GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(WidgetColors.background)
            .clickable(actionStartActivity<MainActivity>()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(GlanceModifier.defaultWeight()) {
            if (!n.hasAccounts) {
                Text(WidgetText.lines(n, hide).first(), style = TextStyle(color = WidgetColors.text, fontSize = 14.sp))
            } else {
                Text("Spent today", style = TextStyle(color = WidgetColors.muted, fontSize = 12.sp))
                Text(WidgetText.amount(n.todayPaise, hide), style = TextStyle(color = WidgetColors.text, fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                if (medium) {
                    Spacer(GlanceModifier.height(8.dp))
                    Row {
                        Column(GlanceModifier.defaultWeight()) {
                            Text("This month", style = TextStyle(color = WidgetColors.muted, fontSize = 12.sp))
                            Text(WidgetText.amount(n.monthPaise, hide), style = TextStyle(color = WidgetColors.text, fontSize = 16.sp, fontWeight = FontWeight.Medium), maxLines = 1)
                        }
                        Spacer(GlanceModifier.width(8.dp))
                        n.safePaise?.let { safe ->
                            Column(GlanceModifier.defaultWeight()) {
                                Text("Safe to spend", style = TextStyle(color = WidgetColors.muted, fontSize = 12.sp))
                                Text(
                                    WidgetText.amount(safe, hide),
                                    style = TextStyle(color = if (safe < 0 && !hide) WidgetColors.bad else WidgetColors.good, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(GlanceModifier.width(8.dp))
        Box(
            GlanceModifier.size(44.dp).cornerRadius(22.dp).background(WidgetColors.accent)
                .clickable(actionStartActivity(QuickAddActivity.intent(context))),
            contentAlignment = Alignment.Center,
        ) {
            Image(ImageProvider(R.drawable.ic_widget_add), contentDescription = "Add expense", modifier = GlanceModifier.size(24.dp))
        }
    }
}

/** Redraws the widgets: after changes, just after midnight, and when the first one is added (spec 9.2). */
object Widgets {
    suspend fun any(context: Context): Boolean {
        val m = GlanceAppWidgetManager(context)
        return m.getGlanceIds(SmallMoneyWidget::class.java).isNotEmpty() || m.getGlanceIds(MediumMoneyWidget::class.java).isNotEmpty()
    }

    suspend fun updateAll(context: Context) {
        SmallMoneyWidget().updateAll(context)
        MediumMoneyWidget().updateAll(context)
    }

    /** A widget was added: book the midnight redraw. */
    fun started(context: Context) = WidgetMidnight.book(context)
}
