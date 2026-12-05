package com.darsh.expensetracker.feature.reports.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.feature.reports.data.ReportRepository
import com.darsh.expensetracker.feature.reports.domain.Change
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

/** The Reports tab (v0.5). Every report uses the period picked here (spec 5.1). */
@HiltViewModel
class ReportsViewModel @Inject constructor(private val reports: ReportRepository) : ViewModel() {

    private val _period = MutableStateFlow(Period.of(PeriodKind.MONTH, LocalDate.now()))
    val period: StateFlow<Period> = _period.asStateFlow()

    /** The headline: spent and income, each compared with the period before. */
    data class Headline(
        val period: Period,
        val spent: Change,
        val income: Change,
        /** Entries of the period itself (not the one before). */
        val entries: List<ReportEntry>,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val headline: StateFlow<Headline?> = _period.flatMapLatest { p ->
        reports.observeWithPrevious(p).map { all ->
            val now = ReportMath.totals(all, p)
            val before = ReportMath.totals(all, p.previous())
            Headline(p, Change(now.spentPaise, before.spentPaise), Change(now.incomePaise, before.incomePaise), ReportMath.inPeriod(all, p))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Switches kind, keeping the day the current period starts on (or today, if that's in it). */
    fun pickKind(kind: PeriodKind) {
        val p = _period.value
        if (kind == p.kind) return
        val today = LocalDate.now()
        val anchor = if (p.isCurrent(today)) today else p.start
        _period.value = if (kind == PeriodKind.CUSTOM) Period(PeriodKind.CUSTOM, p.start, minOf(p.end, maxOf(p.start, today))) else Period.of(kind, anchor)
    }

    /** A custom range from the date picker. Returns an error to show, or null. */
    fun pickRange(start: LocalDate, end: LocalDate): String? =
        Period.custom(start, end).fold(onSuccess = { _period.value = it; null }, onFailure = { it.message })

    fun previous() { _period.value = _period.value.previous() }

    fun next() { if (_period.value.hasNext(LocalDate.now())) _period.value = _period.value.next() }
}
