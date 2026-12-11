package com.darsh.expensetracker.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.CategoryDao
import com.darsh.expensetracker.core.database.dao.CreditCardDao
import com.darsh.expensetracker.core.database.dao.EventDao
import com.darsh.expensetracker.core.database.dao.HistoryDao
import com.darsh.expensetracker.core.database.dao.IncomeSourceDao
import com.darsh.expensetracker.core.database.dao.SettingsDao
import com.darsh.expensetracker.core.database.dao.SplitDao
import com.darsh.expensetracker.core.database.dao.SubscriptionDao
import com.darsh.expensetracker.core.database.dao.TagDao
import com.darsh.expensetracker.core.database.dao.TemplateDao
import com.darsh.expensetracker.core.database.dao.LedgerDao
import com.darsh.expensetracker.core.database.dao.PersonDao
import com.darsh.expensetracker.core.database.dao.RecurringDao
import com.darsh.expensetracker.core.database.dao.ReminderDao
import com.darsh.expensetracker.core.database.dao.TransactionDao
import com.darsh.expensetracker.core.database.entity.*

/**
 * The on-phone database. Every table from docs/DATABASE.md exists from version 1 (decision D-06).
 *
 * Rules (CLAUDE.md): changes are additive numbered migrations listed in [Migrations.ALL],
 * each with a test, and the schema of every version is exported to core/database/schemas/.
 */
@Database(
    version = AppDatabase.VERSION,
    exportSchema = true,
    entities = [
        AccountEntity::class,
        CreditCardEntity::class,
        CategoryEntity::class,
        TagEntity::class,
        TransactionEntity::class,
        TransactionTagEntity::class,
        TransactionHistoryEntity::class,
        RecurringRuleEntity::class,
        TemplateEntity::class,
        PersonEntity::class,
        EventEntity::class,
        SplitEntity::class,
        SplitShareEntity::class,
        LedgerEntryEntity::class,
        SubscriptionEntity::class,
        IncomeSourceEntity::class,
        FundEntity::class,
        NavHistoryEntity::class,
        SipEntity::class,
        SipVersionEntity::class,
        SipVersionFundEntity::class,
        FundTransactionEntity::class,
        BudgetEntity::class,
        BudgetAlertEntity::class,
        SavingsGoalEntity::class,
        GoalContributionEntity::class,
        NetWorthSnapshotEntity::class,
        AiReportEntity::class,
        AiChatMessageEntity::class,
        SettingEntity::class,
        ReminderEntity::class,
        SyncStateEntity::class,
        SyncTombstoneEntity::class,
        // Version 2 (spec 2.12): full text index of notes.
        TransactionFts::class,
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun settingsDao(): SettingsDao
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun tagDao(): TagDao
    abstract fun historyDao(): HistoryDao
    abstract fun templateDao(): TemplateDao
    abstract fun recurringDao(): RecurringDao
    abstract fun personDao(): PersonDao
    abstract fun reminderDao(): ReminderDao
    abstract fun creditCardDao(): CreditCardDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun incomeSourceDao(): IncomeSourceDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun splitDao(): SplitDao
    abstract fun eventDao(): EventDao
    abstract fun reportDao(): com.darsh.expensetracker.core.database.dao.ReportDao
    abstract fun investmentDao(): com.darsh.expensetracker.core.database.dao.InvestmentDao
    abstract fun planningDao(): com.darsh.expensetracker.core.database.dao.PlanningDao
    abstract fun aiDao(): com.darsh.expensetracker.core.database.dao.AiDao

    companion object {
        const val VERSION = 4
        const val NAME = "expense_tracker.db"
    }
}
