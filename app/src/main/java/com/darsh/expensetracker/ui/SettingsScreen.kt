package com.darsh.expensetracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.AppViewModel
import com.darsh.expensetracker.BuildConfig
import com.darsh.expensetracker.DevFeatures
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing

/** Settings in v0.1: the app lock, the version and (test build only) the developer switch. */
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    deviceSecure: Boolean,
    confirmIdentity: (onSuccess: () -> Unit) -> Unit,
    onOpenTags: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onOpenRecurring: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
) {
    val lockEnabled by viewModel.lockEnabled.collectAsStateWithLifecycle()
    val showUnfinished by viewModel.showUnfinished.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        SectionHeading("Security")
        SwitchRow(
            title = "Fingerprint lock",
            description = if (deviceSecure) {
                "Ask for your fingerprint or phone PIN when opening the app."
            } else {
                "Your phone has no fingerprint or screen lock set up, so the app can't lock. Set one up in the phone's Settings to use this."
            },
            checked = lockEnabled && deviceSecure,
            enabled = deviceSecure,
            onCheckedChange = { turnOn ->
                // Turning the lock off needs your fingerprint too (spec 1.8).
                if (turnOn) viewModel.setLockEnabled(true) else confirmIdentity { viewModel.setLockEnabled(false) }
            },
        )

        HorizontalDivider()
        SectionHeading("About")
        Text("Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")

        if (DevFeatures.AVAILABLE) {
            HorizontalDivider()
            SectionHeading("Developer")
            SwitchRow(
                title = "Show unfinished features",
                description = "Test build only. Shows screens that are still being built.",
                checked = showUnfinished,
                enabled = true,
                onCheckedChange = viewModel::setShowUnfinished,
            )
            if (showUnfinished) {
                AppCard {
                    Text(
                        "Sample unfinished entry · In progress",
                        modifier = Modifier.padding(Spacing.md),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                AppCard(modifier = Modifier.clickable(onClick = onOpenTags)) {
                    Text(
                        "Tags · In progress",
                        modifier = Modifier.padding(Spacing.md),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                AppCard(modifier = Modifier.clickable(onClick = onOpenBackup)) {
                    Text(
                        "Backup · In progress",
                        modifier = Modifier.padding(Spacing.md),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                AppCard(modifier = Modifier.clickable(onClick = onOpenRecurring)) {
                    Text(
                        "Recurring · In progress",
                        modifier = Modifier.padding(Spacing.md),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                AppCard(modifier = Modifier.clickable(onClick = onOpenTemplates)) {
                    Text(
                        "Templates · In progress",
                        modifier = Modifier.padding(Spacing.md),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                AppCard(modifier = Modifier.clickable(onClick = onOpenTrash)) {
                    Text(
                        "Trash · In progress",
                        modifier = Modifier.padding(Spacing.md),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.md)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
