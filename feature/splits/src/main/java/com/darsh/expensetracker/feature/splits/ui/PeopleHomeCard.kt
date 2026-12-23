package com.darsh.expensetracker.feature.splits.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.HomeSheet
import com.darsh.expensetracker.core.designsystem.SummaryCard
import com.darsh.expensetracker.core.common.HomeLines
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.core.designsystem.StatTile
import com.darsh.expensetracker.feature.splits.domain.People

/**
 * The People card on Home (spec 11.2), calm since spec 17.1: what you're owed, with what you owe and how many people
 * on one line. Tap for a sheet with the totals and everyone who isn't settled up.
 */
@Composable
fun PeopleHomeCard(
    viewModel: PeopleViewModel,
    showTotals: Boolean = true,
    showTop: Boolean = true,
    onOpen: () -> Unit,
    onOpenPerson: (String) -> Unit,
    canOpen: () -> Boolean = { true },
) {
    val people by viewModel.people.collectAsStateWithLifecycle()
    val s = People.homeSummary(people)
    val owing = people.filter { it.balancePaise != 0L }.sortedByDescending { kotlin.math.abs(it.balancePaise) }
    var open by remember { mutableStateOf(false) }
    if (people.isEmpty()) {
        SectionHeading("People")
        TextButton(onClick = onOpen) { Text("Add people to split bills with") }
        return
    }
    SummaryCard(
        title = "People",
        main = Money.formatList(s.owedToYouPaise) + " owed to you",
        line = if (owing.isEmpty()) "Everyone is settled up" else HomeLines.people(s.youOwePaise, owing.size),
        tag = "home-people",
        onOpen = { if (canOpen()) open = true },
    )
    if (open) HomeSheet(title = "People", tag = "people-sheet", onClose = { open = false }, seeAll = "All people", onSeeAll = onOpen) {
        if (showTotals) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatTile("Owed to you", Money.formatList(s.owedToYouPaise), AppTheme.money.income, Modifier.weight(1f))
            StatTile("You owe", Money.formatList(s.youOwePaise), AppTheme.money.expense, Modifier.weight(1f))
        }
        if (!showTop) {
            // Only the totals.
        } else if (owing.isEmpty()) {
            Text("Everyone is settled up.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            if (showTotals) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            owing.forEach { p ->
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "Open ${p.name}") { open = false; onOpenPerson(p.id) }.padding(vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(p.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        (if (p.balancePaise > 0) "owes you " else "you owe ") + Money.formatList(kotlin.math.abs(p.balancePaise)),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (p.balancePaise > 0) AppTheme.money.income else AppTheme.money.expense,
                    )
                }
            }
        }
    }
}
