package com.darsh.expensetracker.feature.sync.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.sync.domain.AccountState

/** Settings > Cloud sync: sign in with Google, see who you are, sign out (spec 7.2). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudScreen(viewModel: CloudViewModel, onBack: () -> Unit) {
    val account by viewModel.account.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Cloud sync") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    AppIconView(AppIcon.Cloud, null, tint = MaterialTheme.colorScheme.primary)
                    when (val a = account) {
                        null -> Unit
                        AccountState.NotSetUp -> Text("Cloud sync isn't set up in this build.", style = MaterialTheme.typography.bodyLarge)
                        AccountState.SignedOut -> {
                            Text("Keep a private copy of your data in the cloud, so it's safe if your phone is lost or reset.", style = MaterialTheme.typography.bodyLarge)
                            Text("Only your Google account can open it. Without signing in, the app works offline as before.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            PrimaryButton(if (busy) "Signing in…" else "Sign in with Google", onClick = { viewModel.signIn(context) }, enabled = !busy)
                        }
                        is AccountState.SignedIn -> {
                            Text("Signed in as", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(a.email, style = MaterialTheme.typography.titleMedium)
                            SecondaryButton("Sign out", onClick = { viewModel.signOut() })
                        }
                    }
                }
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
