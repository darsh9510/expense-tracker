package com.darsh.expensetracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing

/** One "Your money" shortcut on Plan (spec 12.6). */
data class MoneyShortcut(val name: String, val icon: AppIcon, val onClick: () -> Unit)

/**
 * The "Your money" buttons at the top of Plan (spec 12.6): round buttons with a name underneath, three to a row,
 * so every one is in view without scrolling sideways (D-62). Long names wrap to two lines rather than being cut.
 */
@Composable
fun MoneyShortcuts(shortcuts: List<MoneyShortcut>) {
    Column {
        SectionHeading("Your money")
        shortcuts.chunked(PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                row.forEach { s ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.Button, onClick = s.onClick)
                            .padding(vertical = Spacing.sm)
                            .testTag("shortcut-${s.name}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        IconBubble(s.icon, MaterialTheme.colorScheme.primary, size = 48.dp)
                        Text(
                            s.name,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            modifier = Modifier.padding(top = Spacing.xs),
                        )
                    }
                }
                // Keeps the last row's buttons the same width as the rows above.
                repeat(PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private const val PER_ROW = 3
