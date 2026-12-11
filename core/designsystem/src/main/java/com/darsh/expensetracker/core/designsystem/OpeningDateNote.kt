package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.common.OpeningDates

/**
 * The amber line shown when an entry is dated before its account's opening date (spec 10.1).
 * Part of the screen, never a pop-up (D-44). [onUse] moves the entry's date, [onCountFrom] moves the opening date back.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpeningDateNote(clash: OpeningDates.Clash, onUse: (() -> Unit)?, onCountFrom: () -> Unit, modifier: Modifier = Modifier) {
    val amber = MaterialTheme.colorScheme.tertiary
    Column(
        modifier.fillMaxWidth().testTag("opening-date-note")
            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            AppIconView(AppIcon.Calendar, null, tint = amber, size = 18.dp)
            Spacer(Modifier.width(8.dp))
            Text(clash.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(clash.countFromNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onUse != null) OutlinedButton(onClick = onUse, modifier = Modifier.testTag("opening-use")) { Text(clash.useLabel, color = amber) }
            OutlinedButton(onClick = onCountFrom, modifier = Modifier.testTag("opening-count-from")) { Text(clash.countFromLabel, color = amber) }
        }
    }
}
