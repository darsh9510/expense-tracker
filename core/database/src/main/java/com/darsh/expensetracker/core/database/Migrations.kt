package com.darsh.expensetracker.core.database

import androidx.room.migration.Migration

/**
 * Every database migration, in order. Version 1 needs none.
 * A new migration only ever adds tables or nullable columns (decision D-06),
 * and MigrationTest checks every old version upgrades to the newest.
 */
object Migrations {
    val ALL: Array<Migration> = arrayOf()
}
