package com.darsh.expensetracker.feature.ai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummaryKind
import com.darsh.expensetracker.feature.ai.data.AiSummaryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** The AI section of Reports. For now: "What the AI sees" (spec 8.2). */
@HiltViewModel
class AiViewModel @Inject constructor(private val summaries: AiSummaryRepository) : ViewModel() {
    /** Which summary is shown: chat, or a review of last month. */
    enum class Preview(val label: String) { LAST_MONTH("Review of last month"), CHAT("Chat") }

    private val _preview = MutableStateFlow(Preview.LAST_MONTH)
    val preview: StateFlow<Preview> = _preview

    private val _text = MutableStateFlow<String?>(null)
    val text: StateFlow<String?> = _text

    init { load() }

    fun show(p: Preview) {
        _preview.value = p
        load()
    }

    private fun load() {
        _text.value = null
        viewModelScope.launch {
            val today = LocalDate.now()
            val scope = when (_preview.value) {
                Preview.CHAT -> AiScope.chat(today)
                Preview.LAST_MONTH -> monthScope(YearMonth.from(today).minusMonths(1), today)
            }
            _text.value = summaries.build(scope).text
        }
    }

    companion object {
        private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy")
        private val MONTH_ONLY = DateTimeFormatter.ofPattern("MMMM")

        /** A review of one whole month, compared with the month before. */
        fun monthScope(month: YearMonth, today: LocalDate): AiScope {
            val before = month.minusMonths(1)
            return AiScope(
                AiSummaryKind.REPORT, month.atDay(1), month.atEndOfMonth(), before.atDay(1), before.atEndOfMonth(), today,
                month.format(MONTH_YEAR), before.format(if (before.year == month.year) MONTH_ONLY else MONTH_YEAR),
            )
        }
    }
}
