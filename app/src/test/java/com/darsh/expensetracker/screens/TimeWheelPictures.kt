package com.darsh.expensetracker.screens

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.designsystem.ExpenseTrackerTheme
import com.darsh.expensetracker.core.designsystem.WheelFrame
import com.darsh.expensetracker.core.designsystem.WheelPicker
import com.darsh.expensetracker.core.designsystem.WheelTimePicker
import com.darsh.expensetracker.feature.transactions.domain.MonthChoice
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Spec 9.6b: pictures of the time wheels, in 24-hour and 12-hour time, dark and light. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class TimeWheelPictures {
    private val compose = createComposeRule()

    /** The app's own manifest has no plain screen to draw into, so one is added for the test. */
    private val plainScreen = TestRule { base, _: Description ->
        object : Statement() {
            override fun evaluate() {
                val app = ApplicationProvider.getApplicationContext<Application>()
                val screen = ComponentName(app, ComponentActivity::class.java)
                val pm = shadowOf(app.packageManager)
                pm.addActivityIfNotPresent(screen)
                pm.addIntentFilterForActivity(screen, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
                base.evaluate()
            }
        }
    }

    @get:Rule val rules: RuleChain = RuleChain.outerRule(plainScreen).around(compose)

    private fun draw(name: String, dark: Boolean, is24Hour: Boolean) {
        compose.setContent {
            ExpenseTrackerTheme(darkTheme = dark) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    WheelTimePicker(18, 5, onChange = { _, _ -> }, modifier = Modifier.padding(24.dp), is24Hour = is24Hour)
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun monthWheels() {
        val years = MonthChoice.years(java.time.YearMonth.of(2026, 12)).map { it.toString() }
        compose.setContent {
            ExpenseTrackerTheme(darkTheme = true) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    WheelFrame(Modifier.padding(24.dp)) {
                        WheelPicker(MonthChoice.monthNames, 11, loop = true, name = "Month", widthFactor = 3.6f) {}
                        WheelPicker(years, years.size - 1, loop = false, name = "Year", widthFactor = 2.2f) {}
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/17-month-wheels-dark.png")
    }

    @Test fun wheels24Dark() = draw("13-time-wheels-24h-dark", dark = true, is24Hour = true)
    @Test fun wheels12Dark() = draw("14-time-wheels-12h-dark", dark = true, is24Hour = false)
    @Test fun wheels24Light() = draw("15-time-wheels-24h-light", dark = false, is24Hour = true)
}
