package com.darsh.expensetracker.feature.transactions.ui

import kotlinx.coroutines.flow.map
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
class TemplatesViewModel @Inject constructor(
    private val repo: TemplateRepository,
    private val settings: com.darsh.expensetracker.core.database.SettingsStore,
) : ViewModel() {
    val templates: StateFlow<List<TemplateItem>?> = repo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The templates on the widget, in their order (spec 12.4). */
    val onWidget: StateFlow<List<String>> = settings.observeString(com.darsh.expensetracker.core.database.SettingsStore.Key.WidgetTemplates)
        .map { com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates.decode(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Settings > Widget > Buttons on the widget: switches a template's button on or off. At most 4. */
    fun setOnWidget(id: String, on: Boolean) = viewModelScope.launch {
        val now = com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates.toggle(onWidget.value, id, on)
        settings.set(com.darsh.expensetracker.core.database.SettingsStore.Key.WidgetTemplates, com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates.encode(now))
    }

    /** Moves a widget button to position [to]. */
    fun moveOnWidget(id: String, to: Int) = viewModelScope.launch {
        val now = com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates.move(onWidget.value, id, to)
        settings.set(com.darsh.expensetracker.core.database.SettingsStore.Key.WidgetTemplates, com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates.encode(now))
    }

    fun rename(id: String, name: String, onDone: (String?) -> Unit) = viewModelScope.launch {
        repo.rename(id, name).onSuccess { onDone(null) }.onFailure { onDone(it.message) }
    }

    fun delete(id: String) = viewModelScope.launch { repo.delete(id) }
}
