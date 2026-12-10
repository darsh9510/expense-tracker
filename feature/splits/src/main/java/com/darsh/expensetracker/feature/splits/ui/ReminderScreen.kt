package com.darsh.expensetracker.feature.splits.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.splits.data.EventRepository
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.domain.Reminder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The reminder ready to send: who to, their number, and the message. */
data class ReminderState(val name: String, val phone: String?, val message: String)

/** The WhatsApp reminder (spec 3.9). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReminderViewModel @Inject constructor(
    people: PeopleRepository,
    ledger: LedgerRepository,
    events: EventRepository,
) : ViewModel() {
    private val target = MutableStateFlow<Pair<String, String?>?>(null)

    /** Reminds [personId], about one event only when [eventId] is given. */
    fun open(personId: String, eventId: String?) {
        target.value = personId to eventId
    }

    val state: StateFlow<ReminderState?> = target.flatMapLatest { t ->
        if (t == null) return@flatMapLatest emptyFlow()
        val (personId, eventId) = t
        combine(
            people.observeAll(),
            ledger.observeHistory(personId),
            if (eventId == null) flowOf(emptyList()) else events.observeAll(),
        ) { everyone, history, allEvents ->
            val p = everyone.firstOrNull { it.id == personId } ?: return@combine null
            val oldestFirst = history.map { it.line }.reversed().filter { eventId == null || it.eventId == eventId }
            val eventName = eventId?.let { id -> allEvents.firstOrNull { it.id == id }?.name }
            ReminderState(p.name, p.phone, Reminder.message(p.name, Reminder.open(oldestFirst), eventName))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * The reminder preview (spec 3.9): the message, then Open WhatsApp (or Share when there's no number)
 * and Copy. The app never sends anything itself: WhatsApp opens with the message typed in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderScreen(viewModel: ReminderViewModel, personId: String, eventId: String?, onBack: () -> Unit) {
    LaunchedEffect(personId, eventId) { viewModel.open(personId, eventId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(state?.name?.let { "Remind $it" } ?: "Remind") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        val s = state ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppCard(Modifier.fillMaxWidth()) {
                // Padding inside the card, so the text never touches its rounded corners.
                SelectionContainer { Text(s.message, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(Spacing.lg)) }
            }
            val number = Reminder.whatsappNumber(s.phone)
            if (number != null) {
                PrimaryButton("Open WhatsApp", onClick = { openWhatsApp(context, number, s.message) }, modifier = Modifier.fillMaxWidth())
            } else {
                PrimaryButton("Share", onClick = { share(context, s.message) }, modifier = Modifier.fillMaxWidth())
                Text(
                    "${s.name} has no phone number saved, so pick WhatsApp or any app from the list. Add a number on their screen to open their chat straight away.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SecondaryButton(if (copied) "Copied" else "Copy", onClick = { copy(context, s.message); copied = true }, modifier = Modifier.fillMaxWidth())
            Text(
                "Nothing is sent until you press send in WhatsApp.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Opens their WhatsApp chat with the message typed in. Without WhatsApp, the share sheet opens instead. */
private fun openWhatsApp(context: Context, number: String, message: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("whatsapp://send?phone=$number&text=${Uri.encode(message)}"))
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        share(context, message)
    }
}

private fun share(context: Context, message: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
    context.startActivity(Intent.createChooser(send, "Send reminder"))
}

/** Puts exactly the previewed message on the clipboard. */
private fun copy(context: Context, message: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Reminder", message))
}
