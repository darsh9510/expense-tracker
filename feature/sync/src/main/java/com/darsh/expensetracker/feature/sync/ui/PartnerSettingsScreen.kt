package com.darsh.expensetracker.feature.sync.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.sync.domain.AccountState
import com.darsh.expensetracker.feature.sync.domain.PartnerText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Settings › Partner (specs 19.1, 19.2): link with one person by a code, choose what they can see, or stop sharing.
 * Messages are lines on the screen, never pop-ups.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerSettingsScreen(viewModel: PartnerViewModel, onBack: () -> Unit, onSignIn: () -> Unit) {
    val account by viewModel.account.collectAsStateWithLifecycle()
    val link by viewModel.link.collectAsStateWithLifecycle()
    val invite by viewModel.invite.collectAsStateWithLifecycle()
    val shares by viewModel.shares.collectAsStateWithLifecycle()
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val myName by viewModel.myName.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    @Suppress("DEPRECATION") val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var joining by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var confirmStop by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.clearMessage(); viewModel.refresh() }
    val grey = MaterialTheme.colorScheme.onSurfaceVariant

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Partner") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md).testTag("partner-settings"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    AppIconView(AppIcon.People, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Share some of your money with one person, such as your partner. They see what you choose in their own app, and can't change anything.", style = MaterialTheme.typography.bodyLarge)
                    when (val a = account) {
                        null -> Unit
                        AccountState.NotSetUp -> Text("Cloud sync isn't set up in this build.", color = grey)
                        AccountState.SignedOut -> {
                            Text(PartnerText.error("signed out"), color = grey)
                            PrimaryButton("Sign in", onClick = onSignIn)
                        }
                        is AccountState.SignedIn -> Unit
                    }
                }
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("partner-message")) }
            if (account !is AccountState.SignedIn) return@Column

            // The name your partner sees (spec 19.1).
            // Typed text stays on screen while it saves, so spaces aren't lost mid-word.
            var nameText by remember { mutableStateOf<String?>(null) }
            OutlinedTextField(
                value = nameText ?: myName,
                onValueChange = { t -> t.take(40).let { nameText = it; viewModel.setMyName(it) } },
                label = { Text("Your name, as your partner sees it") },
                placeholder = { Text(PartnerText.defaultName((account as AccountState.SignedIn).email)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("partner-name"),
            )

            val l = link
            if (l == null) {
                SectionHeading("Link with someone")
                val code = invite
                if (code != null) {
                    AppCard(Modifier.fillMaxWidth().testTag("partner-code")) {
                        Column(Modifier.padding(Spacing.md).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Text("Your code", style = MaterialTheme.typography.bodyMedium, color = grey)
                            Text(code.first, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 6.sp)
                            Text(
                                "Ask them to open Settings › Partner › I have a code. It works until " +
                                    Instant.ofEpochMilli(code.second).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a, d MMM")) + ".",
                                style = MaterialTheme.typography.bodySmall, color = grey, textAlign = TextAlign.Center,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                TextButton(onClick = { clipboard.setText(AnnotatedString(code.first)) }) {
                                    AppIconView(AppIcon.Copy, null, size = 18.dp, modifier = Modifier.padding(end = Spacing.xs)); Text("Copy")
                                }
                                TextButton(onClick = {
                                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(
                                        Intent.EXTRA_TEXT,
                                        "My partner code for the expense tracker is ${code.first}. Open Settings › Partner › I have a code and type it in.",
                                    )
                                    context.startActivity(Intent.createChooser(send, "Share the code"))
                                }) {
                                    AppIconView(AppIcon.Share, null, size = 18.dp, modifier = Modifier.padding(end = Spacing.xs)); Text("Share")
                                }
                            }
                        }
                    }
                }
                PrimaryButton(
                    if (busy) "Asking the cloud…" else if (code == null) "Invite a partner" else "Make a new code",
                    onClick = viewModel::invite, enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("partner-invite"),
                )
                if (!joining) {
                    SecondaryButton("I have a code", onClick = { joining = true }, modifier = Modifier.fillMaxWidth().testTag("partner-join"))
                } else {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it.uppercase().take(8) },
                        label = { Text("Their 6-letter code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.fillMaxWidth().testTag("partner-code-field"),
                    )
                    PrimaryButton(if (busy) "Linking…" else "Link", onClick = { viewModel.link(typed) }, enabled = !busy, modifier = Modifier.fillMaxWidth())
                }
            } else {
                Text(PartnerText.since(l), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("partner-linked"))

                // What they can see (spec 19.2).
                SectionHeading("What ${l.partnerName} can see")
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = Spacing.sm)) {
                        Text("Accounts", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs))
                        if (choices.first.isEmpty()) Text("No accounts yet", color = grey, modifier = Modifier.padding(horizontal = Spacing.md))
                        choices.first.forEach { c -> TickRow(c.name, c.id in shares.accounts, "share-account-${c.id}") { on -> viewModel.setAccount(c.id, on) } }
                        Text("Budgets", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs).padding(top = Spacing.sm))
                        if (choices.second.isEmpty()) Text("No budgets yet", color = grey, modifier = Modifier.padding(horizontal = Spacing.md))
                        choices.second.forEach { c -> TickRow(c.name, c.id in shares.budgets, "share-budget-${c.id}") { on -> viewModel.setBudget(c.id, on) } }
                        androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = Spacing.xs))
                        TickRow("Share notes", shares.notes, "share-notes") { on -> viewModel.setNotes(on) }
                    }
                }
                Text(
                    "${l.partnerName} sees these in their app after your phone syncs. They can't change anything. People, loans and other accounts are never shared.",
                    style = MaterialTheme.typography.bodySmall, color = grey,
                )
                SecondaryButton("Stop sharing", onClick = { confirmStop = true }, modifier = Modifier.fillMaxWidth().testTag("partner-stop"))
            }
        }
    }
    if (confirmStop) {
        val name = link?.partnerName ?: "them"
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("Stop sharing with $name?") },
            text = { Text("They won't see anything of yours from now on, and you won't see theirs. Nothing on either phone is deleted.") },
            confirmButton = { TextButton(onClick = { confirmStop = false; viewModel.stop() }) { Text("Stop sharing", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Cancel") } },
        )
    }
}

/** A row you tap to tick or untick; the box isn't a separate tap target. */
@Composable
private fun TickRow(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.md)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Checkbox(checked = checked, onCheckedChange = null)
    }
}
