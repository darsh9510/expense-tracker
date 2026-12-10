package com.darsh.expensetracker.core.database

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.darsh.expensetracker.core.common.StartupTimes
import android.content.Context
import androidx.room.Room
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.CategoryDao
import com.darsh.expensetracker.core.database.dao.EventDao
import com.darsh.expensetracker.core.database.dao.HistoryDao
import com.darsh.expensetracker.core.database.dao.TemplateDao
import com.darsh.expensetracker.core.database.dao.LedgerDao
import com.darsh.expensetracker.core.database.dao.PersonDao
import com.darsh.expensetracker.core.database.dao.RecurringDao
import com.darsh.expensetracker.core.database.dao.SettingsDao
import com.darsh.expensetracker.core.database.dao.SplitDao
import com.darsh.expensetracker.core.database.dao.TagDao
import com.darsh.expensetracker.core.database.dao.TransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import com.darsh.expensetracker.core.database.backup.DatabaseBackup
import java.io.File
import javax.inject.Singleton

/** Hands the encrypted database and its DAOs to the rest of the app. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        System.loadLibrary("sqlcipher")
        // Test builds can open the ten-year test database instead (spec 9.5). The daily app never does.
        val name = if (com.darsh.expensetracker.core.database.testdata.TestData.isOn(context)) {
            com.darsh.expensetracker.core.database.testdata.TestData.DB_NAME
        } else {
            AppDatabase.NAME
        }
        // A direct key opens at once; the old stretched password took seconds at every start (issue 76).
        StartupTimes.mark("Database: unlocking")
        val upgrade = DatabaseKeyUpgrade(SqlCipherFiles(context))
        val key = upgrade.keyFor(name, DatabaseKeyProvider(context).getPassphrase())
        StartupTimes.mark("Database: key ready (${upgrade.outcome})")
        return Room.databaseBuilder(context, AppDatabase::class.java, name)
            .openHelperFactory(SupportOpenHelperFactory(key))
            .addMigrations(*Migrations.ALL)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) = StartupTimes.mark("Database: open")
            })
            // Never add fallbackToDestructiveMigration(): it would wipe all data (CLAUDE.md).
            .build()
    }

    /** Backup and restore (spec 2.14). The copy made before a restore is locked with this phone's database key. */
    @Provides
    @Singleton
    fun provideDatabaseBackup(@ApplicationContext context: Context, db: AppDatabase): DatabaseBackup =
        DatabaseBackup(
            db,
            safetyFile = File(context.filesDir, "backups/before-restore.etbak"),
            safetyKey = {
                DatabaseKeyProvider(context).getPassphrase().joinToString("") { "%02x".format(it) }.toCharArray()
            },
        )

    @Provides
    fun provideSettingsDao(db: AppDatabase): SettingsDao = db.settingsDao()

    @Provides
    fun provideCreditCardDao(db: AppDatabase): com.darsh.expensetracker.core.database.dao.CreditCardDao = db.creditCardDao()

    @Provides
    fun provideSubscriptionDao(db: AppDatabase): com.darsh.expensetracker.core.database.dao.SubscriptionDao = db.subscriptionDao()

    @Provides
    fun provideIncomeSourceDao(db: AppDatabase): com.darsh.expensetracker.core.database.dao.IncomeSourceDao = db.incomeSourceDao()

    @Provides
    fun provideReportDao(db: AppDatabase): com.darsh.expensetracker.core.database.dao.ReportDao = db.reportDao()

    @Provides
    fun provideAiDao(db: AppDatabase): com.darsh.expensetracker.core.database.dao.AiDao = db.aiDao()

    @Provides
    fun provideAccountDao(db: AppDatabase): AccountDao = db.accountDao()

    @Provides
    fun provideTransactionDao(db: AppDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideTagDao(db: AppDatabase): TagDao = db.tagDao()

    @Provides
    fun provideHistoryDao(db: AppDatabase): HistoryDao = db.historyDao()

    @Provides
    fun provideTemplateDao(db: AppDatabase): TemplateDao = db.templateDao()

    @Provides
    fun provideRecurringDao(db: AppDatabase): RecurringDao = db.recurringDao()

    @Provides
    fun providePersonDao(db: AppDatabase): PersonDao = db.personDao()

    @Provides
    fun provideLedgerDao(db: AppDatabase): LedgerDao = db.ledgerDao()

    @Provides
    fun provideSplitDao(db: AppDatabase): SplitDao = db.splitDao()

    @Provides
    fun provideEventDao(db: AppDatabase): EventDao = db.eventDao()
}
