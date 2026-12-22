package com.darsh.expensetracker.core.designsystem

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.common.Arrows

/**
 * A comparing line with a small up or down arrow before it (spec 17.3), so "more" and "less" read without colour.
 * The arrow is a Material Symbol from [AppIcon], with "up" or "down" for TalkBack. No arrow for [Arrows.Dir.NONE].
 */
@Composable
fun ChangeLine(text: String, dir: Arrows.Dir, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val tint = if (color == Color.Unspecified) LocalContentColor.current else color
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        when (dir) {
            Arrows.Dir.UP -> AppIconView(AppIcon.ArrowUp, Arrows.spoken(dir), size = 16.dp, tint = tint, modifier = Modifier.padding(end = 4.dp))
            Arrows.Dir.DOWN -> AppIconView(AppIcon.ArrowDown, Arrows.spoken(dir), size = 16.dp, tint = tint, modifier = Modifier.padding(end = 4.dp))
            Arrows.Dir.NONE -> Unit
        }
        Text(text, style = style, color = tint)
    }
}
