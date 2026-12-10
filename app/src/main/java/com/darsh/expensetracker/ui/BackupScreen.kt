package com.darsh.expensetracker.ui

import com.darsh.expensetracker.core.common.ClockStyle
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.BackupCrypto
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Settings › Backup: save everything to a locked file, or restore from one (spec 2.14). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(viewModel: BackupViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    // The password typed for a new backup waits here while the file is picked.
    var newPassword by remember { mutableStateOf<CharArray?>(null) }
    var askNewPassword by remember { mutableStateOf(false) }
    var restoreFrom by remember { mutableStateOf<Uri?>(null) }
    var confirmUndo by remember { mutableStateOf(false) }
    // Test data never reaches a backup (spec 9.5).
    val testData = com.darsh.expensetracker.core.database.testdata.TestData.isOn(androidx.compose.ui.platform.LocalContext.current)

    val saveTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pw = newPassword
        newPassword = null
        if (uri != null && pw != null) viewModel.backUp(uri, pw) else pw?.fill(' ')
    }
    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restoreFrom = uri }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Backup") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (testData) {
                Text(
                    "Backup and restore are off while test data is in use. Turn off Use test data in Settings to use them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            AppCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("Back up now", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Saves everything to one file, locked with a password you choose. Keep it in Downloads, Google Drive " +
                            "or anywhere else. Back up before installing an update that changes the database.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    PrimaryButton("Back up now", onClick = { askNewPassword = true }, modifier = Modifier.fillMaxWidth(), enabled = !testData)
                }
            }
            AppCard {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("Restore", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Replaces everything in the app with a backup. A copy of your current data is kept first, so you can undo it.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = { pickBackup.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth(), enabled = !testData) { Text("Restore from a backup") }
                    if (canUndo && !testData) {
                        TextButton(onClick = { confirmUndo = true }, modifier = Modifier.fillMaxWidth()) { Text("Undo the last restore") }
                    }
                }
            }
            if (state is BackupViewModel.State.Working) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }

    if (askNewPassword) {
        PasswordDialog(
            title = "Choose a backup password",
            explanation = "At least ${BackupCrypto.MIN_PASSWORD} characters. It isn't stored anywhere: if you forget it, the backup can't be opened.",
            twice = true,
            onCancel = { askNewPassword = false },
            onDone = { pw ->
                askNewPassword = false
                newPassword = pw
                saveTo.launch(BackupCrypto.fileName(LocalDate.now()))
            },
        )
    }
    restoreFrom?.let { uri ->
        PasswordDialog(
            title = "Backup password",
            explanation = "The password chosen when this backup was made.",
            twice = false,
            onCancel = { restoreFrom = null },
            onDone = { pw -> restoreFrom = null; viewModel.open(uri, pw) },
        )
    }
    when (val s = state) {
        is BackupViewModel.State.Confirm -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text("Replace your data?") },
            text = {
                val made = Instant.ofEpochMilli(s.opened.summary.createdAt).atZone(ZoneId.systemDefault()).format(MADE)
                Text(
                    "This backup was made on $made. It has ${s.opened.summary.entries} entries and " +
                        "${s.opened.summary.accounts} accounts.\n\nEverything in the app now will be replaced. A copy is kept first, so you can undo this.",
                )
            },
            confirmButton = { TextButton(onClick = { viewModel.restore(s.opened) }) { Text("Replace my data") } },
            dismissButton = { TextButton(onClick = viewModel::dismiss) { Text("Cancel") } },
        )
        is BackupViewModel.State.Done -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            text = { Text(s.message) },
            confirmButton = { TextButton(onClick = viewModel::dismiss) { Text("OK") } },
        )
        is BackupViewModel.State.Failed -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text("Couldn't finish") },
            text = { Text(s.message) },
            confirmButton = { TextButton(onClick = viewModel::dismiss) { Text("OK") } },
        )
        else -> Unit
    }
    if (confirmUndo) {
        AlertDialog(
            onDismissRequest = { confirmUndo = false },
            title = { Text("Undo the last restore?") },
            text = { Text("Your data from just before the last restore comes back, replacing what's here now.") },
            confirmButton = { TextButton(onClick = { confirmUndo = false; viewModel.undoRestore() }) { Text("Undo restore") } },
            dismissButton = { TextButton(onClick = { confirmUndo = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PasswordDialog(title: String, explanation: String, twice: Boolean, onCancel: () -> Unit, onDone: (CharArray) -> Unit) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(explanation, style = MaterialTheme.typography.bodyMedium)
                PasswordField(first, { first = it; error = null }, "Password")
                if (twice) PasswordField(second, { second = it; error = null }, "Type it again")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val problem = if (twice) BackupCrypto.passwordError(first, second) else if (first.isEmpty()) "Type the password." else null
                if (problem != null) error = problem else onDone(first.toCharArray())
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}

private val MADE: DateTimeFormatter get() = ClockStyle.formatter("d MMM yyyy, ")
