package com.darsh.expensetracker.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.darsh.expensetracker.core.common.CountUp

/**
 * An amount that rolls to its new value when it changes while on screen (spec 17.2). On first show it's the value
 * straight away, never rolling up from zero. With the phone's "Remove animations" on, it changes at once. The value
 * returned at the end of a roll is always exactly [paise].
 */
@Composable
fun rememberCountUp(paise: Long, still: Boolean = animationsOff()): Long {
    var from by remember { mutableLongStateOf(paise) }
    var to by remember { mutableLongStateOf(paise) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(paise) {
        if (paise == to) return@LaunchedEffect
        // Start from what's showing now, so quick changes roll on from wherever the number is.
        from = CountUp.at(from, to, progress.value)
        to = paise
        if (still) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(CountUp.MILLIS, easing = LinearOutSlowInEasing))
        }
    }
    return CountUp.at(from, to, progress.value)
}

/** True when the phone's "Remove animations" setting is on (animator duration scale 0). */
@Composable
fun animationsOff(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
