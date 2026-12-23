package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.HomeSheet
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.core.designsystem.SummaryCard
import com.darsh.expensetracker.feature.planning.domain.YearlyCost
import com.darsh.expensetracker.feature.planning.domain.YearlyCosts
import java.time.LocalDate

/** Route that opens the subscription form with Yearly already chosen (spec 18.2). */
const val ROUTE_YEARLY_COST_NEW = "subscription_new_yearly"

/**
 * Plan's Yearly costs card (spec 18.2): what to put aside this month and one line. Tap it for a sheet listing each
 * cost with its monthly share. With none yet, one line and one button (spec 17.8).
 */
@Composable
fun YearlyCostsCard(costs: List<YearlyCost>, today: LocalDate, onOpenRoute: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    if (costs.isEmpty()) {
        AppCard(Modifier.testTag("yearly-costs")) {
            Column(Modifier.fillMaxWidth().padding(Spacing.md)) {
                Text("Yearly costs", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(YearlyCosts.line(costs, today), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { onOpenRoute(ROUTE_YEARLY_COST_NEW) }, modifier = Modifier.padding(top = Spacing.sm).testTag("yearly-add")) {
                    AppIconView(AppIcon.Add, null, size = 18.dp)
                    Text("Add a yearly cost", Modifier.padding(start = Spacing.sm))
                }
            }
        }
        return
    }
    SummaryCard(
        title = "Yearly costs",
        main = YearlyCosts.headline(costs, today),
        line = YearlyCosts.line(costs, today),
        tag = "yearly-costs",
        onOpen = { open = true },
    )
    if (open) HomeSheet(
        title = "Yearly costs",
        tag = "yearly-sheet",
        onClose = { open = false },
        seeAll = "Add a yearly cost",
        onSeeAll = { open = false; onOpenRoute(ROUTE_YEARLY_COST_NEW) },
        subtitle = "Each is spread over 12 months and left out of Safe to spend. In the month it's due, the bill itself counts instead.",
    ) {
        costs.forEach { c ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Open ${c.name}") { open = false; onOpenRoute("subscription:${c.id}") },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(c.name, style = MaterialTheme.typography.bodyLarge)
                    Text(YearlyCosts.rowText(c, today), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
