package com.darsh.expensetracker.widget

import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.actionRunCallback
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
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.LocalSize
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
import androidx.glance.layout.fillMaxWidth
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
 * The home screen widget (spec 9.2, D-46) in three sizes:
 * - small: today's spending and a + that opens quick add (9.1);
 * - medium: also this month's spending and safe to spend;
 * - large: also each account's balance. A medium one stretched tall shows the accounts too.
 * The background can be solid, see-through or clear (Settings > Widget). Follows the phone's light or dark mode.
 */
abstract class MoneyWidget(private val size: WidgetSize) : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).widgetData()
        val numbers = runCatching { data.load() }.getOrDefault(WidgetNumbers.EMPTY)
        val hide = runCatching { data.hideAmounts() }.getOrDefault(false)
        val background = runCatching { data.background() }.getOrDefault(WidgetBackground.SOLID)
        provideContent {
            // Stretched tall enough, a medium widget lists the accounts too.
            val shown = if (size == WidgetSize.MEDIUM && LocalSize.current.height >= 200.dp) WidgetSize.LARGE else size
            Content(context, numbers, hide, shown, background)
        }
    }
}

enum class WidgetSize { SMALL, MEDIUM, LARGE }

class SmallMoneyWidget : MoneyWidget(WidgetSize.SMALL)
class MediumMoneyWidget : MoneyWidget(WidgetSize.MEDIUM)
class LargeMoneyWidget : MoneyWidget(WidgetSize.LARGE)

class SmallMoneyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallMoneyWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); Widgets.started(context) }
}

class MediumMoneyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MediumMoneyWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); Widgets.started(context) }
}

class LargeMoneyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LargeMoneyWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); Widgets.started(context) }
}

/** The app's dark and light colours (D-29, D-32). On a clear background the text is always light, for the wallpaper. */
private class WidgetColors(look: WidgetBackground) {
    private val clear = look == WidgetBackground.CLEAR
    private fun pick(day: Long, night: Long) = if (clear) ColorProvider(day = Color(night), night = Color(night)) else ColorProvider(day = Color(day), night = Color(night))
    val background = ColorProvider(
        day = Color(0xFFF7F8FA).copy(alpha = look.alpha),
        night = Color(0xFF161A22).copy(alpha = look.alpha),
    )
    val line = pick(0x1F12151B, 0x33F2F4F8)
    val text = pick(0xFF12151B, 0xFFF2F4F8)
    val muted = pick(0xFF5B6472, 0xFFB4BDCA)
    val good = pick(0xFF14744A, 0xFF7EE2A8)
    val bad = pick(0xFFC62828, 0xFFFF8A80)
    val accent = ColorProvider(day = Color(0xFF0B6FA4), night = Color(0xFF5CC8FF))
}

@Composable
private fun Content(context: Context, n: WidgetNumbers, hide: Boolean, size: WidgetSize, background: WidgetBackground) {
    val c = WidgetColors(background)
    val label = TextStyle(color = c.muted, fontSize = 12.sp)
    Column(
        GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(c.background)
            .clickable(actionStartActivity<MainActivity>()).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Top: spent today, and the + for quick add.
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                if (!n.hasAccounts) {
                    Text(WidgetText.lines(n, hide).first(), style = TextStyle(color = c.text, fontSize = 14.sp))
                } else {
                    Text("Spent today", style = label)
                    Text(
                        WidgetText.amount(n.todayPaise, hide),
                        style = TextStyle(color = c.text, fontSize = if (size == WidgetSize.SMALL) 20.sp else 26.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
            }
            Spacer(GlanceModifier.width(8.dp))
            Box(
                GlanceModifier.size(44.dp).cornerRadius(22.dp).background(c.accent)
                    .clickable(actionStartActivity(QuickAddActivity.intent(context))),
                contentAlignment = Alignment.Center,
            ) {
                Image(ImageProvider(R.drawable.ic_widget_add), contentDescription = "Add expense", modifier = GlanceModifier.size(24.dp))
            }
        }
        if (size == WidgetSize.SMALL || !n.hasAccounts) return@Column

        // Middle: this month and safe to spend, side by side.
        Spacer(GlanceModifier.height(10.dp))
        Row(GlanceModifier.fillMaxWidth()) {
            Column(GlanceModifier.defaultWeight()) {
                Text("This month", style = label)
                Text(WidgetText.amount(n.monthPaise, hide), style = TextStyle(color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium), maxLines = 1)
            }
            n.safePaise?.let { safe ->
                Spacer(GlanceModifier.width(8.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text("Safe to spend", style = label)
                    Text(
                        WidgetText.amount(safe, hide),
                        style = TextStyle(color = if (safe < 0 && !hide) c.bad else c.good, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                }
            }
        }
        // Template buttons (spec 12.4): the large widget shows up to 4, the medium one 2.
        val buttons = n.buttons.take(com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates.shownOn(size.name))
        if (buttons.isNotEmpty()) {
            Spacer(GlanceModifier.height(10.dp))
            Row(GlanceModifier.fillMaxWidth()) {
                buttons.forEachIndexed { i, b ->
                    if (i > 0) Spacer(GlanceModifier.width(6.dp))
                    val action = when {
                        b.opensCard -> actionStartActivity(
                            QuickAddActivity.fromTemplate(context, b.id, com.darsh.expensetracker.feature.transactions.domain.EntryType.valueOf(b.type)),
                        )
                        b.opensApp -> actionStartActivity(routeIntent(context, "${WidgetActions.ROUTE_ENTRY_TEMPLATE}:${b.id}"))
                        else -> actionRunCallback<AddTemplateAction>(actionParametersOf(AddTemplateAction.TEMPLATE to b.id))
                    }
                    Box(
                        GlanceModifier.defaultWeight().height(36.dp).cornerRadius(18.dp).background(c.line).clickable(action),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(b.label, style = TextStyle(color = c.text, fontSize = 13.sp, fontWeight = FontWeight.Medium), maxLines = 1)
                    }
                }
            }
        }
        if (size != WidgetSize.SMALL) n.added?.let { added ->
            Spacer(GlanceModifier.height(6.dp))
            Text(
                added.text,
                style = TextStyle(color = c.muted, fontSize = 12.sp),
                maxLines = 1,
                modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity(routeIntent(context, added.route))),
            )
        }
        if (size != WidgetSize.LARGE || n.accounts.isEmpty()) return@Column

        // Bottom: each account's balance.
        Spacer(GlanceModifier.height(10.dp))
        Box(GlanceModifier.fillMaxWidth().height(1.dp).background(c.line)) {}
        Spacer(GlanceModifier.height(6.dp))
        LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight()) {
            items(n.accounts) { a ->
                Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.name, style = TextStyle(color = c.text, fontSize = 14.sp), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        WidgetText.balance(a, hide),
                        style = TextStyle(color = if (!hide && WidgetText.isBad(a)) c.bad else c.text, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Redraws the widgets: after changes, just after midnight, and when the first one is added (spec 9.2). */
object Widgets {
    suspend fun any(context: Context): Boolean {
        val m = GlanceAppWidgetManager(context)
        return m.getGlanceIds(SmallMoneyWidget::class.java).isNotEmpty() || m.getGlanceIds(MediumMoneyWidget::class.java).isNotEmpty() ||
            m.getGlanceIds(LargeMoneyWidget::class.java).isNotEmpty()
    }

    suspend fun updateAll(context: Context) {
        SmallMoneyWidget().updateAll(context)
        MediumMoneyWidget().updateAll(context)
        LargeMoneyWidget().updateAll(context)
    }

    /** A widget was added: book the midnight redraw. */
    fun started(context: Context) = WidgetMidnight.book(context)
}

/** Opens the app on [route], the same way a reminder does (spec 4.1). */
private fun routeIntent(context: Context, route: String): android.content.Intent =
    android.content.Intent(context, MainActivity::class.java)
        .putExtra(com.darsh.expensetracker.reminders.ReminderNotifier.EXTRA_ROUTE, route)
        .setData(android.net.Uri.parse("expensetracker://widget/$route"))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
