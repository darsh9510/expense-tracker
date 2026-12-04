package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the add / edit screen is showing. */
data class CategoryForm(
    val name: String = "",
    val kind: CategoryKind = CategoryKind.EXPENSE,
    val parentId: String? = null,
    val icon: String = "Category",
    val color: String = "#455A64",
)

@HiltViewModel
class CategoriesViewModel @Inject constructor(private val repository: CategoryRepository) : ViewModel() {

    val categories: StateFlow<List<CategoryItem>> =
        repository.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _kind = MutableStateFlow(CategoryKind.EXPENSE)
    /** The tab shown on the list: Expense or Income. */
    val kind: StateFlow<CategoryKind> = _kind.asStateFlow()

    private val _form = MutableStateFlow(CategoryForm())
    val form: StateFlow<CategoryForm> = _form.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch { repository.ensureStarterSet() }
    }

    fun showKind(kind: CategoryKind) { _kind.value = kind }

    /** Starts a new category, or a new subcategory under [parentId]. */
    fun startNew(parentId: String?) {
        _message.value = null
        val parent = categories.value.firstOrNull { it.id == parentId }
        _form.value = if (parent != null) {
            CategoryForm(kind = parent.kind, parentId = parent.id, icon = parent.icon, color = parent.color)
        } else {
            CategoryForm(kind = _kind.value)
        }
    }

    fun startEdit(id: String) {
        _message.value = null
        val c = categories.value.firstOrNull { it.id == id } ?: return
        _form.value = CategoryForm(c.name, c.kind, c.parentId, c.icon, c.color)
    }

    fun update(change: (CategoryForm) -> CategoryForm) {
        _form.value = change(_form.value)
        _message.value = null
    }

    fun save(id: String?, onSaved: () -> Unit) = viewModelScope.launch {
        val f = _form.value
        val error = repository.save(id, f.name, f.kind, f.parentId, f.icon, f.color)
        if (error == null) onSaved() else _message.value = error
    }

    fun setArchived(id: String, archived: Boolean) = viewModelScope.launch { repository.setArchived(id, archived) }

    fun moveTo(id: String, newParentId: String, onDone: () -> Unit) = viewModelScope.launch {
        val error = repository.moveSubcategory(id, newParentId)
        if (error == null) onDone() else _message.value = error
    }

    fun delete(id: String, onDone: () -> Unit) = viewModelScope.launch {
        if (repository.delete(id)) onDone() else _message.value = "This can't be deleted. You can archive it instead."
    }

    fun move(id: String, up: Boolean) = viewModelScope.launch { repository.move(id, up) }
}
