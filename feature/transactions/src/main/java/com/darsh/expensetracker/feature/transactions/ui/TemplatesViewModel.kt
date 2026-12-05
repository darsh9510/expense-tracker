package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.feature.transactions.data.TemplateRepository
import com.darsh.expensetracker.feature.transactions.domain.TemplateItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Settings › Templates: rename or delete quick templates (spec 2.8). */
@HiltViewModel
class TemplatesViewModel @Inject constructor(private val repo: TemplateRepository) : ViewModel() {
    val templates: StateFlow<List<TemplateItem>?> = repo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun rename(id: String, name: String, onDone: (String?) -> Unit) = viewModelScope.launch {
        repo.rename(id, name).onSuccess { onDone(null) }.onFailure { onDone(it.message) }
    }

    fun delete(id: String) = viewModelScope.launch { repo.delete(id) }
}
