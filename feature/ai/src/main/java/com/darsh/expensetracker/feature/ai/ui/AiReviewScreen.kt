package com.darsh.expensetracker.feature.ai.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import com.darsh.expensetracker.core.database.entity.AiReportEntity
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.Spacing

/** One saved review (spec 8.4): read it, copy it, share it or delete it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiReviewScreen(viewModel: AiViewModel, reviewId: String, onBack: () -> Unit, onDeleted: (String) -> Unit) {
    var review by remember { mutableStateOf<AiReportEntity?>(null) }
    var askDelete by remember { mutableStateOf(false) }
    LaunchedEffect(reviewId) { review = viewModel.review(reviewId) }
    val context = LocalContext.current
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(review?.let(::reviewTitle) ?: "Review") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = {
                    val r = review
                    if (r != null) {
                        IconButton(onClick = { clipboard.setText(AnnotatedString(r.content)) }) { AppIconView(AppIcon.Copy, "Copy") }
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, reviewTitle(r) + "\n\n" + r.content)
                            context.startActivity(Intent.createChooser(send, "Share review"))
                        }) { AppIconView(AppIcon.Share, "Share") }
                        // Ask first: there is no Undo bar (D-44).
                        IconButton(onClick = { askDelete = true }) { AppIconView(AppIcon.Delete, "Delete") }
                        if (askDelete) {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { askDelete = false },
                                title = { Text("Delete this review?") },
                                text = { Text("It can't be brought back.") },
                                confirmButton = { androidx.compose.material3.TextButton(onClick = { askDelete = false; viewModel.delete(r.id); onDeleted(r.id) }) { Text("Delete") } },
                                dismissButton = { androidx.compose.material3.TextButton(onClick = { askDelete = false }) { Text("Cancel") } },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        val r = review ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            SelectionContainer { MarkdownText(r.content) }
            HorizontalDivider()
            Text(reviewSubtitle(r), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Written by an AI from your totals. Reports has the exact figures.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
