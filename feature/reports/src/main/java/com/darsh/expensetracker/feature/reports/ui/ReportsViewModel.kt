package com.darsh.expensetracker.feature.reports.ui

import com.darsh.expensetracker.core.common.StartupTimes
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.feature.reports.data.Exporter
import com.darsh.expensetracker.feature.reports.data.NetWorthRepository
import com.darsh.expensetracker.feature.reports.data.ReportRepository
import com.darsh.expensetracker.feature.reports.domain.Breakdown
import com.darsh.expensetracker.feature.reports.domain.BreakdownLine
import com.darsh.expensetracker.feature.reports.domain.CalendarMonth
import com.darsh.expensetracker.feature.reports.domain.CategoryInfo
import com.darsh.expensetracker.feature.reports.domain.CsvExport
import com.darsh.expensetracker.feature.reports.domain.CsvRow
import com.darsh.expensetracker.feature.reports.domain.Change
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.NetWorth
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.ReportFilter
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import com.darsh.expensetracker.feature.reports.domain.Savings
import com.darsh.expensetracker.feature.reports.domain.SavingsBar
import com.darsh.expensetracker.feature.reports.domain.SavingsTrend
import com.darsh.expensetracker.feature.reports.domain.SpendingCalendar
import com.darsh.expensetracker.feature.reports.domain.TopSpend
import com.darsh.expensetracker.feature.reports.domain.TrendBar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** The Reports tab (v0.5). Every report uses the period picked here (spec 5.1). */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val reports: ReportRepository,
    private val netWorthRepo: NetWorthRepository,
    private val settings: com.darsh.expensetracker.core.database.SettingsStore,
) : ViewModel() {

    /** Net worth at each of the last 12 month ends (spec 5.7). Filters never apply to it. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val netWorth: StateFlow<List<Pair<YearMonth, NetWorth>>?> =
        com.darsh.expensetracker.core.common.AppDay.days().flatMapLatest { netWorthRepo.observeHistory(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Past month ends are saved the first time the screen opens, then each morning (spec 5.7).
    // This model is made when the app opens, so it waits until Home has loaded (issue 76).
    init {
        viewModelScope.launch {
            kotlinx.coroutines.delay(com.darsh.expensetracker.core.common.StartupWork.DELAY_SECONDS * 1_000)
            StartupTimes.mark("Net worth history: started")
            netWorthRepo.refreshSnapshots()
            StartupTimes.mark("Net worth history: done")
        }
    }


    private val _period = MutableStateFlow(Period.of(PeriodKind.MONTH, LocalDate.now()))
    val period: StateFlow<Period> = _period.asStateFlow()

    init {
        // A month start day read or changed after this model was made (spec 18.1): the Month period follows it.
        viewModelScope.launch {
            com.darsh.expensetracker.core.common.PayMonth.day.collect {
                val p = _period.value
                if (p.kind == PeriodKind.MONTH) _period.value = Period.of(PeriodKind.MONTH, minOf(p.end, LocalDate.now()))
            }
        }
    }

    /** Spending or income by category (spec 5.2). */
    private val _showIncome = MutableStateFlow(false)
    val showIncome: StateFlow<Boolean> = _showIncome.asStateFlow()

    /** The category opened to its subcategories, or null for all categories (spec 5.2). */
    private val _openCategory = MutableStateFlow<String?>(null)
    val openCategory: StateFlow<String?> = _openCategory.asStateFlow()

    /** The trend chart's category, or null for all spending (spec 5.3). */
    private val _trendCategory = MutableStateFlow<String?>(null)
    val trendCategory: StateFlow<String?> = _trendCategory.asStateFlow()

    /** What every report is narrowed to (spec 5.8). Kept while moving between periods, gone when the app closes. */
    private val _filter = MutableStateFlow(ReportFilter())
    val filter: StateFlow<ReportFilter> = _filter.asStateFlow()

    val choices: StateFlow<ReportRepository.Choices?> =
        reports.observeChoices().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val categories: StateFlow<Map<String, CategoryInfo>> =
        reports.observeCategories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Everything the report shows for one period. */
    data class Report(
        val period: Period,
        val spent: Change,
        val income: Change,
        /** Entries of the period itself (not the one before). */
        val entries: List<ReportEntry>,
        val lines: List<BreakdownLine>,
        val slices: List<BreakdownLine>,
        val top: List<TopSpend>,
        /** Spending by top-level category, whatever the breakdown shows: the trend's category choices. */
        val spentLines: List<BreakdownLine>,
        /** Income by category, for income vs spending (spec 5.5). */
        val incomeLines: List<BreakdownLine>,
        val savings: Savings,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val entries = _period.flatMapLatest { p -> reports.observeWithPrevious(p).map { p to it } }

    val report: StateFlow<Report?> = combine(entries, categories, _showIncome, _openCategory, _filter) { (p, unfiltered), cats, income, open, filter ->
        val all = filter.apply(unfiltered)
        val now = ReportMath.inPeriod(all, p)
        val before = ReportMath.inPeriod(all, p.previous())
        val nowTotals = ReportMath.totals(all, p)
        val beforeTotals = ReportMath.totals(all, p.previous())
        val lines = Breakdown.lines(now, before, cats, income = income, parentId = open)
        Report(
            period = p,
            spent = Change(nowTotals.spentPaise, beforeTotals.spentPaise),
            income = Change(nowTotals.incomePaise, beforeTotals.incomePaise),
            entries = now,
            lines = lines,
            slices = Breakdown.chartSlices(lines),
            top = Breakdown.topSpends(now),
            spentLines = if (!income && open == null) lines else Breakdown.lines(now, before, cats),
            incomeLines = if (income && open == null) lines else Breakdown.lines(now, before, cats, income = true),
            savings = Savings(nowTotals.incomePaise, nowTotals.spentPaise),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // ----- Your year in review (spec 18.5) -----

    private val _reviewYear = MutableStateFlow<Int?>(null)

    /** The pages for the open year, or null while they load or when none is open. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val review: StateFlow<Pair<Int, List<com.darsh.expensetracker.feature.reports.domain.YearReview.Page>>?> = _reviewYear.flatMapLatest { y ->
        if (y == null) flowOf(null)
        else {
            val p = com.darsh.expensetracker.feature.reports.domain.YearReview.period(y)
            combine(reports.observe(p.start, p.end), categories, reports.observeFirstDate(), reports.observeChoices()) { list, cats, first, ch ->
                y to com.darsh.expensetracker.feature.reports.domain.YearReview.pages(
                    y, list, cats, LocalDate.now(), first, com.darsh.expensetracker.feature.reports.domain.BankChargesLine.tagId(ch.tags),
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun openReview(year: Int) { _reviewYear.value = year }

    /**
     * Last year, when Home shows "Your 2026 in review is ready": through January, for a year with entries, until the line
     * is closed for that year. Null otherwise.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val homeReviewYear: StateFlow<Int?> = settings.observeString(com.darsh.expensetracker.core.database.SettingsStore.Key.YearReviewHidden).flatMapLatest { hidden ->
        val today = LocalDate.now()
        val last = com.darsh.expensetracker.feature.reports.domain.YearReview.period(today.year - 1)
        if (today.month != java.time.Month.JANUARY || hidden.toIntOrNull() == last.start.year) flowOf(null)
        else reports.observe(last.start, last.end).map { list ->
            last.start.year.takeIf { com.darsh.expensetracker.feature.reports.domain.YearReview.showHomeLine(today, hidden.toIntOrNull(), list.isNotEmpty()) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Closing the Home line hides it until next January (spec 18.5). */
    fun hideHomeReview(year: Int) = viewModelScope.launch {
        settings.set(com.darsh.expensetracker.core.database.SettingsStore.Key.YearReviewHidden, year.toString())
    }

    /** The Bank charges line for the period (spec 18.4), or null when it has none. */
    val bankCharges: StateFlow<com.darsh.expensetracker.feature.reports.domain.BankChargesLine?> = combine(report, choices) { r, c ->
        r?.let { com.darsh.expensetracker.feature.reports.domain.BankChargesLine.of(it.entries, c?.let { ch -> com.darsh.expensetracker.feature.reports.domain.BankChargesLine.tagId(ch.tags) }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Tapping the Bank charges line narrows the report to the tag's entries (spec 18.4). */
    fun showBankCharges(tagId: String) { if (tagId !in _filter.value.tags) _filter.value = _filter.value.toggle(ReportFilter.Kind.TAG, tagId) }

    /** The trend chart's bars and their average (spec 5.3), and income vs spending per bar (spec 5.5). */
    data class Trend(val bars: List<TrendBar>, val average: Long?, val savings: List<SavingsBar>)

    @OptIn(ExperimentalCoroutinesApi::class)
    val trend: StateFlow<Trend?> = _period.flatMapLatest { p ->
        val bars = Breakdown.trendPeriods(p)
        combine(reports.observe(bars.first().start, bars.last().end), reports.observeFirstDate(), _trendCategory, _filter) { unfiltered, first, cat, filter ->
            val list = filter.apply(unfiltered)
            val t = Breakdown.trend(list, bars, first, LocalDate.now(), cat)
            Trend(t, Breakdown.average(t), SavingsTrend.bars(list, bars, first, LocalDate.now()))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Switches kind, keeping the day the current period starts on (or today, if that's in it). */
    /** This week, from a tapped weekly recap (spec 13.6). */
    fun showThisWeek() {
        _period.value = Period.of(PeriodKind.WEEK, LocalDate.now())
        _tab.value = com.darsh.expensetracker.feature.reports.domain.ReportTab.FIRST
    }

    private val _tab = MutableStateFlow(com.darsh.expensetracker.feature.reports.domain.ReportTab.FIRST)
    /** The tab Reports shows (spec 17.7), kept while the app is open. */
    val tab: StateFlow<com.darsh.expensetracker.feature.reports.domain.ReportTab> = _tab

    fun setTab(t: com.darsh.expensetracker.feature.reports.domain.ReportTab) { _tab.value = t }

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

    /** Opens a period from a trend bar. */
    fun open(period: Period) { _period.value = period }

    fun previous() { _period.value = _period.value.previous() }

    fun next() { if (_period.value.hasNext(LocalDate.now())) _period.value = _period.value.next() }

    fun showIncome(show: Boolean) { _showIncome.value = show; _openCategory.value = null }

    fun openCategory(id: String?) { _openCategory.value = id }

    fun pickTrendCategory(id: String?) { _trendCategory.value = id }

    // ----- Calendar (spec 5.6) -----

    /** The month on the calendar, or null when the calendar is closed. */
    private val _calendarMonth = MutableStateFlow<YearMonth?>(null)
    val calendarMonth: StateFlow<YearMonth?> = _calendarMonth.asStateFlow()

    /** The calendar's month with its entries (filters applied), or null when closed. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val calendar: StateFlow<Pair<CalendarMonth, List<ReportEntry>>?> = _calendarMonth.flatMapLatest { m ->
        if (m == null) flowOf(null)
        else combine(reports.observe(com.darsh.expensetracker.core.common.PayMonth.start(m), com.darsh.expensetracker.core.common.PayMonth.end(m)), _filter, reports.observeFirstDate()) { list, filter, first ->
            val mine = filter.apply(list)
            SpendingCalendar.month(mine, m, LocalDate.now(), first) to mine
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Opens the calendar on the month the period starts in. */
    fun openCalendar() { _calendarMonth.value = com.darsh.expensetracker.core.common.PayMonth.of(minOf(_period.value.start, LocalDate.now())) }

    fun closeCalendar() { _calendarMonth.value = null }

    fun calendarStep(months: Long) { _calendarMonth.value = _calendarMonth.value?.plusMonths(months) }

    // ----- Export (spec 5.9) -----

    private val _exporting = MutableStateFlow(false)
    val exporting: StateFlow<Boolean> = _exporting.asStateFlow()

    /** Writes the period's entries (filters applied) as CSV and opens the share sheet. */
    fun exportCsv(context: Context) = viewModelScope.launch {
        _exporting.value = true
        try {
            val p = _period.value
            val list = _filter.value.apply(reports.observe(p.start, p.end, byOwnDate = true).first())
            val c = choices.value ?: reports.observeChoices().first()
            val cats = categories.value.ifEmpty { reports.observeCategories().first() }
            fun name(pairs: List<Pair<String, String>>, id: String?) = id?.let { i -> pairs.firstOrNull { it.first == i }?.second }.orEmpty()
            val rows = list.map { e ->
                CsvRow(
                    date = e.date, type = e.type, amountPaise = e.amountPaise, mySharePaise = e.mySharePaise,
                    account = name(c.accounts, e.accountId), toAccount = name(c.accounts, e.toAccountId),
                    category = e.categoryId?.let { cats[it]?.name }.orEmpty(), subcategory = e.subcategoryId?.let { cats[it]?.name }.orEmpty(),
                    tags = e.tagIds.map { "#" + name(c.tags, it) }.sorted(), people = e.personIds.map { name(c.people, it) }.sorted(),
                    note = e.note.orEmpty(),
                )
            }
            val uri = Exporter.writeCsv(context, CsvExport.fileName("expenses", p, "csv"), CsvExport.build(rows))
            Exporter.share(context, uri, "text/csv", "Share entries")
        } finally {
            _exporting.value = false
        }
    }

    /** Draws this report as a PDF and opens the share sheet. */
    fun exportPdf(context: Context) = viewModelScope.launch {
        val r = report.value ?: return@launch
        _exporting.value = true
        try {
            val cats = categories.value
            val c = choices.value
            val f = _filter.value
            val filterText = if (f.isEmpty) null else {
                fun names(ids: Set<String>, pairs: List<Pair<String, String>>?) = ids.map { id -> pairs?.firstOrNull { it.first == id }?.second ?: "Unknown" }
                (names(f.accounts, c?.accounts) + f.categories.map { cats[it]?.name ?: "Unknown" } + names(f.tags, c?.tags).map { "#$it" } + names(f.people, c?.people))
                    .joinToString(", ")
            }
            val spendLines = r.spentLines
            val top = r.top.take(10).map { t ->
                val cat = t.entry.categoryId?.let { cats[it]?.name }
                Triple(
                    t.entry.note?.takeIf { it.isNotBlank() } ?: cat ?: "Entry",
                    listOfNotNull(cat, LocalDate.parse(t.entry.date).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy"))).joinToString(" · "),
                    t.netPaise,
                )
            }
            val pdf = Exporter.PdfReport(r.period, filterText, r.spent, r.income, r.period.previousName(), r.savings, spendLines, top, r.incomeLines)
            val uri = Exporter.writePdf(context, CsvExport.fileName("report", r.period, "pdf"), pdf)
            Exporter.share(context, uri, "application/pdf", "Share report")
        } finally {
            _exporting.value = false
        }
    }

    fun toggleFilter(kind: ReportFilter.Kind, id: String) { _filter.value = _filter.value.toggle(kind, id) }

    /** The filter sheet's category picks (issue 192). */
    fun setFilter(f: ReportFilter) { _filter.value = f }

    fun clearFilters() { _filter.value = ReportFilter() }
}
