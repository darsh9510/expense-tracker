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

/** D-36: two app icons, exactly one turned on, the trend line by default. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LauncherIconTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private fun state(icon: LauncherIcon) =
        context.packageManager.getComponentEnabledSetting(ComponentName(context.packageName, icon.alias))

    @Test fun trendLineIsTheDefault() {
        assertEquals(LauncherIcon.TREND, LauncherIcon.current(context))
        assertEquals(LauncherIcon.TREND, LauncherIcon.entries.first())
    }

    @Test fun choosingTheRingTurnsTheTrendLineOff() {
        LauncherIcon.choose(context, LauncherIcon.RING)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(LauncherIcon.RING))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(LauncherIcon.TREND))
        assertEquals(LauncherIcon.RING, LauncherIcon.current(context))

        LauncherIcon.choose(context, LauncherIcon.TREND)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(LauncherIcon.TREND))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(LauncherIcon.RING))
        assertEquals(LauncherIcon.TREND, LauncherIcon.current(context))
    }

    @Test fun aliasesAreTheManifestNames() {
        assertEquals("com.darsh.expensetracker.IconTrend", LauncherIcon.TREND.alias)
        assertEquals("com.darsh.expensetracker.IconRing", LauncherIcon.RING.alias)
    }
}
