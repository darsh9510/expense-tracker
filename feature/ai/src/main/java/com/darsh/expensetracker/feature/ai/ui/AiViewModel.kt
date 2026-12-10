package com.darsh.expensetracker.feature.ai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.database.entity.AiReportEntity
import com.darsh.expensetracker.feature.ai.data.AiReportRepository
import com.darsh.expensetracker.feature.ai.data.AiSummaryRepository
import com.darsh.expensetracker.feature.ai.data.WriteResult
import com.darsh.expensetracker.feature.ai.domain.AiPeriodChoice
import com.darsh.expensetracker.feature.ai.domain.AiPeriods
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/**
 * Reports > AI: saved reviews, writing a new one (spec 8.4) and "What the AI sees" (spec 8.2).
 * Kept by the app shell, so a review keeps being written when you leave the screen.
 */
@HiltViewModel
class AiViewModel @Inject constructor(
    private val summaries: AiSummaryRepository,
    private val reports: AiReportRepository,
) : ViewModel() {

    val reviews: StateFlow<List<AiReportEntity>> = reports.observeReports().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** While a review is being written: its period's name. */
    private val _writing = MutableStateFlow<String?>(null)
    val writing: StateFlow<String?> = _writing

    /** The last try's problem, to show with Try again. */
    data class Problem(val message: String, val retry: (() -> Unit)?, val needsSignIn: Boolean = false)
    private val _problem = MutableStateFlow<Problem?>(null)
    val problem: StateFlow<Problem?> = _problem

    /** A review that just finished, to open. Cleared once opened. */
    private val _opened = MutableStateFlow<String?>(null)
    val opened: StateFlow<String?> = _opened

    fun write(choice: AiPeriodChoice, from: LocalDate? = null, to: LocalDate? = null) {
        if (_writing.value != null) return
        val scope = AiPeriods.scope(choice, LocalDate.now(), from, to)
        _problem.value = null
        _writing.value = scope.label
        viewModelScope.launch {
            val result = runCatching { reports.write(scope, monthly = false) }.getOrElse { WriteResult.Failed(com.darsh.expensetracker.feature.ai.domain.AiFailure.FAILED) }
            _writing.value = null
            when (result) {
                WriteResult.Empty -> _problem.value = Problem("Nothing to review in this period.", null)
                is WriteResult.Failed -> _problem.value = Problem(result.failure.message, { write(choice, from, to) }, result.failure == com.darsh.expensetracker.feature.ai.domain.AiFailure.NOT_SIGNED_IN)
                is WriteResult.Saved -> _opened.value = result.id
            }
        }
    }

    fun clearProblem() { _problem.value = null }
    fun clearOpened() { _opened.value = null }

    suspend fun review(id: String): AiReportEntity? = reports.get(id)

    fun delete(id: String) = viewModelScope.launch { reports.delete(id) }
    fun undoDelete(id: String) = viewModelScope.launch { reports.undoDelete(id) }

    // ----- What the AI sees (spec 8.2) -----

    enum class Preview(val label: String) { LAST_MONTH("Review of last month"), CHAT("Chat") }

    private val _preview = MutableStateFlow(Preview.LAST_MONTH)
    val preview: StateFlow<Preview> = _preview

    private val _previewText = MutableStateFlow<String?>(null)
    val text: StateFlow<String?> = _previewText

    fun show(p: Preview) {
        _preview.value = p
        _previewText.value = null
        viewModelScope.launch {
            val today = LocalDate.now()
            val scope: AiScope = when (p) {
                Preview.CHAT -> AiScope.chat(today)
                Preview.LAST_MONTH -> AiPeriods.month(YearMonth.from(today).minusMonths(1), today)
            }
            _previewText.value = summaries.build(scope).text
        }
    }
}
