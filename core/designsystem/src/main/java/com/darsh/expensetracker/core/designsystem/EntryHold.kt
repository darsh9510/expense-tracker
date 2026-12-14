package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.darsh.expensetracker.core.common.Feel

/** How long "Moved to Trash" waits for Undo after a swipe (spec 15.6). */
const val UNDO_MS = 5_000L

/** How far a row must be swiped, as a share of its width, before letting go does something (spec 15.6). */
private const val SWIPE_FRACTION = 0.5f

/** What press and hold on an entry can do (spec 12.7). The app sets these once, for every list. */
data class EntryActions(
    val addAgain: (entryId: String) -> Unit,
    val edit: (entryId: String) -> Unit,
    val moveToTrash: (entryId: String) -> Unit,
)

/** Null where no one set the actions (a preview or a test): rows then only open on tap. */
val LocalEntryActions = staticCompositionLocalOf<EntryActions?> { null }

/**
 * Choosing many entries at once (spec 13.8). The app keeps one, and turns [allowed] on for the screens that
 * support it: Entries, search, an account's page and a category's page. [onScreen] are the entries the
 * current screen shows, for Select all.
 */
class EntrySelection {
    var allowed by mutableStateOf(false)
    var selecting by mutableStateOf(false)
        private set
    val chosen = androidx.compose.runtime.mutableStateListOf<String>()
    var onScreen by mutableStateOf<List<String>>(emptyList())

    fun start(id: String) { chosen.clear(); chosen.add(id); selecting = true }
    fun toggle(id: String) { if (id in chosen) chosen.remove(id) else chosen.add(id) }
    fun selectAll() { onScreen.forEach { if (it !in chosen) chosen.add(it) } }
    fun stop() { selecting = false; chosen.clear() }
}

/** Null where choosing many isn't possible (a preview or a test). */
val LocalEntrySelection = staticCompositionLocalOf<EntrySelection?> { null }

/** Tells the selection which entries this screen shows, for Select all (spec 13.8). */
@Composable
fun OfferForSelection(ids: List<String>) {
    val selection = LocalEntrySelection.current ?: return
    androidx.compose.runtime.LaunchedEffect(ids) { selection.onScreen = ids }
}

/**
 * An entry in a list (spec 12.7): a tap opens it, press and hold opens a small menu with Add again, Edit and
 * Move to Trash. [canAddAgain] is false for refunds, loans and settle ups. Move to Trash asks first.
 * [content] gets the modifier that takes the taps.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EntryHold(entryId: String, canAddAgain: Boolean, onClick: () -> Unit, content: @Composable (Modifier) -> Unit) {
    val actions = LocalEntryActions.current
    val haptics = LocalHaptics.current
    val selection = LocalEntrySelection.current?.takeIf { it.allowed }
    val selecting = selection?.selecting == true
    val chosen = selecting && entryId in selection!!.chosen
    var menu by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    // Swipe left for Trash, right for Add again (spec 15.6). Trash waits 5 seconds for Undo; leaving the page
    // before then moves it to Trash at once.
    var trashing by remember { mutableStateOf(false) }
    /** Set once the entry has really gone to Trash, so leaving the page doesn't do it twice. */
    val sent = remember { booleanArrayOf(false) }
    val latestActions = androidx.compose.runtime.rememberUpdatedState(actions)
    val latestTrashing = androidx.compose.runtime.rememberUpdatedState(trashing)
    androidx.compose.runtime.DisposableEffect(entryId) {
        onDispose { if (latestTrashing.value && !sent[0]) { sent[0] = true; latestActions.value?.moveToTrash?.invoke(entryId) } }
    }
    if (trashing) {
        androidx.compose.runtime.LaunchedEffect(entryId) {
            kotlinx.coroutines.delay(UNDO_MS)
            if (!sent[0]) { sent[0] = true; actions?.moveToTrash?.invoke(entryId) }
        }
        MovedToTrashRow(onUndo = { haptics.perform(Feel.TAP); trashing = false })
        return
    }
    val swipeOn = actions != null && !selecting
    val offset = remember { androidx.compose.animation.core.Animatable(0f) }
    var width by remember { mutableStateOf(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        Modifier
            .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
            .then(
                if (!swipeOn) Modifier else Modifier.pointerInput(entryId, canAddAgain) {
                    var crossed = false
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val x = offset.value
                            scope.launch {
                                when {
                                    x < -width * SWIPE_FRACTION -> {
                                        offset.animateTo(-width)
                                        haptics.perform(Feel.HEAVY)
                                        trashing = true
                                        offset.snapTo(0f)
                                    }
                                    x > width * SWIPE_FRACTION && canAddAgain -> {
                                        haptics.perform(Feel.TAP)
                                        offset.animateTo(0f)
                                        actions?.addAgain?.invoke(entryId)
                                    }
                                    else -> offset.animateTo(0f)
                                }
                            }
                            crossed = false
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f) }; crossed = false },
                    ) { change, dx ->
                        change.consume()
                        val max = if (canAddAgain) width else 0f
                        val next = (offset.value + dx).coerceIn(-width, max)
                        val past = kotlin.math.abs(next) > width * SWIPE_FRACTION
                        if (past != crossed) { crossed = past; if (past) haptics.perform(Feel.TICK) }
                        scope.launch { offset.snapTo(next) }
                    }
                },
            ),
    ) {
        val tint = MaterialTheme.colorScheme.primary
        val swiping = offset.value != 0f
        if (swiping) SwipeStrip(left = offset.value < 0f, modifier = Modifier.matchParentSize())
        Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(offset.value.toInt(), 0) }
                // While swiping, the row covers the strip under it.
                .then(if (swiping) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier),
        ) {
        content(
            // Glows softly when it was just saved (spec 12.10).
            Modifier.savedGlow(entryId)
                // While choosing many (spec 13.8), a chosen row is tinted and a tap chooses or unchooses.
                .then(if (chosen) Modifier.background(tint.copy(alpha = 0.16f)) else Modifier)
                .semantics { if (selecting) { selected = chosen; stateDescription = if (chosen) "Chosen" else "Not chosen" } }
                .combinedClickable(
                    onClick = if (selecting) { { haptics.perform(Feel.TAP); selection!!.toggle(entryId) } } else onClick,
                    onLongClickLabel = if (selecting) null else "More options",
                    onLongClick = when {
                        selecting -> { { haptics.perform(Feel.TAP); selection!!.toggle(entryId) } }
                        actions != null -> { { haptics.perform(Feel.LONG_PRESS); menu = true } }
                        else -> null
                    },
                ),
        )
        }
        if (chosen) {
            // A tick over the row's icon.
            Box(
                Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(22.dp).clip(CircleShape).background(tint),
                contentAlignment = Alignment.Center,
            ) { AppIconView(AppIcon.Check, null, tint = MaterialTheme.colorScheme.onPrimary, size = 16.dp) }
        }
        if (actions != null) {
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                modifier = Modifier.testTag("entry-menu"),
                // Softer, rounder corners than the default menu (D-62).
                shape = RoundedCornerShape(20.dp),
            ) {
                if (canAddAgain) {
                    DropdownMenuItem(
                        text = { Text("Add again") },
                        leadingIcon = { AppIconView(AppIcon.Copy, null) },
                        onClick = { menu = false; actions.addAgain(entryId) },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Edit") },
                    leadingIcon = { AppIconView(AppIcon.Edit, null) },
                    onClick = { menu = false; actions.edit(entryId) },
                )
                // Choose this and more entries, to change them together (spec 13.8).
                if (selection != null) {
                    DropdownMenuItem(
                        text = { Text("Select") },
                        leadingIcon = { AppIconView(AppIcon.Check, null) },
                        onClick = { menu = false; selection.start(entryId) },
                        modifier = Modifier.testTag("entry-select"),
                    )
                }
                // A soft red row, so the one action that removes something stands apart (D-62).
                val red = MaterialTheme.colorScheme.error
                DropdownMenuItem(
                    text = { Text("Move to Trash") },
                    leadingIcon = { AppIconView(AppIcon.Delete, null) },
                    onClick = { menu = false; asking = true },
                    colors = MenuDefaults.itemColors(textColor = red, leadingIconColor = red),
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(red.copy(alpha = 0.14f)),
                )
            }
        }
        if (asking && actions != null) {
            AlertDialog(
                onDismissRequest = { asking = false },
                title = { Text("Move to Trash?") },
                text = { Text("You can bring it back from Trash.") },
                confirmButton = {
                    TextButton(onClick = { asking = false; haptics.perform(Feel.HEAVY); actions.moveToTrash(entryId) }) { Text("Move to Trash") }
                },
                dismissButton = { TextButton(onClick = { asking = false }) { Text("Cancel") } },
            )
        }
    }
}

/** Under a row being swiped (spec 15.6): soft red with Trash on the right, or soft green with Add again on the left. */
@Composable
private fun SwipeStrip(left: Boolean, modifier: Modifier) {
    val color = if (left) MaterialTheme.colorScheme.error else AppTheme.money.income
    androidx.compose.foundation.layout.Row(
        modifier.background(color.copy(alpha = 0.18f)).padding(horizontal = 20.dp),
        horizontalArrangement = if (left) androidx.compose.foundation.layout.Arrangement.End else androidx.compose.foundation.layout.Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconView(if (left) AppIcon.Delete else AppIcon.Copy, null, tint = color, size = 20.dp)
        Text(
            if (left) "Trash" else "Add again",
            style = MaterialTheme.typography.labelLarge, color = color,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** In place of a row swiped to Trash, for 5 seconds (spec 15.6). Never a pop-up. */
@Composable
private fun MovedToTrashRow(onUndo: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().testTag("moved-to-trash").padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconView(AppIcon.Delete, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
        Text(
            "Moved to Trash", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp).weight(1f),
        )
        TextButton(onClick = onUndo, modifier = Modifier.testTag("undo-trash")) { Text("Undo") }
    }
}
