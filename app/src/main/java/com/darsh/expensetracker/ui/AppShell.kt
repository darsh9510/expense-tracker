package com.darsh.expensetracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.AppViewModel
import com.darsh.expensetracker.core.common.Screen
import com.darsh.expensetracker.core.common.ShellNavigation
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.Spacing

/**
 * The app's layout: five tabs and Settings (spec 1.9). The current screen is saved as text,
 * so rotating the phone or coming back after the lock keeps you where you were.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(viewModel: AppViewModel, deviceSecure: Boolean, confirmIdentity: (onSuccess: () -> Unit) -> Unit) {
    var currentName by rememberSaveable { mutableStateOf(Screen.Home.name) }
    var previousName by rememberSaveable { mutableStateOf<String?>(null) }
    val current = Screen.valueOf(currentName)

    // Back goes Home from any tab. On Home it isn't handled here, so the phone leaves the app.
    BackHandler(enabled = current != Screen.Home) {
        ShellNavigation.back(current, previousName?.let(Screen::valueOf))?.let { currentName = it.name }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(titleOf(current)) },
                actions = {
                    if (current == Screen.Home) {
                        IconButton(onClick = { previousName = currentName; currentName = Screen.Settings.name }) {
                            AppIconView(AppIcon.Settings, contentDescription = "Settings")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (current != Screen.Settings) {
                NavigationBar {
                    Screen.tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == current,
                            onClick = { currentName = tab.name },
                            icon = { AppIconView(iconOf(tab), contentDescription = null) },
                            label = { Text(titleOf(tab)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (current) {
                Screen.Settings -> SettingsScreen(viewModel, deviceSecure, confirmIdentity)
                else -> Placeholder(current)
            }
        }
    }
}

@Composable
private fun Placeholder(screen: Screen) {
    Column(
        modifier = Modifier.fillMaxSize().padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIconView(iconOf(screen), contentDescription = null, size = 64.dp, tint = MaterialTheme.colorScheme.primary)
        Text(
            "${titleOf(screen)} is coming in ${releaseOf(screen)}.",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.md),
        )
    }
}

private fun titleOf(screen: Screen) = when (screen) {
    Screen.Home -> "Home"
    Screen.Transactions -> "Transactions"
    Screen.People -> "People"
    Screen.Plan -> "Plan"
    Screen.Reports -> "Reports"
    Screen.Settings -> "Settings"
}

private fun iconOf(screen: Screen): AppIcon = when (screen) {
    Screen.Home -> AppIcon.Home
    Screen.Transactions -> AppIcon.Transactions
    Screen.People -> AppIcon.People
    Screen.Plan -> AppIcon.Plan
    Screen.Reports -> AppIcon.Reports
    Screen.Settings -> AppIcon.Settings
}

/** The release each tab's content arrives in (docs/PLAN.md). */
private fun releaseOf(screen: Screen) = when (screen) {
    Screen.Home, Screen.Transactions -> "v0.2"
    Screen.People -> "v0.3"
    Screen.Reports -> "v0.5"
    Screen.Plan -> "v0.6"
    Screen.Settings -> "v0.1"
}
