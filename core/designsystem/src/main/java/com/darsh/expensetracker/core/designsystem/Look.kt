package com.darsh.expensetracker.core.designsystem

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Building blocks of look C (spec 9.6b): the hero card, small number tiles and slim progress bars.

/** The big deep-green card at the top of Home. Text inside should use [AppTheme.look] colours. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val look = AppTheme.look
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.verticalGradient(listOf(look.heroTop, look.heroBottom)))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(Spacing.lg),
        content = content,
    )
}

/** A small number with a label, such as "Spent ₹12,400". [onDark] for use inside the hero card. */
@Composable
fun StatTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier, onDark: Boolean = false) {
    val look = AppTheme.look
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(if (onDark) Color.White.copy(alpha = 0.07f) else MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = Spacing.md, vertical = 12.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (onDark) look.onHeroSoft else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A slim rounded bar, filled to [fraction] (0 to 1). */
@Composable
fun ProgressLine(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp, track: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    val f = fraction.coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(track)) {
        if (f > 0f) Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}

/** An icon in a soft rounded square, the way categories are shown in look C. */
@Composable
fun IconBubble(icon: AppIcon, color: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        AppIconView(icon, null, size = size * 0.5f, tint = color)
    }
}

/** A small round dot, for legends. */
@Composable
fun Dot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

/**
 * What an empty list shows (spec 9.6): an icon, one line saying what goes there, and the button to add the first
 * one. Centred in the space it is given.
 */
@Composable
fun EmptyState(icon: AppIcon, text: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBubble(icon, MaterialTheme.colorScheme.primary, size = 64.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
        }
    }
}

/** Grey placeholder rows shown while a list loads (spec 9.6), so a screen is never blank. They pulse gently. */
@Composable
fun LoadingRows(modifier: Modifier = Modifier, rows: Int = 6) {
    val alpha = loadingAlpha()
    val grey = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(
        modifier.fillMaxWidth().padding(16.dp).semantics { contentDescription = "Loading" },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(rows) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(grey.copy(alpha = alpha)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(0.6f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(grey.copy(alpha = alpha)))
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth(0.35f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(grey.copy(alpha = alpha)))
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.width(56.dp).height(14.dp).clip(RoundedCornerShape(7.dp)).background(grey.copy(alpha = alpha)))
            }
        }
    }
}

/** How strong the grey placeholders are: a gentle pulse, or still when the phone's "Remove animations" is on (spec 17.5). */
@Composable
private fun loadingAlpha(): Float {
    if (animationsOff()) return 0.5f
    val pulse = rememberInfiniteTransition(label = "loading")
    val alpha by pulse.animateFloat(
        initialValue = 0.35f, targetValue = 0.7f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "alpha",
    )
    return alpha
}

/**
 * A grey block the size of a card that's still loading (spec 17.5), so Home keeps its shape and nothing jumps when
 * the numbers arrive.
 */
@Composable
fun LoadingCard(height: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val alpha = loadingAlpha()
    Box(
        modifier.fillMaxWidth().height(height).clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha))
            .semantics { contentDescription = "Loading" },
    )
}

/**
 * Shows [placeholder] until [value] is ready, then fades [content] in over it in the same place (spec 17.5). Only the
 * first arrival fades; later changes to [value] just redraw.
 */
@Composable
fun <T : Any> WhenLoaded(value: T?, placeholder: @Composable () -> Unit, content: @Composable (T) -> Unit) {
    androidx.compose.animation.Crossfade(targetState = value != null, label = "loaded") { ready ->
        if (!ready) placeholder() else value?.let { content(it) }
    }
}
