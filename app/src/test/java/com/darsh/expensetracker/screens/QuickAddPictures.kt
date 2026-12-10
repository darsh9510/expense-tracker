package com.darsh.expensetracker.screens

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.quickadd.QuickAddActivity
import com.github.takahirom.roborazzi.captureRoboImage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject

/** Spec 9.1: the quick add card, for an expense and for income, with sample data so the most used categories show. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class QuickAddPictures {
    private val hilt = HiltAndroidRule(this)
    private val compose = createEmptyComposeRule()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(hilt).around(compose)

    @Inject lateinit var db: AppDatabase
    @Inject lateinit var categories: CategoryRepository

    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
        hilt.inject()
        runBlocking {
            categories.ensureStarterSet()
            SampleData.fill(db)
        }
        compose.mainClock.autoAdvance = false
    }

    private fun settle() {
        repeat(6) {
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idle()
            compose.mainClock.advanceTimeBy(500)
        }
    }

    private fun picture(type: EntryType, name: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(context, QuickAddActivity::class.java).putExtra(QuickAddActivity.EXTRA_TYPE, type.name)
        ActivityScenario.launch<QuickAddActivity>(intent).use {
            settle()
            repeat(10) { if (compose.onAllNodes(hasTestTag("quick-add")).fetchSemanticsNodes().isEmpty()) settle() }
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name-dark.png")
        }
    }

    @Test fun addExpense() = picture(EntryType.EXPENSE, "17-quick-add-expense")
    @Test fun addIncome() = picture(EntryType.INCOME, "17b-quick-add-income")
}
