package com.darsh.expensetracker.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's icons, from Google's Material Symbols pack (Rounded, weight 300, D-33), stored as vector drawables
 * in res/drawable. Never use emoji as icons (CLAUDE.md, decision D-11).
 * To add one: download its 24px SVG from fonts.google.com/icons and convert it the same way.
 */
enum class AppIcon(@DrawableRes val res: Int) {
    Home(R.drawable.ic_home),
    /** The bottom tab bar's lighter icons (Material Symbols Rounded, weight 300, D-30). */
    NavHome(R.drawable.ic_nav_home),
    NavEntries(R.drawable.ic_nav_entries),
    NavPeople(R.drawable.ic_nav_people),
    NavPlan(R.drawable.ic_nav_plan),
    NavReports(R.drawable.ic_nav_reports),
    NavHomeOn(R.drawable.ic_nav_home_on),
    NavEntriesOn(R.drawable.ic_nav_entries_on),
    NavPeopleOn(R.drawable.ic_nav_people_on),
    NavPlanOn(R.drawable.ic_nav_plan_on),
    NavReportsOn(R.drawable.ic_nav_reports_on),
    Transactions(R.drawable.ic_transactions),
    People(R.drawable.ic_people),
    Plan(R.drawable.ic_plan),
    Reports(R.drawable.ic_reports),
    Settings(R.drawable.ic_settings),
    Lock(R.drawable.ic_lock),
    Cloud(R.drawable.ic_cloud),
    Bank(R.drawable.ic_bank),
    Cash(R.drawable.ic_cash),
    CreditCard(R.drawable.ic_credit_card),
    Wallet(R.drawable.ic_wallet),
    Investment(R.drawable.ic_investment),
    Add(R.drawable.ic_add),
    Edit(R.drawable.ic_edit),
    Archive(R.drawable.ic_archive),
    Unarchive(R.drawable.ic_unarchive),
    ArrowUp(R.drawable.ic_arrow_up),
    ArrowDown(R.drawable.ic_arrow_down),
    Back(R.drawable.ic_arrow_back),
    Check(R.drawable.ic_check),
    Delete(R.drawable.ic_delete),
    ChevronRight(R.drawable.ic_chevron_right),
    ExpandMore(R.drawable.ic_expand_more),
    ExpandLess(R.drawable.ic_expand_less),

    // Categories (spec 2.2) and tags (spec 2.3).
    Food(R.drawable.ic_food),
    Transport(R.drawable.ic_transport),
    Shopping(R.drawable.ic_shopping),
    Bills(R.drawable.ic_bills),
    Health(R.drawable.ic_health),
    Entertainment(R.drawable.ic_entertainment),
    Education(R.drawable.ic_education),
    PersonalCare(R.drawable.ic_personal_care),
    Gifts(R.drawable.ic_gifts),
    Travel(R.drawable.ic_travel),
    Category(R.drawable.ic_category),
    Salary(R.drawable.ic_salary),
    Family(R.drawable.ic_family),
    Interest(R.drawable.ic_interest),
    Cashback(R.drawable.ic_cashback),
    Income(R.drawable.ic_income),
    Tag(R.drawable.ic_tag),
    Subcategory(R.drawable.ic_subcategory),

    // Entry screen (spec 2.4).
    Close(R.drawable.ic_close),
    Time(R.drawable.ic_time),
    Calendar(R.drawable.ic_calendar),

    // History and Trash (specs 2.9 and 2.11).
    History(R.drawable.ic_history),
    Restore(R.drawable.ic_restore),

    // Search (spec 2.12).
    Search(R.drawable.ic_search),
    Filter(R.drawable.ic_filter),

    // Templates (spec 2.8).
    Template(R.drawable.ic_template),

    // Recurring entries (spec 2.7).
    Repeat(R.drawable.ic_repeat),

    // Backup (spec 2.14).
    Backup(R.drawable.ic_backup),
    Contacts(R.drawable.ic_contacts),
    PersonAdd(R.drawable.ic_person_add),
    Split(R.drawable.ic_split),
    Settle(R.drawable.ic_settle),
    Share(R.drawable.ic_share),
    Notifications(R.drawable.ic_notifications),
    Remove(R.drawable.ic_remove),
    Subscription(R.drawable.ic_autorenew),
    Ai(R.drawable.ic_auto_awesome),
    Chat(R.drawable.ic_chat),
    Copy(R.drawable.ic_content_copy),
    // Customize Home (spec 11.2).
    DragHandle(R.drawable.ic_drag_handle),
}

@Composable
fun AppIcon.painter(): Painter = painterResource(res)

/** Shows an icon, tinted with the current content colour unless [tint] is given. */
@Composable
fun AppIconView(
    icon: AppIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
) {
    Icon(painter = icon.painter(), contentDescription = contentDescription, modifier = modifier.size(size), tint = tint)
}
