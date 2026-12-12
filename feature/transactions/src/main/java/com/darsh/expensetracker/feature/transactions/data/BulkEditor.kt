package com.darsh.expensetracker.feature.transactions.data

import androidx.room.withTransaction
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.transactions.domain.BulkEdit
import javax.inject.Inject

/**
 * Changes many entries at once (spec 13.8). Each change runs in one database transaction, so either every
 * chosen entry changes or none does. Each returns the line to show: "Changed 5. 2 transfers left as they were."
 */
class BulkEditor @Inject constructor(
    private val db: AppDatabase,
    private val entries: EntryRepository,
) {
    suspend fun setCategory(ids: List<String>, categoryId: String, subcategoryId: String?): EntryRepository.BulkResult? {
        val kind = db.categoryDao().get(categoryId)?.kind ?: return null
        return db.withTransaction { entries.bulkCategory(ids, categoryId, subcategoryId, kind) }
    }

    suspend fun setAccount(ids: List<String>, accountId: String): EntryRepository.BulkResult =
        db.withTransaction { entries.bulkAccount(ids, accountId) }

    suspend fun tag(ids: List<String>, tagId: String, add: Boolean): EntryRepository.BulkResult =
        db.withTransaction { entries.bulkTag(ids, tagId, add) }

    suspend fun moveToTrash(ids: List<String>): EntryRepository.BulkResult =
        db.withTransaction { entries.bulkTrash(ids) }

    companion object {
        fun line(r: EntryRepository.BulkResult): String = BulkEdit.line(r.changed.size, r.skipped)
    }
}
