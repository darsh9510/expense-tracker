package com.darsh.expensetracker.screens

import android.content.Context
import androidx.room.Room
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.DatabaseModule
import com.darsh.expensetracker.core.database.backup.DatabaseBackup
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AiDao
import com.darsh.expensetracker.core.database.dao.CategoryDao
import com.darsh.expensetracker.core.database.dao.CreditCardDao
import com.darsh.expensetracker.core.database.dao.EventDao
import com.darsh.expensetracker.core.database.dao.HistoryDao
import com.darsh.expensetracker.core.database.dao.IncomeSourceDao
import com.darsh.expensetracker.core.database.dao.LedgerDao
import com.darsh.expensetracker.core.database.dao.PersonDao
import com.darsh.expensetracker.core.database.dao.RecurringDao
import com.darsh.expensetracker.core.database.dao.ReportDao
import com.darsh.expensetracker.core.database.dao.SettingsDao
import com.darsh.expensetracker.core.database.dao.SplitDao
import com.darsh.expensetracker.core.database.dao.SubscriptionDao
import com.darsh.expensetracker.core.database.dao.TagDao
import com.darsh.expensetracker.core.database.dao.TemplateDao
import com.darsh.expensetracker.core.database.dao.TransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.io.File
import javax.inject.Singleton

/** In the screen picture tests, the app uses a plain database in memory instead of the encrypted one on the phone. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {
    @Provides @Singleton
    fun db(@ApplicationContext context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()

    @Provides @Singleton
    fun backup(@ApplicationContext context: Context, db: AppDatabase): DatabaseBackup =
        DatabaseBackup(db, safetyFile = File(context.cacheDir, "before-restore.etbak"), safetyKey = { "test-key-123".toCharArray() })

    @Provides fun settings(db: AppDatabase): SettingsDao = db.settingsDao()
    @Provides fun cards(db: AppDatabase): CreditCardDao = db.creditCardDao()
    @Provides fun subscriptions(db: AppDatabase): SubscriptionDao = db.subscriptionDao()
    @Provides fun income(db: AppDatabase): IncomeSourceDao = db.incomeSourceDao()
    @Provides fun reports(db: AppDatabase): ReportDao = db.reportDao()
    @Provides fun ai(db: AppDatabase): AiDao = db.aiDao()
    @Provides fun accounts(db: AppDatabase): AccountDao = db.accountDao()
    @Provides fun transactions(db: AppDatabase): TransactionDao = db.transactionDao()
    @Provides fun categories(db: AppDatabase): CategoryDao = db.categoryDao()
    @Provides fun tags(db: AppDatabase): TagDao = db.tagDao()
    @Provides fun history(db: AppDatabase): HistoryDao = db.historyDao()
    @Provides fun templates(db: AppDatabase): TemplateDao = db.templateDao()
    @Provides fun recurring(db: AppDatabase): RecurringDao = db.recurringDao()
    @Provides fun people(db: AppDatabase): PersonDao = db.personDao()
    @Provides fun ledger(db: AppDatabase): LedgerDao = db.ledgerDao()
    @Provides fun splits(db: AppDatabase): SplitDao = db.splitDao()
    @Provides fun events(db: AppDatabase): EventDao = db.eventDao()
}
