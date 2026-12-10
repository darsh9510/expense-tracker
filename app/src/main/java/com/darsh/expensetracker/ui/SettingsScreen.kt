package com.darsh.expensetracker.ui

import androidx.compose.foundation.clickable
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.AppViewModel
import com.darsh.expensetracker.BuildConfig
import com.darsh.expensetracker.DevFeatures
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing

/** Settings: your money's lists, backup and Trash, the version and (test build only) the developer switch. */
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onOpenAccounts: () -> Unit = {},
    onOpenCategories: () -> Unit = {},
    onOpenTags: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onOpenRecurring: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenCloud: () -> Unit = {},
    onOpenSubscriptions: () -> Unit = {},
    onOpenIncome: () -> Unit = {},
    onOpenInvestments: () -> Unit = {},
) {
    val showUnfinished by viewModel.showUnfinished.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        SectionHeading("Your money")
        SettingsLink("Accounts", AppIcon.Bank, onOpenAccounts)
        val (defaultId, usable) = viewModel.defaultAccount.collectAsStateWithLifecycle().value
        DefaultAccountRow(defaultId, usable, viewModel::setDefaultAccount)
        SettingsLink("Categories", AppIcon.Category, onOpenCategories)
        SettingsLink("Tags", AppIcon.Tag, onOpenTags)
        SettingsLink("Templates", AppIcon.Template, onOpenTemplates)
        SettingsLink("Recurring entries", AppIcon.Repeat, onOpenRecurring)
        SettingsLink("Subscriptions", AppIcon.Subscription, onOpenSubscriptions)
        SettingsLink("Income", AppIcon.Income, onOpenIncome)
        SettingsLink("Investments", AppIcon.Investment, onOpenInvestments)

        val aiMonthly by viewModel.aiMonthlyReview.collectAsStateWithLifecycle()
        HorizontalDivider()
        SectionHeading("AI")
        SwitchRow(
            title = "Monthly review on the 1st",
            description = "Writes a review of last month by itself and tells you when it's ready.",
            checked = aiMonthly,
            enabled = true,
            onCheckedChange = viewModel::setAiMonthlyReview,
        )

        HorizontalDivider()
        SectionHeading("Your data")
        SettingsLink("Backup and restore", AppIcon.Backup, onOpenBackup)
        SettingsLink("Cloud sync", AppIcon.Cloud, onOpenCloud)
        SettingsLink("Trash", AppIcon.Delete, onOpenTrash)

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
            }
        }
    }
}

/** A row that opens one of the app's lists. */
@Composable
private fun SettingsLink(title: String, icon: AppIcon, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(vertical = Spacing.md, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconView(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = Spacing.md))
        AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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

/** Settings > Default account (spec 9.8): the account new entries and quick add start with. */
@Composable
private fun DefaultAccountRow(selected: String?, accounts: List<AccountWithBalance>, onPick: (String) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(enabled = accounts.isNotEmpty()) { picking = true }
            .padding(vertical = Spacing.md, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconView(AppIcon.Wallet, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = Spacing.md)) {
            Text("Default account", style = MaterialTheme.typography.bodyLarge)
            Text(
                accounts.firstOrNull { it.id == selected }?.name ?: "None yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Default account") },
            text = {
                Column {
                    Text(
                        "New entries start with this account. You can still change it on each entry.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = Spacing.sm),
                    )
                    accounts.forEach { a ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onPick(a.id); picking = false }
                                .padding(vertical = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = a.id == selected, onClick = { onPick(a.id); picking = false })
                            Text(a.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("Close") } },
        )
    }
}
