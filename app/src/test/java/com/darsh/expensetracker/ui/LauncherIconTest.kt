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

/** D-36, D-58: three app icons, exactly one turned on, the savings rings by default. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LauncherIconTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private fun state(icon: LauncherIcon) =
        context.packageManager.getComponentEnabledSetting(ComponentName(context.packageName, icon.alias))

    @Test fun savingsRingsAreTheDefault() {
        assertEquals(LauncherIcon.SAVINGS, LauncherIcon.current(context))
        assertEquals(LauncherIcon.SAVINGS, LauncherIcon.entries.first())
        assertEquals(listOf(LauncherIcon.SAVINGS), LauncherIcon.entries.filter { it.onByDefault })
    }

    @Test fun someoneWhoPickedTheTrendLineKeepsIt() {
        LauncherIcon.choose(context, LauncherIcon.TREND)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(LauncherIcon.TREND))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(LauncherIcon.SAVINGS))
        assertEquals(LauncherIcon.TREND, LauncherIcon.current(context))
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
