package com.darsh.expensetracker.feature.ai.data

import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.database.dao.AiConversationRow
import com.darsh.expensetracker.core.database.dao.AiDao
import com.darsh.expensetracker.core.database.entity.AiChatMessageEntity
import com.darsh.expensetracker.feature.ai.domain.AiFailure
import com.darsh.expensetracker.feature.ai.domain.AiResult
import com.darsh.expensetracker.feature.ai.domain.AiTurn
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What happened to a question. */
sealed interface AskResult {
    data class Answered(val conversationId: String, val model: String) : AskResult
    /** Nothing was saved, so the question stays in the box for Try again (spec 8.6). */
    data class Failed(val failure: AiFailure) : AskResult
}

/** AI chat (spec 8.5): questions and answers, saved by chat. */
@Singleton
class AiChatRepository @Inject constructor(
    private val dao: AiDao,
    private val summaries: AiSummaryRepository,
    private val client: AiClient,
) {
    fun observeConversations(): Flow<List<AiConversationRow>> = dao.observeConversations()

    fun observeMessages(conversationId: String): Flow<List<AiChatMessageEntity>> = dao.observeMessages(conversationId)

    /**
     * Sends [question] with the last 12 months' summary and the chat so far. People's names are hidden in the
     * question and the earlier messages, and put back in the answer (spec 8.2). Saved only when answered.
     */
    suspend fun ask(conversationId: String?, question: String, today: LocalDate = LocalDate.now(), now: Long = System.currentTimeMillis()): AskResult {
        val id = conversationId ?: UUID.randomUUID().toString()
        val summary = summaries.build(AiScope.chat(today))
        val a = summary.aliases
        val history = (if (conversationId == null) emptyList() else dao.messages(id))
            .map { AiTurn(it.role == USER, a.hide(it.content)) }
        return when (val r = client.chat(summary.text, a.hide(question.trim()), history)) {
            is AiResult.Failed -> AskResult.Failed(r.failure)
            is AiResult.Answer -> {
                dao.upsertMessage(AiChatMessageEntity(UUID.randomUUID().toString(), createdAt = now, updatedAt = now, conversationId = id, role = USER, content = question.trim()))
                dao.upsertMessage(AiChatMessageEntity(UUID.randomUUID().toString(), createdAt = now + 1, updatedAt = now + 1, conversationId = id, role = AI, content = a.show(r.text)))
                AskResult.Answered(id, r.model)
            }
        }
    }

    /** Deletes a whole chat. Returns the time, to undo it. */
    suspend fun delete(conversationId: String, now: Long = System.currentTimeMillis()): Long {
        dao.setConversationDeleted(conversationId, true, now, null, now)
        return now
    }

    suspend fun undoDelete(conversationId: String, deletedAt: Long, now: Long = System.currentTimeMillis()) =
        dao.setConversationDeleted(conversationId, false, null, deletedAt, now)

    companion object {
        const val USER = "USER"
        const val AI = "AI"
        const val MAX_QUESTION = 500
    }
}
