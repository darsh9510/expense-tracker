package com.darsh.expensetracker.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth

/**
 * A sign that it saved (spec 12.10): the entry you just saved glows softly where it lands in a list, instead of
 * a Saved bar (D-44). Saving marks the entry here; any row showing it glows once, then the mark runs out.
 */
object SavedGlow {
    /** How long a save in the app waits for its row to show. */
    const val SHORT_MS = 5_000L
    /** Quick add or a widget button: the row glows the next time you look, within half an hour. */
    const val LONG_MS = 30 * 60_000L
    /** How long the glow takes to fade. */
    const val GLOW_MS = 1_500
    /** Once a row has glowed, others showing the same entry may still glow for this long. */
    private const val AFTER_MS = 2_000L

    private data class Mark(val until: Long, val month: YearMonth?)

    private val marks = mutableStateMapOf<String, Mark>()
    private var last by mutableStateOf<Pair<String, Mark>?>(null)

    /** What the summary page showed for each entry, to glow the values an edit changed. */
    private val shown = mutableMapOf<String, Map<String, String>>()

    /** An entry was saved, on [date] ("2026-12-12"). */
    fun mark(id: String, date: String?, ttlMs: Long = SHORT_MS, now: Long = System.currentTimeMillis()) {
        val month = date?.let { runCatching { YearMonth.from(LocalDate.parse(it)) }.getOrNull() }
        val m = Mark(now + ttlMs, month)
        marks[id] = m
        last = id to m
    }

    fun isGlowing(id: String, now: Long = System.currentTimeMillis()): Boolean = (marks[id]?.until ?: 0L) > now

    /** A row has glowed: the mark runs out soon, so it doesn't glow again later. */
    fun glowed(id: String, now: Long = System.currentTimeMillis()) {
        marks[id]?.let { if (it.until > now + AFTER_MS) marks[id] = it.copy(until = now + AFTER_MS) }
    }

    /**
     * The month of the last save when it isn't the month shown on Entries, for "Saved in October 2026 · Show".
     * Null when the save was in this month, or a while ago.
     */
    fun savedElsewhere(shownMonth: YearMonth, now: Long = System.currentTimeMillis()): YearMonth? =
        last?.second?.takeIf { it.until > now && it.month != null && it.month != shownMonth }?.month

    /** The values an edit changed on the summary page: compares with what it showed last time, then remembers these. */
    fun changedOnSummary(id: String, values: Map<String, String>, now: Long = System.currentTimeMillis()): Set<String> {
        val before = shown[id]
        shown[id] = values
        if (before == null || !isGlowing(id, now)) return emptySet()
        return values.filter { (label, value) -> before[label] != value }.keys
    }

    /** Clears everything (tests). */
    fun clear() { marks.clear(); last = null; shown.clear() }
}

/**
 * The glow itself (spec 12.10): a soft accent background that fades over 1.5 seconds. With the phone set to remove
 * animations it is a steady highlight for 1.5 seconds instead.
 */
fun Modifier.savedGlow(id: String, glowing: Boolean = SavedGlow.isGlowing(id)): Modifier = composed {
    if (!glowing) return@composed Modifier
    val context = LocalContext.current
    val alpha = remember(id) { Animatable(0.32f) }
    LaunchedEffect(id) {
        SavedGlow.glowed(id)
        val still = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        if (still) { delay(SavedGlow.GLOW_MS.toLong()); alpha.snapTo(0f) }
        else alpha.animateTo(0f, tween(SavedGlow.GLOW_MS, easing = LinearOutSlowInEasing))
    }
    val color = MaterialTheme.colorScheme.primary
    if (alpha.value > 0f) Modifier.background(color.copy(alpha = alpha.value), MaterialTheme.shapes.medium)
    else Modifier
}
