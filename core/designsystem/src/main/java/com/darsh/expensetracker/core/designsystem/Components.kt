package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.darsh.expensetracker.core.common.Money

// Common building blocks, made once and reused on every screen (spec 1.6).

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = 52.dp), enabled = enabled) { Text(text, style = MaterialTheme.typography.titleSmall) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 52.dp), enabled = enabled) { Text(text, style = MaterialTheme.typography.titleSmall) }
}

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        content = content,
    )
}

@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(top = Spacing.md, bottom = Spacing.sm),
    )
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val (field, setField) = rememberSteadyText(value, onValueChange)
    OutlinedTextField(
        value = field,
        onValueChange = setField,
        label = { Text(label) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * Keeps what is typed in the text box itself, and passes each change on to [onValueChange] (issue 87).
 *
 * Screens keep their form in a ViewModel, and the new text comes back a frame later. If the box showed that
 * late copy, it would briefly show the old text, and the keyboard would restart on every key: Samsung's keyboard
 * then jumps, and the screen jumps with it. So the box shows its own text at once. A value from outside (a
 * template filling the form, or the screen cleaning up what was typed, say a 3-digit payday) still replaces it.
 */
@Composable
fun rememberSteadyText(value: String, onValueChange: (String) -> Unit): Pair<TextFieldValue, (TextFieldValue) -> Unit> {
    val steady = remember { SteadyText(value) }
    steady.sync(value)
    return steady.field to { new: TextFieldValue -> steady.type(new, onValueChange) }
}

/** The logic behind [rememberSteadyText], kept apart so it can be tested without a screen. */
class SteadyText(initial: String) {
    var field by mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
        private set
    private val sent = ArrayDeque<String>()

    /** Called with the screen's current value each time the box is drawn. */
    fun sync(value: String) {
        if (value == field.text) {
            sent.clear()
            return
        }
        val ours = sent.indexOf(value)
        if (ours >= 0) {
            // A late copy of something typed a moment ago: the box already has newer text.
            repeat(ours + 1) { sent.removeFirst() }
        } else {
            sent.clear()
            field = TextFieldValue(value, TextRange(value.length))
        }
    }

    /** Called when a key is typed. */
    fun type(new: TextFieldValue, onValueChange: (String) -> Unit) {
        val changed = new.text != field.text
        field = new
        if (changed) {
            sent.addLast(new.text)
            onValueChange(new.text)
        }
    }
}

/**
 * An amount box: numbers only, ₹ in front. Text that isn't a valid amount (for example three
 * decimals) is simply not accepted, so the box can only ever hold an amount Money.parse reads.
 */
@Composable
fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    /** The main amount of a screen, such as Add entry's (spec 9.8): shown in large type. */
    large: Boolean = false,
) {
    // The typed text never holds commas: they are only drawn on screen (D-32), so a comma key does nothing.
    val (field, setField) = rememberSteadyText(value.replace(",", ""), onValueChange)
    val style = if (large) MaterialTheme.typography.headlineMedium else LocalTextStyle.current
    OutlinedTextField(
        value = field,
        onValueChange = { new ->
            if (',' !in new.text && (new.text.isEmpty() || new.text == "." || Money.parse(new.text) != null)) setField(new)
        },
        visualTransformation = IndianCommas,
        label = { Text(label) },
        prefix = { Text("₹", style = style) },
        textStyle = style,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Shows an amount in red (spending) or green (income), never cut off. */
@Composable
fun AmountText(paise: Long, isIncome: Boolean, modifier: Modifier = Modifier, detail: Boolean = false) {
    Text(
        text = if (detail) Money.formatDetail(paise) else Money.formatList(paise),
        color = if (isIncome) AppTheme.money.income else AppTheme.money.expense,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Visible,
        softWrap = false,
        // Read as words by TalkBack, with whether it is money in or out (spec 9.6: never colour alone).
        modifier = modifier.semantics { contentDescription = (if (isIncome) "in, " else "") + Money.spoken(paise) },
    )
}

/**
 * Room for the keyboard, placed as the LAST item inside a scrolling form, so you can scroll to the bottom fields.
 * Never pad the whole scrolling screen by the keyboard (`imePadding()` before `verticalScroll`): Samsung's keyboard
 * changes height a little as you type, and the whole screen would jump with it on every key (issue 87).
 */
@Composable
fun KeyboardSpace() {
    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.ime))
}

/**
 * Draws Indian thousands commas in an amount while it is typed (D-32): "108942.5" shows as "1,08,942.5".
 * The commas are only drawn, so the cursor and the saved amount are never affected.
 */
val IndianCommas = VisualTransformation { text ->
    val (shown, at) = Money.groupTyped(text.text)
    TransformedText(
        AnnotatedString(shown),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = at[offset.coerceIn(0, text.length)]
            // How many typed characters are drawn before this spot on screen.
            override fun transformedToOriginal(offset: Int): Int = (0 until text.length).count { at[it] < offset }
        },
    )
}

/** [IndianCommas] with "₹ " drawn in front (D-35): for the big amount on Add entry, which has no box around it. */
val RupeeCommas = VisualTransformation { text ->
    val base = IndianCommas.filter(text)
    TransformedText(
        AnnotatedString("₹ " + base.text.text),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = base.offsetMapping.originalToTransformed(offset) + 2
            override fun transformedToOriginal(offset: Int): Int = base.offsetMapping.transformedToOriginal((offset - 2).coerceAtLeast(0))
        },
    )
}

/**
 * Add entry's amount (D-35): huge, centred, no box, "How much?" above it. Same typing rules as [AmountField]:
 * only amounts Money.parse reads, and commas are only drawn.
 */
@Composable
fun BigAmountField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, label: String = "How much?") {
    val (field, setField) = rememberSteadyText(value.replace(",", ""), onValueChange)
    val style = MaterialTheme.typography.displayMedium.copy(
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = field,
            onValueChange = { new ->
                if (',' !in new.text && (new.text.isEmpty() || new.text == "." || Money.parse(new.text) != null)) setField(new)
            },
            textStyle = style,
            singleLine = true,
            visualTransformation = if (field.text.isEmpty()) VisualTransformation.None else RupeeCommas,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Amount" },
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (field.text.isEmpty()) Text("₹ 0", style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)))
                    inner()
                }
            },
        )
    }
}
