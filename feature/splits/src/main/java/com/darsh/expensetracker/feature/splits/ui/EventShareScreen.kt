package com.darsh.expensetracker.feature.splits.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.database.dao.EventBillRow
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.splits.domain.EventShare
import com.darsh.expensetracker.feature.splits.domain.ShareBill

internal fun EventBillRow.toShare() = ShareBill(note?.takeIf { it.isNotBlank() } ?: categoryName ?: "Shared bill", categoryName, amountPaise, paidByName)

/**
 * The whole event as one message for the group (spec 14.5): shown first, then Open WhatsApp (its share list, so you
 * pick the group) and Copy. Nothing is sent until you press send in WhatsApp.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventShareScreen(viewModel: EventsViewModel, eventId: String, onBack: () -> Unit) {
    LaunchedEffect(eventId) { viewModel.open(eventId) }
    val events by viewModel.events.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Share summary") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        val e = events.firstOrNull { it.id == eventId } ?: return@Scaffold
        val s = summary ?: return@Scaffold
        // Bills are listed oldest first in the message, as they happened.
        val message = EventShare.message(e, s, bills.reversed().map { it.toShare() })
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppCard(Modifier.fillMaxWidth()) {
                SelectionContainer {
                    Text(message, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(Spacing.lg).testTag("event-share-text"))
                }
            }
            PrimaryButton("Open WhatsApp", onClick = { shareToWhatsApp(context, message) }, modifier = Modifier.fillMaxWidth().testTag("event-share-whatsapp"))
            SecondaryButton(
                if (copied) "Copied" else "Copy",
                onClick = { copyText(context, message); copied = true },
                modifier = Modifier.fillMaxWidth().testTag("event-share-copy"),
            )
            Text(
                "Nothing is sent until you press send in WhatsApp.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** WhatsApp's own share list, so you pick the group. Without WhatsApp, the phone's share sheet. */
private fun shareToWhatsApp(context: Context, message: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
    try {
        context.startActivity(Intent(send).setPackage("com.whatsapp"))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent.createChooser(send, "Share summary"))
    }
}

private fun copyText(context: Context, message: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Event summary", message))
}
