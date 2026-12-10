package com.darsh.expensetracker.feature.ai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.AiConversationRow
import com.darsh.expensetracker.core.database.entity.AiChatMessageEntity
import com.darsh.expensetracker.feature.ai.data.AiChatRepository
import com.darsh.expensetracker.feature.ai.data.AskResult
import com.darsh.expensetracker.feature.ai.domain.AiFailure
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** AI chat (spec 8.5). Kept by the app shell, so an answer still arrives if you leave the screen. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AiChatViewModel @Inject constructor(private val chats: AiChatRepository) : ViewModel() {

    val conversations: StateFlow<List<AiConversationRow>> =
        chats.observeConversations().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The open chat, or null for a new one. */
    private val _conversation = MutableStateFlow<String?>(null)
    val conversation: StateFlow<String?> = _conversation

    val messages: StateFlow<List<AiChatMessageEntity>> = _conversation
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else chats.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** What's typed in the box. Kept after a failure, for Try again (spec 8.6). */
    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input

    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking

    private val _problem = MutableStateFlow<AiFailure?>(null)
    val problem: StateFlow<AiFailure?> = _problem

    /** Which AI wrote each answer in this session, by the question's conversation and position. */
    private val _models = MutableStateFlow<Map<String, String>>(emptyMap())
    val models: StateFlow<Map<String, String>> = _models

    fun open(conversationId: String?) {
        if (_thinking.value) return
        _conversation.value = conversationId
        _problem.value = null
    }

    fun type(text: String) {
        _input.value = text.take(AiChatRepository.MAX_QUESTION)
        _problem.value = null
    }

    fun send(text: String = _input.value) {
        val question = text.trim()
        if (question.isEmpty() || _thinking.value) return
        _input.value = question
        _thinking.value = true
        _problem.value = null
        viewModelScope.launch {
            val result = runCatching { chats.ask(_conversation.value, question) }.getOrElse { AskResult.Failed(AiFailure.FAILED) }
            _thinking.value = false
            when (result) {
                is AskResult.Failed -> _problem.value = result.failure
                is AskResult.Answered -> {
                    _conversation.value = result.conversationId
                    _input.value = ""
                    _models.value = _models.value + (result.conversationId + ":" + question to result.model)
                }
            }
        }
    }

    /** Deletes the open chat; returns what Undo needs. */
    fun deleteOpen(onDeleted: (String, Long) -> Unit) {
        val id = _conversation.value ?: return
        viewModelScope.launch {
            val at = chats.delete(id)
            _conversation.value = null
            onDeleted(id, at)
        }
    }

    fun undoDelete(id: String, at: Long) = viewModelScope.launch { chats.undoDelete(id, at) }

    companion object {
        val EXAMPLES = listOf(
            "How much did I spend on food last month?",
            "Where did most of my money go this year?",
            "Which month did I save the most?",
        )
    }
}
