package com.darsh.expensetracker.feature.subscriptions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.dao.CategoryWithCount
import com.darsh.expensetracker.core.database.dao.SubscriptionPayment
import com.darsh.expensetracker.core.database.entity.SubscriptionEntity
import com.darsh.expensetracker.feature.subscriptions.data.SubscriptionRepository
import com.darsh.expensetracker.feature.subscriptions.domain.BillingCycle
import com.darsh.expensetracker.feature.subscriptions.domain.Subscriptions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SubscriptionsViewModel @Inject constructor(private val repo: SubscriptionRepository) : ViewModel() {

    val subscriptions: StateFlow<List<SubscriptionEntity>> =
        repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** What all active subscriptions cost (spec 4.6). */
    val totals: StateFlow<Subscriptions.Totals> = repo.observeAll()
        .map { list -> Subscriptions.totals(list.filter { it.isActive }.map { it.amountPaise to BillingCycle.from(it.billingCycle) }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Subscriptions.Totals(0, 0))

    val accounts: StateFlow<List<AccountWithBalance>> =
        repo.observeAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<CategoryWithCount>> = repo.observeCategories()
        .map { list -> list.filter { it.kind == "EXPENSE" && !it.isArchived } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ----- One subscription -----

    private val _editingId = MutableStateFlow<String?>(null)
    val editingId: StateFlow<String?> = _editingId.asStateFlow()

    private val _form = MutableStateFlow(blank())
    val form: StateFlow<Subscriptions.Form> = _form.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val payments: StateFlow<List<SubscriptionPayment>> = _editingId
        .flatMapLatest { id -> if (id == null) emptyFlow() else repo.observePayments(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun blank() = Subscriptions.Form(
        nextDue = LocalDate.now().toString(),
        accountId = accounts.value.firstOrNull { !it.isArchived }?.id,
        categoryId = DEFAULT_CATEGORY,
        subcategoryId = DEFAULT_SUBCATEGORY,
    )

    /** A new subscription; [yearly] chooses the Yearly cycle and its 2-day reminder, for a yearly cost (spec 18.2). */
    fun startNew(yearly: Boolean = false) {
        _editingId.value = null
        _message.value = null
        _form.value = blank().let { if (yearly) it.copy(cycle = BillingCycle.YEARLY, remindDays = 2) else it }
    }

    fun startEdit(id: String) {
        _message.value = null
        viewModelScope.launch {
            val s = repo.get(id) ?: return@launch
            _editingId.value = id
            _form.value = Subscriptions.Form(
                name = s.name,
                amountText = com.darsh.expensetracker.core.common.Money.formatDetail(s.amountPaise).removePrefix("₹").replace(",", ""),
                cycle = BillingCycle.from(s.billingCycle),
                nextDue = s.nextDueDate,
                accountId = s.accountId,
                categoryId = s.categoryId,
                subcategoryId = s.subcategoryId,
                note = s.note.orEmpty(),
                autoCreate = s.autoCreate,
                remindDays = s.reminderDaysBefore.takeIf { it >= 0 },
            )
        }
    }

    fun update(change: (Subscriptions.Form) -> Subscriptions.Form) {
        _form.value = change(_form.value)
        _message.value = null
    }

    fun save(onSaved: () -> Unit) {
        val f = _form.value
        when (val c = Subscriptions.validate(f)) {
            is Subscriptions.Check.Invalid -> _message.value = c.message
            is Subscriptions.Check.Valid -> viewModelScope.launch {
                repo.save(_editingId.value, f, c)
                onSaved()
            }
        }
    }

    fun setActive(id: String, active: Boolean) = viewModelScope.launch { repo.setActive(id, active) }

    /** A renewal you added by hand from its reminder: link it and move the date on. */
    fun markPaid(id: String, transactionId: String, date: LocalDate) = viewModelScope.launch { repo.markPaid(id, transactionId, date) }

    /** What to fill a new expense with when you add a renewal by hand. */
    suspend fun paymentFor(id: String): SubscriptionEntity? = repo.get(id)

    companion object {
        const val DEFAULT_CATEGORY = "cat_entertainment"
        const val DEFAULT_SUBCATEGORY = "cat_entertainment_subscriptions"
    }
}
