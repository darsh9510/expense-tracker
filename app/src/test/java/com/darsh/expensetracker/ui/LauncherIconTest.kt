package com.darsh.expensetracker.ui

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** D-36, D-58: three app icons, exactly one turned on, the trend line by default. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LauncherIconTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private fun state(icon: LauncherIcon) =
        context.packageManager.getComponentEnabledSetting(ComponentName(context.packageName, icon.alias))

    @Test fun trendLineIsTheDefault() {
        assertEquals(LauncherIcon.TREND, LauncherIcon.current(context))
        assertEquals(LauncherIcon.TREND, LauncherIcon.entries.first())
        assertEquals(listOf(LauncherIcon.TREND), LauncherIcon.entries.filter { it.onByDefault })
    }

    @Test fun choosingSavingsRingsTurnsTheTrendLineOff() {
        LauncherIcon.choose(context, LauncherIcon.SAVINGS)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(LauncherIcon.SAVINGS))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(LauncherIcon.TREND))
        assertEquals(LauncherIcon.SAVINGS, LauncherIcon.current(context))
    }

    @Test fun choosingOneTurnsTheOthersOff() {
        LauncherIcon.entries.forEach { picked ->
            LauncherIcon.choose(context, picked)
            LauncherIcon.entries.forEach { icon ->
                val expected = if (icon == picked) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                assertEquals("$picked chosen, $icon", expected, state(icon))
            }
            assertEquals(picked, LauncherIcon.current(context))
        }
    }

    @Test fun aliasesAreTheManifestNames() {
        assertEquals("com.darsh.expensetracker.IconSavings", LauncherIcon.SAVINGS.alias)
        assertEquals("com.darsh.expensetracker.IconTrend", LauncherIcon.TREND.alias)
        assertEquals("com.darsh.expensetracker.IconRing", LauncherIcon.RING.alias)
    }
}
