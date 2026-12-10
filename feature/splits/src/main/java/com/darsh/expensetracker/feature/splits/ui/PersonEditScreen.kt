package com.darsh.expensetracker.feature.splits.ui

import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.rememberSteadyText
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.splits.domain.People

/** Add or edit a person (spec 3.1). [personId] null means a new person. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonEditScreen(viewModel: PeopleViewModel, personId: String?, onDone: () -> Unit, onDeleted: () -> Unit = onDone) {
    LaunchedEffect(personId) { if (personId == null) viewModel.startNew() else viewModel.startEdit(personId) }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val sameName by viewModel.sameName.collectAsStateWithLifecycle()
    val everyone by viewModel.people.collectAsStateWithLifecycle()
    val saved = everyone.firstOrNull { it.id == personId }

    val context = LocalContext.current
    val pickContact = rememberLauncherForActivityResult(PickContactNumber()) { uri ->
        uri?.let { PickContactNumber.read(context, it) }?.let(viewModel::fillFromContact)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (personId == null) "New person" else "Edit person") },
                navigationIcon = { IconButton(onClick = onDone) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            OutlinedButton(onClick = { pickContact.launch(Unit) }, modifier = Modifier.fillMaxWidth()) {
                AppIconView(AppIcon.Contacts, null)
                Text("  Pick from contacts")
            }
            AppTextField(value = form.name, onValueChange = { v -> viewModel.update { it.copy(name = v) } }, label = "Name")
            val (phone, setPhone) = rememberSteadyText(form.phone) { v -> viewModel.update { it.copy(phone = v) } }
            OutlinedTextField(
                value = phone,
                onValueChange = setPhone,
                label = { Text("Phone number (optional)") },
                supportingText = { Text("Used for WhatsApp reminders. A 10 digit number gets +91.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                value = form.note,
                onValueChange = { v -> viewModel.update { it.copy(note = v) } },
                label = "Note (optional)",
                singleLine = false,
            )

            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

            PrimaryButton(text = "Save", onClick = { viewModel.save(onSaved = onDone) }, modifier = Modifier.fillMaxWidth())

            if (personId != null && saved != null) {
                OutlinedButton(
                    onClick = { if (saved.isArchived) viewModel.unarchive(personId, onDone) else viewModel.archive(personId, onDone) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppIconView(if (saved.isArchived) AppIcon.Unarchive else AppIcon.Archive, null)
                    Text(if (saved.isArchived) "  Restore from archive" else "  Archive")
                }
                if (People.canDelete(saved)) {
                    TextButton(onClick = { viewModel.delete(personId, onDeleted) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete person", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Text(
                        "${saved.name} has ${saved.entryCount} ${if (saved.entryCount == 1) "entry" else "entries"}, so they can be archived but not deleted. Archived people are hidden when you pick someone, and their history stays.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    sameName?.let { warning ->
        AlertDialog(
            onDismissRequest = viewModel::dismissSameName,
            title = { Text("Same name") },
            text = { Text(warning) },
            confirmButton = { TextButton(onClick = { viewModel.save(confirmed = true, onSaved = onDone) }) { Text("Add another") } },
            dismissButton = { TextButton(onClick = viewModel::dismissSameName) { Text("Cancel") } },
        )
    }
}
