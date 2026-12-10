package com.darsh.expensetracker.feature.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.ai.data.AiChatRepository
import com.darsh.expensetracker.feature.ai.domain.AiFailure

/** Ask a question (spec 8.5). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    viewModel: AiChatViewModel,
    onBack: () -> Unit,
    onDeleted: (String, Long) -> Unit,
    onOpenSearch: () -> Unit,
    onSignIn: () -> Unit,
) {
    val conversation by viewModel.conversation.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val input by viewModel.input.collectAsStateWithLifecycle()
    val thinking by viewModel.thinking.collectAsStateWithLifecycle()
    val problem by viewModel.problem.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    var askDelete by remember { mutableStateOf(false) }
    LaunchedEffect(messages.size, thinking) { if (messages.isNotEmpty()) list.animateScrollToItem(messages.size) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Ask a question") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = {
                    IconButton(onClick = { viewModel.open(null) }, enabled = !thinking) { AppIconView(AppIcon.Add, "New chat") }
                    if (conversation != null) {
                        // Ask first: there is no Undo bar (D-44).
                        IconButton(onClick = { askDelete = true }, enabled = !thinking) { AppIconView(AppIcon.Delete, "Delete chat") }
                        if (askDelete) {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { askDelete = false },
                                title = { Text("Delete this chat?") },
                                text = { Text("It can't be brought back.") },
                                confirmButton = { androidx.compose.material3.TextButton(onClick = { askDelete = false; viewModel.deleteOpen(onDeleted) }) { Text("Delete") } },
                                dismissButton = { androidx.compose.material3.TextButton(onClick = { askDelete = false }) { Text("Cancel") } },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = list,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (messages.isEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Text("Ask about your money in the last 12 months. Try:", style = MaterialTheme.typography.bodyLarge)
                            AiChatViewModel.EXAMPLES.forEach { q ->
                                AssistChip(onClick = { viewModel.send(q) }, label = { Text(q) }, enabled = !thinking)
                            }
                        }
                    }
                }
                items(messages, key = { it.id }) { m ->
                    val mine = m.role == AiChatRepository.USER
                    val question = if (!mine) messages.getOrNull(messages.indexOf(m) - 1)?.content else null
                    Bubble(mine, m.content, model = question?.let { models["${m.conversationId}:$it"] })
                }
                if (thinking) item { Bubble(true, input, model = null) }
            }
            if (thinking) {
                Text("Thinking…", Modifier.padding(horizontal = Spacing.md), style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = Spacing.md))
            }
            problem?.let { p ->
                Column(Modifier.padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(p.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        SecondaryButton("Try again", onClick = { viewModel.send() })
                        if (p == AiFailure.NOT_SIGNED_IN) SecondaryButton("Sign in", onClick = onSignIn)
                    }
                }
            }
            Text(
                "Answers come from your summaries and can be wrong. Reports has the exact figures.",
                Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = if (thinking) "" else input,
                    onValueChange = viewModel::type,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Your question") },
                    enabled = !thinking,
                    maxLines = 4,
                    supportingText = if (input.length > AiChatRepository.MAX_QUESTION - 50) ({ Text("${input.length}/${AiChatRepository.MAX_QUESTION}") }) else null,
                )
                PrimaryButton("Send", onClick = { viewModel.send() }, enabled = !thinking && input.isNotBlank())
            }
            if (messages.lastOrNull()?.let { it.role == AiChatRepository.AI && it.content.contains("Search") } == true) {
                SecondaryButton("Open Search", onClick = onOpenSearch, modifier = Modifier.padding(start = Spacing.md, bottom = Spacing.sm))
            }
        }
    }
}

@Composable
private fun Bubble(mine: Boolean, text: String, model: String?) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.widthIn(max = 320.dp)
                .background(
                    if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.shapes.large,
                )
                .padding(Spacing.md),
        ) {
            if (mine) Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            else SelectionContainer { MarkdownText(text) }
            model?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
