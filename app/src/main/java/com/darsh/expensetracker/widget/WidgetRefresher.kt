package com.darsh.expensetracker.widget

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce

/**
 * Asks the widget to redraw a moment after anything it shows changes: an entry added, edited or
 * deleted in the app or from quick add, or brought in by a sync (spec 9.2). Changes close together
 * cause one redraw.
 */
class WidgetRefresher(
    private val changes: Flow<Any>,
    private val debounceMs: Long = DEBOUNCE_MS,
    private val refresh: suspend () -> Unit,
) {
    @OptIn(FlowPreview::class)
    suspend fun run() = changes.debounce(debounceMs).collect { refresh() }

    companion object {
        const val DEBOUNCE_MS = 1_500L
    }
}
