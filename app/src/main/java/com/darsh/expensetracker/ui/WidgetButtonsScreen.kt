package com.darsh.expensetracker.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.TemplateItem
import com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates
import com.darsh.expensetracker.feature.transactions.ui.TemplatesViewModel
import kotlin.math.roundToInt

/**
 * Settings > Widget > Buttons on the widget (spec 12.4): a switch on each template, up to 4,
 * and the chosen ones in the widget's order. Hold one and drag it to move it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetButtonsScreen(viewModel: TemplatesViewModel, onBack: () -> Unit) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val chosen by viewModel.onWidget.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Buttons on the widget") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        val list = templates.orEmpty()
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                "Up to ${WidgetTemplates.MAX} templates show as buttons on the large widget, and the first 2 on the medium one. " +
                    "One tap adds the entry. Hold a button here and drag it to change the order.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (list.isEmpty()) {
                Text("No templates yet. Make one in Settings > Templates, or on any entry tap \"Save as template\".", style = MaterialTheme.typography.bodyLarge)
                return@Column
            }
            val onWidget = WidgetTemplates.pick(chosen, list) { it.id }
            if (onWidget.isNotEmpty()) {
                SectionHeading("On the widget")
                var rowPx by remember { mutableIntStateOf(1) }
                var dragging by remember { mutableStateOf<String?>(null) }
                var dragY by remember { mutableFloatStateOf(0f) }
                onWidget.forEachIndexed { index, t ->
                    val isDragged = dragging == t.id
                    Row(
                        Modifier
                            .onSizeChanged { rowPx = maxOf(1, it.height) }
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer { translationY = if (isDragged) dragY else 0f }
                            .then(if (isDragged) Modifier.shadow(8.dp, MaterialTheme.shapes.large) else Modifier)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large)
                            .pointerInput(t.id, onWidget) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { haptics.perform(Feel.LONG_PRESS); dragging = t.id; dragY = 0f },
                                    onDrag = { change, amount -> change.consume(); dragY += amount.y },
                                    onDragEnd = {
                                        haptics.perform(Feel.DROP)
                                        val to = (index + (dragY / rowPx).roundToInt()).coerceIn(0, onWidget.size - 1)
                                        if (to != index) viewModel.moveOnWidget(t.id, to)
                                        dragging = null; dragY = 0f
                                    },
                                    onDragCancel = { dragging = null; dragY = 0f },
                                )
                            }
                            .padding(Spacing.sm)
                            .fillMaxWidth()
                            .testTag("widget-button-${t.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIconView(AppIcon.DragHandle, "Hold to move ${t.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        ButtonRowText(t, Modifier.weight(1f).padding(start = Spacing.sm))
                        Switch(checked = true, onCheckedChange = { haptics.perform(Feel.TAP); viewModel.setOnWidget(t.id, false) }, modifier = Modifier.semantics { contentDescription = "Show ${t.name} on the widget" })
                    }
                }
            }
            val others = list.filter { it.id !in chosen }
            if (others.isNotEmpty()) {
                SectionHeading("Your templates")
                val full = chosen.size >= WidgetTemplates.MAX
                AppCard {
                    Column {
                        others.forEach { t ->
                            Row(Modifier.fillMaxWidth().padding(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                ButtonRowText(t, Modifier.weight(1f).padding(start = Spacing.sm))
                                Switch(
                                    checked = false,
                                    enabled = !full,
                                    onCheckedChange = { haptics.perform(Feel.TAP); viewModel.setOnWidget(t.id, true) },
                                    modifier = Modifier.testTag("widget-switch-${t.id}").semantics { contentDescription = "Show ${t.name} on the widget" },
                                )
                            }
                        }
                    }
                }
                if (full) {
                    Text(
                        "The widget has ${WidgetTemplates.MAX} buttons already. Turn one off to add another.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ButtonRowText(t: TemplateItem, modifier: Modifier) {
    Column(modifier) {
        Text(WidgetTemplates.label(t.name, t.draft.amountPaise, hide = false), style = MaterialTheme.typography.bodyLarge)
        Text(t.draft.type.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
