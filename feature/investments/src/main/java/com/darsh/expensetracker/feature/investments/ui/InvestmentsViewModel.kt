package com.darsh.expensetracker.feature.investments.ui

import com.darsh.expensetracker.core.common.OpeningDates
import com.darsh.expensetracker.core.database.accounts.openingClash
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.FundTransactionEntity
import com.darsh.expensetracker.feature.investments.data.AmfiClient
import com.darsh.expensetracker.feature.investments.data.FundView
import com.darsh.expensetracker.feature.investments.data.InvestmentRepository
import com.darsh.expensetracker.feature.investments.domain.NavStatus
import com.darsh.expensetracker.feature.investments.data.NavUpdater
import com.darsh.expensetracker.feature.investments.data.SipInput
import com.darsh.expensetracker.feature.investments.data.SipView
import com.darsh.expensetracker.feature.investments.domain.Amfi
import com.darsh.expensetracker.feature.investments.domain.AmfiScheme
import com.darsh.expensetracker.feature.investments.domain.FundMath
import com.darsh.expensetracker.feature.investments.domain.FundShare
import com.darsh.expensetracker.feature.investments.domain.Sips
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Totals across every fund. */
data class InvestTotals(val investedPaise: Long, val valuePaise: Long) {
    val gainPaise: Long get() = valuePaise - investedPaise
    val gainTenths: Long? get() = FundMath.gainTenths(investedPaise, valuePaise)
}

/** The "Add fund" form. */
data class FundForm(
    val query: String = "",
    val picked: AmfiScheme? = null,
    val accountId: String? = null,
    val isElss: Boolean = false,
    val unitsText: String = "",
    val investedText: String = "",
    val error: String? = null,
)

/** A one-off purchase. */
data class BuyForm(val fundId: String, val amountText: String = "", val accountId: String? = null, val date: LocalDate = LocalDate.now(), val error: String? = null)

/** The SIP form. [split] holds fund ids and typed amounts. */
data class SipForm(
    val id: String?,
    val name: String = "",
    val dayText: String = "",
    val accountId: String? = null,
    val mode: String = Sips.AUTO,
    val totalText: String = "",
    val split: List<Pair<String, String>> = emptyList(),
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate? = null,
    val changeFrom: LocalDate? = null,
    val changeNote: String = "",
    val error: String? = null,
)

/** Investments under Settings > Your money (specs 6.5 to 6.7). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InvestmentsViewModel @Inject constructor(
    private val repo: InvestmentRepository,
    private val amfi: AmfiClient,
    private val navs: NavUpdater,
) : ViewModel() {
    /** How the last NAV download went (spec 6.7). */
    val navStatus: StateFlow<NavStatus> = navs.status

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Downloads today's NAVs now (the Refresh button). Uses the list already loaded in the last few minutes. */
    fun refreshNavs() {
        if (_refreshing.value) return
        _refreshing.value = true
        viewModelScope.launch {
            navs.update(maxAgeMs = 5 * 60_000L)
            _refreshing.value = false
        }
    }

    val funds: StateFlow<List<FundView>> = repo.observeFunds().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val sips: StateFlow<List<SipView>> = repo.observeSips().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val accounts: StateFlow<List<AccountWithBalance>> = repo.observeAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totals: StateFlow<InvestTotals> = repo.observeFunds()
        .map { list -> InvestTotals(list.sumOf { it.investedPaise }, list.sumOf { it.valuePaise }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InvestTotals(0, 0))

    fun today(): LocalDate = LocalDate.now()

    fun investmentAccounts(): List<AccountWithBalance> = accounts.value.filter { it.type == "INVESTMENT" && !it.isArchived }
    fun payingAccounts(): List<AccountWithBalance> = accounts.value.filter { it.type != "INVESTMENT" && it.type != "CREDIT_CARD" && !it.isArchived }

    // ----- Add fund -----

    private val _fundForm = MutableStateFlow(FundForm())
    val fundForm: StateFlow<FundForm> = _fundForm.asStateFlow()
    private val _schemes = MutableStateFlow<List<AmfiScheme>?>(null)
    private val _searchState = MutableStateFlow<String?>(null)
    /** "Loading the fund list…", an error, or null when ready. */
    val searchState: StateFlow<String?> = _searchState.asStateFlow()

    val results: StateFlow<List<AmfiScheme>> = _fundForm.map { it.query }
        .let { q -> kotlinx.coroutines.flow.combine(q, _schemes) { query, list -> if (list == null) emptyList() else Amfi.search(list, query) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun startAddFund() {
        _fundForm.value = FundForm(accountId = investmentAccounts().firstOrNull()?.id)
        if (_schemes.value == null) loadSchemes()
    }

    fun loadSchemes() {
        _searchState.value = "Loading the fund list from AMFI…"
        viewModelScope.launch {
            runCatching { amfi.schemes() }
                .onSuccess { _schemes.value = it; _searchState.value = null }
                .onFailure { _searchState.value = "Couldn't load the fund list. Check your internet and try again." }
        }
    }

    fun editFundForm(change: (FundForm) -> FundForm) { _fundForm.value = change(_fundForm.value).copy(error = null) }

    fun pick(scheme: AmfiScheme?) {
        val elss = scheme != null && (scheme.name.contains("ELSS", true) || scheme.name.contains("tax saver", true) || scheme.name.contains("tax saving", true))
        editFundForm { it.copy(picked = scheme, isElss = elss) }
    }

    fun saveFund(onDone: () -> Unit) {
        val f = _fundForm.value
        val scheme = f.picked ?: return
        val units = if (f.unitsText.isBlank()) null else FundMath.parseFourDecimals(f.unitsText)
        val invested = if (f.investedText.isBlank()) null else Money.parse(f.investedText)
        val error = when {
            f.accountId == null -> "Pick the investment account it sits in. Add one under Accounts first, for example Groww."
            f.unitsText.isNotBlank() && units == null -> "Enter units with up to 4 decimals"
            (units == null) != (invested == null) -> "Enter both the units you own and what you put in, or neither"
            else -> null
        }
        if (error != null) { _fundForm.value = f.copy(error = error); return }
        viewModelScope.launch {
            repo.addFund(scheme, f.accountId, f.isElss, units, invested, today())
            onDone()
        }
    }

    // ----- One fund -----

    private val _openFund = MutableStateFlow<String?>(null)
    val purchases: StateFlow<List<FundTransactionEntity>> = _openFund
        .flatMapLatest { id -> id?.let(repo::observeFundTransactions) ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun openFund(id: String) { _openFund.value = id }

    fun updateFund(fundId: String, accountId: String?, isElss: Boolean) = viewModelScope.launch { repo.updateFund(fundId, accountId, isElss) }

    /** Saves typed units for a purchase. Returns false when the text isn't a number of units. */
    fun setUnits(rowId: String, text: String): Boolean {
        val units = FundMath.parseFourDecimals(text)?.takeIf { it > 0 } ?: return false
        viewModelScope.launch { repo.setUnits(rowId, units) }
        return true
    }

    private val _buy = MutableStateFlow<BuyForm?>(null)
    val buy: StateFlow<BuyForm?> = _buy.asStateFlow()
    fun startBuy(fundId: String) { _buy.value = BuyForm(fundId, accountId = payingAccounts().firstOrNull()?.id, date = today()) }
    fun editBuy(change: (BuyForm) -> BuyForm) { _buy.value = _buy.value?.let(change)?.copy(error = null) }
    fun dismissBuy() { _buy.value = null }
    fun saveBuy() {
        val b = _buy.value ?: return
        val amount = Money.parse(b.amountText)?.takeIf { it > 0 }
        val account = b.accountId
        if (amount == null || account == null) { _buy.value = b.copy(error = if (amount == null) "Enter an amount above ₹0" else "Pick the account you paid from"); return }
        viewModelScope.launch { repo.buy(b.fundId, amount, b.date, account); _buy.value = null }
    }

    // ----- SIPs -----

    private val _sipForm = MutableStateFlow<SipForm?>(null)
    val sipForm: StateFlow<SipForm?> = _sipForm.asStateFlow()

    /** Set when a new SIP starts before its paying account's opening date (spec 10.1). */
    val sipOpeningClash: StateFlow<OpeningDates.Clash?> =
        combine(_sipForm, accounts) { f, list -> f?.takeIf { it.id == null }?.let { list.openingClash(it.startDate.toString(), listOf(it.accountId)) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun sipUseOpeningDate() {
        val c = sipOpeningClash.value ?: return
        editSip { it.copy(startDate = c.firstCountingDay) }
    }

    fun sipCountFromStart() = viewModelScope.launch {
        val c = sipOpeningClash.value ?: return@launch
        repo.moveOpeningDate(c.accounts.map { it.id }, c.entryDate.toString())
    }

    fun startNewSip() {
        _sipForm.value = SipForm(id = null, accountId = payingAccounts().firstOrNull()?.id, dayText = today().dayOfMonth.toString(), startDate = today())
    }

    fun startEditSip(id: String) {
        viewModelScope.launch {
            val v = repo.sip(id) ?: return@launch
            val cur = v.current
            _sipForm.value = SipForm(
                id = id, name = v.sip.name, dayText = v.sip.dayOfMonth.toString(), accountId = v.sip.accountId, mode = v.sip.mode,
                totalText = cur?.totalPaise?.let { rupees(it) }.orEmpty(), split = cur?.split?.map { it.fundId to rupees(it.amountPaise) }.orEmpty(),
                startDate = LocalDate.parse(v.sip.startDate), endDate = v.sip.endDate?.let(LocalDate::parse),
                changeFrom = LocalDate.parse(v.sip.nextDate),
            )
        }
    }

    fun editSip(change: (SipForm) -> SipForm) { _sipForm.value = _sipForm.value?.let(change)?.copy(error = null) }

    fun saveSip(onDone: (String) -> Unit) {
        val f = _sipForm.value ?: return
        val total = Money.parse(f.totalText) ?: 0
        val day = f.dayText.toIntOrNull()
        val split = f.split.map { (id, text) -> FundShare(id, Money.parse(text) ?: 0) }
        val funds = funds.value.associateBy { it.fund.id }
        val error = when {
            f.name.isBlank() -> "Give the SIP a name"
            day == null || day !in 1..31 -> "Enter a debit day from 1 to 31"
            f.accountId == null -> "Pick the account it's paid from"
            f.endDate != null && f.endDate < f.startDate -> "The end date is before the start"
            split.map { funds[it.fundId]?.fund?.accountId }.toSet().size > 1 -> "All funds of one SIP must be in the same investment account"
            else -> Sips.checkSplit(total, split)
        }
        if (error != null) { _sipForm.value = f.copy(error = error); return }
        viewModelScope.launch {
            val id = repo.saveSip(f.id, SipInput(f.name, day!!, f.accountId!!, f.mode, total, split, f.startDate, f.endDate, f.changeFrom, f.changeNote), today())
            _sipForm.value = null
            onDone(id)
        }
    }

    fun record(sipId: String, date: LocalDate) = viewModelScope.launch { repo.recordInstalment(sipId, date) }
    fun skip(sipId: String) = viewModelScope.launch { repo.skip(sipId) }
    fun setStatus(sipId: String, status: String) = viewModelScope.launch { repo.setStatus(sipId, status, today()) }

    private fun rupees(paise: Long): String = (paise / 100).toString() + if (paise % 100 != 0L) "." + (paise % 100).toString().padStart(2, '0') else ""
    /** Paid on Coming up (spec 14.3): records that instalment. Returns the new entry's id, or null if it was already paid. */
    suspend fun payDue(sipId: String, due: java.time.LocalDate): String? = repo.payDue(sipId, due, java.time.LocalDate.now())

}
