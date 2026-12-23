package com.darsh.expensetracker.core.database

import com.darsh.expensetracker.core.database.dao.SettingsDao
import com.darsh.expensetracker.core.database.entity.SettingEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Typed access to the `settings` table. Each setting has a default, so a fresh install
 * behaves correctly before anything is saved.
 */
@Singleton
class SettingsStore @Inject constructor(private val dao: SettingsDao) {

    /** Every setting the app uses, with its default and whether it stays on this phone. */
    enum class Key(val key: String, val default: String, val scope: String) {
        DevShowUnfinished("dev_show_unfinished", "false", DEVICE),
        /** The account picked on the last saved entry, preselected next time (spec 2.4). */
        LastEntryAccountId("last_entry_account_id", "", DEVICE),
        /** Cloud sign-in (spec 7.2). Kept on this phone only, inside the encrypted database. */
        CloudUserId("cloud_user_id", "", DEVICE),
        CloudEmail("cloud_email", "", DEVICE),
        CloudAccessToken("cloud_access_token", "", DEVICE),
        CloudRefreshToken("cloud_refresh_token", "", DEVICE),
        CloudExpiresAt("cloud_expires_at", "0", DEVICE),
        /** The account this phone's data belongs to, set at the first sign-in and kept after sign-out. */
        DataOwnerId("data_owner_id", "", DEVICE),
        /** Sync status (spec 7.7): when the last sync worked, and why the last one failed (blank if it worked). */
        SyncLastOkAt("sync_last_ok_at", "0", DEVICE),
        SyncLastError("sync_last_error", "", DEVICE),
        /** The first screen of a fresh install (restore or start without an account) has been answered (spec 7.6). */
        WelcomeDone("welcome_done", "false", DEVICE),
        /** Write a review of last month on the 1st (spec 8.3). The same on every phone. */
        AiMonthlyReview("ai_monthly_review", "true", SYNCED),
        /** The account new entries and quick add start with (spec 9.8). Blank: Cash, or the first account. */
        DefaultAccountId("default_account_id", "", SYNCED),
        /** The starter Cash account has been made, or an existing Cash account chosen (spec 9.8). Done once per phone. */
        StarterCashDone("starter_cash_done", "false", DEVICE),
        /** Add entry's "More options" was open last time (spec 9.8). */
        EntryMoreOpen("entry_more_open", "false", DEVICE),
        /** The app's look (spec 9.6b): "dark" (the default), "light", or "phone" to follow the phone. */
        ThemeLook("theme_look", "dark", DEVICE),
        /** The main colour (D-31): mint, ocean, violet, gold or graphite. */
        ThemeAccent("theme_accent", "ocean", DEVICE),
        /** Your own colour theme (spec 20.1), as "hue,strength"; kept even while a ready-made colour is chosen. */
        ThemeOwnColour("theme_own_colour", "200,70", SYNCED),
        /** Small vibrations on save, wheels, dragging and chips (spec 12.1). A feeling on this phone, so not synced. */
        Haptics("haptics", "true", DEVICE),
        /** Templates shown as widget buttons, in order (spec 12.4). Widgets belong to this phone. */
        WidgetTemplates("widget_templates", "", DEVICE),
        /** The widget's "Added Chai ₹20 at 4:15 PM" line: "entry id|date|text" (spec 12.4). */
        WidgetLastAdded("widget_last_added", "", DEVICE),
        /** The widget shows "₹ •••••" instead of amounts (spec 9.2). */
        WidgetHideAmounts("widget_hide_amounts", "false", DEVICE),
        /** Days an entry waits in Trash before it is deleted for good (spec 9.4): 30, 90, 180 or "never". */
        TrashKeepDays("trash_keep_days", "90", SYNCED),
        /** The last automatic clean up on this phone (spec 9.4): "time|entries removed". */
        LastCleanUp("last_clean_up", "", DEVICE),
        /** The three daily log reminders (spec 9.3): their times and whether each is on. The same on every phone. */
        DailyReminder1Time("daily_reminder_1_time", "13:30", SYNCED),
        DailyReminder2Time("daily_reminder_2_time", "18:30", SYNCED),
        DailyReminder3Time("daily_reminder_3_time", "21:30", SYNCED),
        DailyReminder1Enabled("daily_reminder_1_enabled", "true", SYNCED),
        DailyReminder2Enabled("daily_reminder_2_enabled", "true", SYNCED),
        DailyReminder3Enabled("daily_reminder_3_enabled", "true", SYNCED),
        /** "Nothing to add" was tapped at this time (epoch ms): logged up to here (spec 9.3). */
        DailyReminderLoggedUntil("daily_reminder_logged_until", "0", DEVICE),
        /** The day each daily reminder last came round ("yyyy-MM-dd"), so each fires at most once a day. */
        DailyReminder1LastDay("daily_reminder_1_last_day", "", DEVICE),
        DailyReminder2LastDay("daily_reminder_2_last_day", "", DEVICE),
        DailyReminder3LastDay("daily_reminder_3_last_day", "", DEVICE),
        /** The widget's background (D-46): solid, see_through or clear. */
        WidgetBackground("widget_background", "solid", DEVICE),
        /** What Home shows and in which order (spec 11.2), as HomeLayout text. Blank: Home as in v1.0. */
        HomeLayout("home_layout", "", SYNCED),
        /** The "running ahead" line closed today (spec 13.5), as "yyyy-MM-dd|categoryId". */
        RunningAheadClosed("running_ahead_closed", "", DEVICE),
        /** The Sunday evening recap (spec 13.6): on or off, its time, and the day it last showed. */
        WeeklyRecapOn("weekly_recap_on", "true", DEVICE),
        WeeklyRecapTime("weekly_recap_time", "19:00", DEVICE),
        WeeklyRecapLastDay("weekly_recap_last_day", "", DEVICE),
        /** Recent days marked "All done" or "Nothing to add" (spec 13.7), as CatchUp text. */
        CatchUpChecked("catch_up_checked", "", DEVICE),
        /** "Remind me to chase" days (spec 14.4), as ChaseReminders text. Follows you to a new phone. */
        ChaseReminders("chase_reminders", "", SYNCED),
        /** The accounts Safe to spend counts on Home and Entries (spec 15.1), as ids; empty = All accounts. */
        SafeToSpendAccounts("safe_to_spend_accounts", "", DEVICE),
        /** The days "Nothing to add" was tapped (spec 17.9), as Streak text, for the logging streak. Follows you to a new phone. */
        StreakNothingDays("streak_nothing_days", "", SYNCED),
        /** The day the month starts on, 1 to 28 (spec 18.1); 1 is the calendar month. Follows you to a new phone. */
        MonthStartDay("month_start_day", "1", SYNCED),
        /** The year whose review line was closed on Home (spec 18.5). Empty: not closed. */
        YearReviewHidden("year_review_hidden", "", DEVICE),
        /** Partner mode (specs 19.1, 19.2): who you're linked with ("id|name|linkedAt"), your unused invite code, what you share and your name. */
        PartnerLink("partner_link", "", DEVICE),
        PartnerInvite("partner_invite", "", DEVICE),
        PartnerShares("partner_shares", "", SYNCED),
        PartnerMyName("partner_my_name", "", SYNCED),
    }

    /** The month start day (spec 18.1), held to 1 to 28. */
    fun observeMonthStartDay(): Flow<Int> = observeString(Key.MonthStartDay).map { com.darsh.expensetracker.core.common.PayMonth.valid(it.toIntOrNull() ?: 1) }

    suspend fun monthStartDay(): Int = com.darsh.expensetracker.core.common.PayMonth.valid(getString(Key.MonthStartDay).toIntOrNull() ?: 1)

    fun observeString(key: Key): Flow<String> = dao.observe(key.key).map { it?.value ?: key.default }

    fun observeBoolean(key: Key): Flow<Boolean> = dao.observe(key.key).map { (it?.value ?: key.default).toBoolean() }

    suspend fun getBoolean(key: Key): Boolean = (dao.get(key.key)?.value ?: key.default).toBoolean()

    suspend fun getString(key: Key): String = dao.get(key.key)?.value ?: key.default

    suspend fun getLong(key: Key): Long = (dao.get(key.key)?.value ?: key.default).toLongOrNull() ?: key.default.toLong()

    suspend fun set(key: Key, value: String, now: Long = System.currentTimeMillis()) {
        val existing = dao.get(key.key)
        dao.upsert(
            existing?.copy(value = value, updatedAt = now, syncStatus = SyncStatus.PENDING)
                ?: SettingEntity(
                    id = UUID.randomUUID().toString(),
                    createdAt = now,
                    updatedAt = now,
                    key = key.key,
                    value = value,
                    scope = key.scope,
                ),
        )
    }

    private companion object {
        const val DEVICE = "DEVICE"
        const val SYNCED = "SYNCED"
    }
}
