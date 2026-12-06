package com.darsh.expensetracker.feature.sync.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.sync.domain.SyncText

/** The first screen of a fresh install: bring your data back, or start without an account (spec 7.6). */
@Composable
fun WelcomeScreen(viewModel: CloudViewModel) {
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Scaffold { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIconView(AppIcon.Cloud, null, size = 64.dp, tint = MaterialTheme.colorScheme.primary)
            Text("Welcome", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Used the app on another phone? Sign in with the same Google account to bring everything back.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            val p = progress
            if (busy && p != null) {
                val total = p.toDownload
                Text(
                    if (total != null && total > 0) "Downloading ${SyncText.count(p.downloaded)} of ${SyncText.count(total)}" else "Downloading…",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (total != null && total > 0) {
                    LinearProgressIndicator(progress = { (p.downloaded.toFloat() / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            PrimaryButton(
                if (busy) "Restoring…" else "Restore with Google",
                onClick = { viewModel.restore(context) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            )
            SecondaryButton("Start without an account", onClick = { viewModel.startWithoutAccount() }, modifier = Modifier.fillMaxWidth(), enabled = !busy)
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) }
        }
    }
}
