package com.darsh.expensetracker.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Every database migration, in order. Version 1 needs none.
 * A new migration only ever adds tables or nullable columns (decision D-06),
 * and MigrationTest checks every old version upgrades to the newest.
 */
object Migrations {

    /**
     * 1 → 2 (spec 2.12): adds `transactions_fts`, a full text index of entry notes, plus the triggers
     * that keep it in step with `transactions`, then fills it from the existing entries. Only adds.
     */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `transactions_fts` USING FTS4(`note` TEXT, content=`transactions`)")
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_transactions_fts_BEFORE_UPDATE BEFORE UPDATE ON `transactions` " +
                    "BEGIN DELETE FROM `transactions_fts` WHERE `docid`=OLD.`rowid`; END",
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_transactions_fts_BEFORE_DELETE BEFORE DELETE ON `transactions` " +
                    "BEGIN DELETE FROM `transactions_fts` WHERE `docid`=OLD.`rowid`; END",
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_transactions_fts_AFTER_UPDATE AFTER UPDATE ON `transactions` " +
                    "BEGIN INSERT INTO `transactions_fts`(`docid`, `note`) VALUES (NEW.`rowid`, NEW.`note`); END",
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_transactions_fts_AFTER_INSERT AFTER INSERT ON `transactions` " +
                    "BEGIN INSERT INTO `transactions_fts`(`docid`, `note`) VALUES (NEW.`rowid`, NEW.`note`); END",
            )
            // Index every entry that already exists.
            db.execSQL("INSERT INTO `transactions_fts`(`transactions_fts`) VALUES ('rebuild')")
        }
    }

    /** 2 → 3 (spec 6.5): adds `funds.account_id`, the investment account a fund sits in. Optional, so only adds. */
    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `funds` ADD COLUMN `account_id` TEXT")
        }
    }

    /** 3 → 4 (spec 10.6): adds `budgets.alert_points`. Every existing budget keeps 80% and 100%. */
    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `budgets` ADD COLUMN `alert_points` TEXT NOT NULL DEFAULT '80,100'")
        }
    }

    /** 4 → 5 (spec 14.2): adds `budgets.carry_over`. Every existing budget starts with carry-over off. */
    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `budgets` ADD COLUMN `carry_over` INTEGER NOT NULL DEFAULT 0")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
}
