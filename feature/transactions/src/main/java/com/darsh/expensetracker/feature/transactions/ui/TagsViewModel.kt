package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.TagItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TagsViewModel @Inject constructor(private val repository: TagRepository) : ViewModel() {

    val tags: StateFlow<List<TagItem>> =
        repository.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() { _message.value = null }

    fun add(name: String) = viewModelScope.launch { repository.findOrCreate(name) }

    fun update(id: String, name: String, color: String?, is80C: Boolean, onDone: () -> Unit) = viewModelScope.launch {
        val error = repository.update(id, name, color, is80C)
        if (error == null) { _message.value = null; onDone() } else _message.value = error
    }

    fun delete(id: String) = viewModelScope.launch { repository.delete(id) }

    fun merge(fromId: String, intoId: String) = viewModelScope.launch { repository.merge(fromId, intoId) }
}
