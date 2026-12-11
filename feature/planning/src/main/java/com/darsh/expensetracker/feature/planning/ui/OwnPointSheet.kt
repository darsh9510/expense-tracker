package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.planning.domain.Budgets

/** Spec 11.1: type an alert point of your own, a whole percent from 1 to 500. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnPointSheet(onClose: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val valid = Budgets.parseOwnPoint(text) != null
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.md).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text("Your own alert point", style = MaterialTheme.typography.titleLarge)
            AppTextField(text, { text = it }, "Percent of the limit", Modifier.testTag("own-point-field"), keyboardType = KeyboardType.Number)
            if (text.isNotBlank() && !valid) {
                Text("Use a whole number from 1 to 500", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = { onAdd(text) }, enabled = valid, modifier = Modifier.fillMaxWidth().testTag("own-point-add")) { Text("Add") }
            Spacer(Modifier.height(Spacing.md))
        }
    }
}
