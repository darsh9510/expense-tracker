package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * A Home card in its calm form (spec 17.1): the title, one main number and one short line. Tapping it opens the
 * card's sheet. [tag] names it for tests ("home-accounts" and so on).
 */
@Composable
fun SummaryCard(
    title: String,
    main: String,
    line: String?,
    tag: String,
    onOpen: () -> Unit,
    mainColor: Color = Color.Unspecified,
) {
    AppCard(Modifier.clickable(onClickLabel = "Open $title", onClick = onOpen).testTag(tag)) {
        Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    main,
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (mainColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else mainColor,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
                line?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.xs))
                }
            }
            AppIconView(AppIcon.ChevronRight, contentDescription = null, size = 20.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The bottom sheet behind a Home card (spec 17.1), like Safe to spend's (D-72): a title, the card's full list (it
 * scrolls inside the sheet) and one button for the full page. Swipe down, tap outside or Back to close.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeSheet(
    title: String,
    tag: String,
    onClose: () -> Unit,
    /** The button for the full page, or null when the sheet already holds everything. */
    seeAll: String?,
    onSeeAll: () -> Unit = {},
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.md).navigationBarsPadding().verticalScroll(rememberScrollState()).testTag(tag),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.height(Spacing.xs))
            content()
            if (seeAll != null) OutlinedButton(onClick = { onClose(); onSeeAll() }, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("$tag-all")) {
                Text(seeAll)
            }
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}
