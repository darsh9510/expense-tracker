package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Saved twice? (spec 15.5): an amber line under the amount, such as "Same as ₹450 Food at 1:10 PM today". It never
 * stops Save. With [onOpen], tapping it opens that earlier entry.
 */
@Composable
fun SavedTwiceNote(text: String, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) {
    val amber = MaterialTheme.colorScheme.tertiary
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.fillMaxWidth().testTag("saved-twice").clip(shape)
            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f), shape)
            .then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open it", onClick = onOpen) else Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconView(AppIcon.Copy, null, tint = amber, size = 18.dp)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (onOpen != null) AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
    }
}
