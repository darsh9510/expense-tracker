package com.darsh.expensetracker.feature.ai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.ai.domain.Markdown
import com.darsh.expensetracker.feature.ai.domain.MdBlock

/** Draws the AI's text: headings, lists and bold (spec 8.4). */
@Composable
fun MarkdownText(text: String, modifier: Modifier = Modifier) {
    val blocks = remember(text) { Markdown.blocks(text) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Heading -> Text(
                    styled(b.text),
                    style = if (b.level <= 1) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
                is MdBlock.Bullet -> Row {
                    Text(b.marker, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(24.dp))
                    Text(styled(b.text), style = MaterialTheme.typography.bodyLarge)
                }
                is MdBlock.Paragraph -> Text(styled(b.text), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

private fun styled(text: String): AnnotatedString = buildAnnotatedString {
    Markdown.spans(text).forEach { s ->
        if (s.bold) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(s.text) } else append(s.text)
    }
}
