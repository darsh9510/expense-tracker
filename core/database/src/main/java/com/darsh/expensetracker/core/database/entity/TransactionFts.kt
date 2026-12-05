package com.darsh.expensetracker.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4

/**
 * Full text index of entry notes, for fast search (spec 2.12, database version 2).
 * It reads from `transactions` and Room keeps it up to date with triggers, so nothing else writes to it.
 * Phone only: it is never synced and has no shared columns, because it holds no data of its own.
 */
@Fts4(contentEntity = TransactionEntity::class)
@Entity(tableName = "transactions_fts")
data class TransactionFts(
    @ColumnInfo(name = "note") val note: String?,
)
