package com.darsh.expensetracker.feature.ai.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.Spacing

/**
 * "What the AI sees" (spec 8.2): the exact text that is sent, with people's names already hidden, so you can
 * check that it holds only totals.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSeesScreen(viewModel: AiViewModel, onBack: () -> Unit) {
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    val text by viewModel.text.collectAsStateWithLifecycle()
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    LaunchedEffect(Unit) { viewModel.show(preview) }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("What the AI sees") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                "This is everything the AI gets: totals only, never notes or single entries. People are shown as Person 1, Person 2, and the app puts their names back in the answer.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AiViewModel.Preview.entries.forEach { p ->
                    FilterChip(selected = p == preview, onClick = { viewModel.show(p) }, label = { Text(p.label) })
                }
            }
            val t = text
            if (t == null) {
                CircularProgressIndicator()
            } else {
                Text("${t.length} characters", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SecondaryButton("Copy", onClick = { clipboard.setText(AnnotatedString(t)) })
                SelectionContainer {
                    Text(
                        t,
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        softWrap = false,
                    )
                }
            }
        }
    }
}
