package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.AiChatMessageEntity
import com.darsh.expensetracker.core.database.entity.AiReportEntity
import kotlinx.coroutines.flow.Flow

/** One chat in the list: its first question and when it was last used (spec 8.5). */
data class AiConversationRow(val conversationId: String, val title: String, val lastAt: Long)

/** Reads and writes the AI reviews and chats (docs/DATABASE.md section 9). */
@Dao
interface AiDao {
    // ----- Reviews (specs 8.3 and 8.4) -----

    /** Saved reviews not deleted, newest period first. */
    @Query("SELECT * FROM ai_reports WHERE is_deleted = 0 ORDER BY period_end DESC, created_at DESC")
    fun observeReports(): Flow<List<AiReportEntity>>

    @Query("SELECT * FROM ai_reports WHERE id = :id")
    suspend fun report(id: String): AiReportEntity?

    @Upsert
    suspend fun upsertReport(report: AiReportEntity)

    /** Whether a monthly review for the month starting [periodStart] was ever made, even if deleted since. */
    @Query("SELECT COUNT(*) FROM ai_reports WHERE kind = 'MONTHLY' AND period_start = :periodStart")
    suspend fun monthlyCount(periodStart: String): Int

    @Query("UPDATE ai_reports SET is_deleted = :deleted, deleted_at = :deletedAt, updated_at = :now, sync_status = 'PENDING' WHERE id = :id")
    suspend fun setReportDeleted(id: String, deleted: Boolean, deletedAt: Long?, now: Long)

    // ----- Chat (spec 8.5) -----

    /** Every chat, the most recently used first, named after its first question. */
    @Query(
        """
        SELECT m.conversation_id AS conversationId,
               (SELECT f.content FROM ai_chat_messages f WHERE f.conversation_id = m.conversation_id AND f.is_deleted = 0 AND f.role = 'USER'
                ORDER BY f.created_at LIMIT 1) AS title,
               MAX(m.created_at) AS lastAt
        FROM ai_chat_messages m WHERE m.is_deleted = 0
        GROUP BY m.conversation_id ORDER BY lastAt DESC
        """,
    )
    fun observeConversations(): Flow<List<AiConversationRow>>

    @Query("SELECT * FROM ai_chat_messages WHERE conversation_id = :conversationId AND is_deleted = 0 ORDER BY created_at, id")
    fun observeMessages(conversationId: String): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages WHERE conversation_id = :conversationId AND is_deleted = 0 ORDER BY created_at, id")
    suspend fun messages(conversationId: String): List<AiChatMessageEntity>

    @Upsert
    suspend fun upsertMessage(message: AiChatMessageEntity)

    /** Deletes (or, with [deleted] false, brings back) a whole chat. Rows deleted together share [deletedAt]. */
    @Query(
        """
        UPDATE ai_chat_messages SET is_deleted = :deleted, deleted_at = :deletedAt, updated_at = :now, sync_status = 'PENDING'
        WHERE conversation_id = :conversationId AND (:deleted = 1 AND is_deleted = 0 OR :deleted = 0 AND deleted_at = :restoreAt)
        """,
    )
    suspend fun setConversationDeleted(conversationId: String, deleted: Boolean, deletedAt: Long?, restoreAt: Long?, now: Long)
}
