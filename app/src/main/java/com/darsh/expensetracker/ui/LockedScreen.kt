package com.darsh.expensetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.R
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.Spacing

/** A plain screen with nothing about your money on it. Asks for the fingerprint straight away. */
@Composable
fun LockedScreen(onUnlockClick: () -> Unit) {
    LaunchedEffect(Unit) { onUnlockClick() }
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AppIconView(AppIcon.Lock, contentDescription = null, size = 64.dp, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(Spacing.md))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(Spacing.lg))
            PrimaryButton(text = stringResource(R.string.lock_unlock), onClick = onUnlockClick)
        }
    }
}
