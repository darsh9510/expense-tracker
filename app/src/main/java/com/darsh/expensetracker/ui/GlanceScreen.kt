package com.darsh.expensetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.OpeningDates
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.glance.DataGlance
import com.darsh.expensetracker.core.database.glance.DataGlances
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.LoadingRows
import com.darsh.expensetracker.core.designsystem.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Settings > Your data > Your data at a glance (spec 10.3). Read fresh every time the screen opens. */
@HiltViewModel
class GlanceViewModel @Inject constructor(private val db: AppDatabase) : ViewModel() {
    private val _glance = MutableStateFlow<DataGlance?>(null)
    val glance: StateFlow<DataGlance?> = _glance.asStateFlow()

    fun refresh() {
        _glance.value = null
        viewModelScope.launch(Dispatchers.IO) { _glance.value = DataGlances.read(db) }
    }
}

/** Counts to compare before and after a restore. Nothing to tap (spec 10.3). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlanceScreen(viewModel: GlanceViewModel, onBack: () -> Unit) {
    val glance by viewModel.glance.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Your data at a glance") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                "Take a screenshot of this before you restore, then compare it afterwards. Deleted entries in Trash are not counted.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val g = glance
            if (g == null) {
                LoadingRows()
            } else {
                AppCard {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        g.counts.forEach { GlanceRow(it.label, "%,d".format(it.count)) }
                        GlanceRow("Oldest entry", g.oldestEntry?.let { OpeningDates.long(LocalDate.parse(it)) } ?: "None")
                        GlanceRow("Newest entry", g.newestEntry?.let { OpeningDates.long(LocalDate.parse(it)) } ?: "None")
                        GlanceRow("All account balances", Money.formatDetail(g.balancesPaise))
                    }
                }
            }
        }
    }
}

@Composable
private fun GlanceRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().testTag("glance_$label")) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
