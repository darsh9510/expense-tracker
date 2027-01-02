package com.darsh.expensetracker.screens

import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.data.TemplateRepository
import androidx.compose.ui.semantics.SemanticsProperties
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.darsh.expensetracker.MainActivity
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.designsystem.Accent
import com.darsh.expensetracker.core.designsystem.ThemeChoice
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.github.takahirom.roborazzi.captureRoboImage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject

/**
 * Spec 9.6a: draws the app's main screens as pictures, with sample data and empty, so the look can be reviewed
 * on every pull request without installing anything. CI records them with `recordRoborazziDebug` and attaches
 * them to the pull request's test build. A plain `./gradlew test` runs the same steps without saving pictures,
 * so a screen that crashes still fails the build.
 *
 * Each subclass is one look: light, dark, or the largest font.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenPictures(private val look: String, private val fontScale: Float = 1f, private val theme: String = ThemeChoice.DARK) {
    private val hilt = HiltAndroidRule(this)
    private val compose = createAndroidComposeRule<MainActivity>()

    /** WorkManager needs setting up before the app starts, because the app books its daily jobs on start. */
    private val work = TestRule { base, _: Description ->
        object : Statement() {
            override fun evaluate() {
                WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
                if (fontScale != 1f) RuntimeEnvironment.setFontScale(fontScale)
                base.evaluate()
            }
        }
    }

    @get:Rule val rules: RuleChain = RuleChain.outerRule(hilt).around(work).around(compose)

    @Inject lateinit var db: AppDatabase
    @Inject lateinit var categories: CategoryRepository
    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var templates: TemplateRepository
    @Inject lateinit var entries: com.darsh.expensetracker.feature.transactions.data.EntryRepository

    @Before fun inject() {
        hilt.inject()
        // Screens with a moving part (a loading spinner, a chart drawing in) never become "idle" by themselves,
        // so the tests move the clock on by hand instead of waiting for stillness.
        compose.mainClock.autoAdvance = false
        runBlocking { settings.set(SettingsStore.Key.ThemeLook, theme) }
        settle()
    }

    /** Lets the database answer and the screen draw: about 3 seconds of app time. */
    private fun settle() {
        repeat(6) {
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idle()
            compose.mainClock.advanceTimeBy(500)
        }
    }

    /** Settles until the page with [tag] is up: an entry opens in two steps, each waiting for the database. */
    private fun waitFor(tag: String) {
        val node = compose.onAllNodes(hasTestTag(tag))
        settle()
        repeat(6) { if (node.fetchSemanticsNodes().isEmpty()) settle() }
        if (node.fetchSemanticsNodes().isEmpty()) throw AssertionError("No $tag. On screen: " + screenWords())
    }

    private fun withSample() {
        runBlocking {
            categories.ensureStarterSet()
            SampleData.fill(db)
        }
        settle()
    }

    private fun tab(name: String) {
        compose.onAllNodes(hasText(name) and hasClickAction()).onLast().performClick()
        settle()
    }

    private fun picture(name: String) {
        settle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name-$look.png")
        checkTaps(name)
        checkCards(name)
    }

    /**
     * Text sits evenly in every card (Darsh, 23 Dec 2026): the space above the first line matches the space below the
     * last, nothing touches the card's edge, and lines that start near each other start at exactly the same place.
     * For now this lists what it finds in the test log ("CARD CHECK"); it will fail the build once every card passes.
     */
    /**
     * Darsh: "Go through ALL the card in the app and check whether the text is centered or not." Looks at the pixels
     * of every whole card on screen, the way the eye does: where the first and last drawn thing (text, button
     * outline, switch, chart) sits against the card's own colour. Space above and below must match within 6 dp, and
     * nothing may start closer than 12 dp to the left edge.
     */
    private fun checkCards(name: String) {
        val dp = compose.density.density
        val problems = mutableListOf<String>()
        val screen = compose.onAllNodes(isRoot()).fetchSemanticsNodes().first().boundsInRoot
        compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(com.darsh.expensetracker.core.designsystem.IsAppCard), useUnmergedTree = true)
            .fetchSemanticsNodes().forEach { card ->
                val c = card.boundsInRoot
                // Only whole cards: one cut by the screen edge (or scrolled away) can't be measured.
                // The see-through top and tab bars float over the page, so a card under them can't be measured either.
                if (c.width <= 0f || c.height <= 0f || c.top <= screen.top + 110 * dp || c.bottom >= screen.bottom - 120 * dp) return@forEach
                if (kotlin.math.abs(card.size.height - c.height) > 1f) return@forEach
                val pixels = try {
                    compose.onNode(androidx.compose.ui.test.SemanticsMatcher("card ${card.id}") { it.id == card.id }, useUnmergedTree = true)
                        .captureToImage().toPixelMap()
                } catch (e: Throwable) { return@forEach }
                val w = pixels.width; val h = pixels.height
                val edge = (2 * dp).toInt(); val corner = (24 * dp).toInt()
                if (w <= 2 * corner || h <= 2 * corner) return@forEach
                val bg = pixels[w / 2, edge]
                // A card with a picture or colour fade for a background can't be measured this way.
                if (differs(bg, pixels[w / 2, h - 1 - edge]) || differs(bg, pixels[edge + corner / 2, h / 2])) return@forEach
                fun rowInked(y: Int) = (corner until w - corner).any { x -> differs(bg, pixels[x, y]) }
                fun colInked(x: Int) = (corner until h - corner).any { y -> differs(bg, pixels[x, y]) }
                val first = (edge until h - edge).firstOrNull { rowInked(it) } ?: return@forEach
                val last = (h - 1 - edge downTo edge).first { rowInked(it) }
                val left = (edge until w / 2).firstOrNull { colInked(it) }
                val label = textsIn(card).firstOrNull()?.take(30) ?: "a card"
                val above = first / dp; val below = (h - 1 - last) / dp
                println("CARD $name-$look \"$label\": ${above.toInt()} above, ${below.toInt()} below")
                if (kotlin.math.abs(above - below) > 6f) {
                    // Where the drawn bands sit, top to bottom, to see what makes the gap.
                    val bands = mutableListOf<String>(); var start = -1
                    for (y in edge until h - edge) {
                        val inked = rowInked(y)
                        if (inked && start < 0) start = y
                        if (!inked && start >= 0) { bands += "${(start / dp).toInt()}-${(y / dp).toInt()}"; start = -1 }
                    }
                    if (start >= 0) bands += "${(start / dp).toInt()}-${((h - edge) / dp).toInt()}"
                    problems += "\"$label\": ${above.toInt()} dp above, ${below.toInt()} dp below (card ${(h / dp).toInt()} dp; drawn at ${bands.joinToString(" ")}; words: ${textsIn(card).take(6).joinToString(" | ")})"
                }
                if (left != null && left / dp < 12f) problems += "\"$label\": only ${(left / dp).toInt()} dp from the left edge"
            }
        if (problems.isNotEmpty()) println("CARD CHECK $name-$look:\n" + problems.distinct().joinToString("\n"))
        // Every card found uneven has been fixed, so a new one stops the build.
        if (problems.isNotEmpty()) throw AssertionError("Uneven cards on $name-$look:\n" + problems.distinct().joinToString("\n"))
    }

    private fun differs(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color) =
        maxOf(kotlin.math.abs(a.red - b.red), kotlin.math.abs(a.green - b.green), kotlin.math.abs(a.blue - b.blue)) > 0.04f

    private fun textsIn(n: androidx.compose.ui.semantics.SemanticsNode): List<String> =
        (n.config.getOrNull(SemanticsProperties.Text)?.map { it.text } ?: emptyList()) + n.children.flatMap { textsIn(it) }


    /**
     * Spec 9.6 accessibility: everything you can tap has a name TalkBack can read, and is at least 48 dp each way.
     * Size is checked on what's fully on screen, since a row half under the tab bar is cut by the screen edge.
     */
    private fun checkTaps(name: String) {
        // A sheet or dialog is a second root; the first is the whole screen.
        val screen = compose.onAllNodes(isRoot()).fetchSemanticsNodes().first().boundsInRoot
        val min = 48 * compose.density.density - 1
        val problems = mutableListOf<String>()
        compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().forEach { n ->
            val c = n.config
            val words = (c.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                c.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                listOfNotNull(c.getOrNull(SemanticsProperties.EditableText)?.text, c.getOrNull(SemanticsProperties.StateDescription)))
                .joinToString(" ").trim()
            val b = n.boundsInRoot
            // Scrolled out of sight or not laid out: nothing to tap there now.
            if (b.width <= 0f || b.height <= 0f) return@forEach
            val whole = b.top > screen.top + 1 && b.bottom < screen.bottom - 1 && b.left > screen.left - 1 && b.right < screen.right + 1
            if (words.isEmpty()) problems += "no name at $b"
            val big = (n.size.width >= min && n.size.height >= min) || (n.touchBoundsInRoot.width >= min && n.touchBoundsInRoot.height >= min)
            if (whole && b.width > 0 && !big) problems += "\"$words\" is ${(n.size.width / compose.density.density).toInt()}x${(n.size.height / compose.density.density).toInt()} dp"
        }
        if (problems.isNotEmpty()) throw AssertionError("$name-$look taps:\n" + problems.joinToString("\n"))
    }

    @Test fun homeEmpty() = picture("01-home-empty")
    @Test fun home() { withSample(); picture("02-home") }
    @Test fun transactionsEmpty() { tab("Entries"); picture("03-transactions-empty") }
    @Test fun transactions() { withSample(); tab("Entries"); picture("04-transactions") }
    @Test fun addEntry() {
        withSample()
        compose.onNode(hasContentDescription("Add entry")).performClick()
        settle()
        picture("05-add-entry")
    }
    /** D-35: the sheets that open from Add entry's rows. */
    @Test fun addEntrySheets() {
        withSample()
        compose.onNode(hasContentDescription("Add entry")).performClick()
        settle()
        tapRow("Category")
        picture("05b-add-entry-category-sheet")
        compose.onAllNodes(hasText("Food") and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        picture("05c-add-entry-filled")
        tapRow("When")
        picture("05d-add-entry-when-sheet")
    }

    /** Every text and tag on screen, in one line, so a failure message shows what was there. */
    private fun screenWords(): String {
        val out = mutableListOf<String>()
        fun walk(n: androidx.compose.ui.semantics.SemanticsNode) {
            n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.let { t -> out += t.joinToString("/") }
            n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)?.let { out += "#$it" }
            n.children.forEach(::walk)
        }
        walk(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return out.joinToString(" | ")
    }

    /** Taps one of Add entry's rows by its tag; if it isn't there, the failure shows what the screen holds. */
    private fun tapRow(label: String) {
        val rows = compose.onAllNodes(hasTestTag("row-$label"))
        // The form appears once the database has answered, which can take a moment longer than one settle().
        repeat(10) { if (rows.fetchSemanticsNodes().isEmpty()) settle() }
        if (rows.fetchSemanticsNodes().isEmpty()) throw AssertionError("No row $label. On screen: " + screenWords())
        rows.onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
    }
    @Test fun peopleEmpty() { tab("People"); picture("06-people-empty") }
    @Test fun people() { withSample(); tab("People"); picture("07-people") }
    @Test fun planEmpty() { tab("Plan"); picture("08-plan-empty") }
    @Test fun plan() { withSample(); tab("Plan"); picture("09-plan") }
    @Test fun reportsEmpty() { tab("Reports"); picture("10-reports-empty") }
    @Test fun reports() { withSample(); tab("Reports"); picture("11-reports") }
    /** D-31: Home in each colour choice, so Darsh can compare them. */
    @Test fun homeInEveryColour() {
        withSample()
        for (a in Accent.entries) {
            runBlocking { settings.set(SettingsStore.Key.ThemeAccent, a.key) }
            settle()
            picture("16-home-colour-${a.key}")
        }
    }
    /** Issue 162: on a new phone, Home's empty Latest card opens Add entry. */
    @Test fun newUserCanAddFromLatest() {
        // Add entry's button says "Save expense" (and "Save and add another").
        fun saveButtons() = compose.onAllNodes(hasText("Save", substring = true)).fetchSemanticsNodes().size
        assertEquals(0, saveButtons())
        compose.onNode(hasTestTag("latest-add")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        // Home has gone: Add entry is open.
        compose.onNode(hasTestTag("latest-add")).assertDoesNotExist()
        // A fresh install makes its Cash account first, which can take a moment.
        repeat(5) { if (saveButtons() == 0) settle() }
        assertTrue(saveButtons() > 0)
    }

    @Test fun settings() {
        compose.onNode(hasContentDescription("Settings")).performClick()
        picture("12-settings")
    }

    /** Spec 12.6 with 12.5: a "Your money" shortcut on Plan opens its page, and Back returns to Plan. */
    @Test fun planShortcutOpensItsPageAndBackReturnsToPlan() {
        tab("Plan")
        compose.onNode(hasTestTag("shortcut-Subscriptions")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onNode(hasTestTag("shortcut-Subscriptions")).assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        compose.onNode(hasTestTag("shortcut-Subscriptions")).assertExists()
    }

    /** D-62: all six money buttons on Plan are in view without scrolling sideways (Templates was off the edge). */
    @Test fun everyMoneyShortcutIsInView() {
        tab("Plan")
        for (name in listOf("Accounts", "Subscriptions", "Income", "Investments", "Recurring", "Templates")) {
            compose.onNode(hasTestTag("shortcut-$name")).assertIsDisplayed()
        }
    }

    /** Spec 13.8: hold an entry, Select, then Select all: the bars show how many are chosen. */
    @Test fun selectMany() {
        withSample()
        tab("Entries")
        val rows = compose.onAllNodes(hasText("Lunch", substring = true) and hasClickAction())
        repeat(10) { if (rows.fetchSemanticsNodes().isEmpty()) settle() }
        if (rows.fetchSemanticsNodes().isEmpty()) throw AssertionError("No Lunch on Entries. On screen: " + screenWords())
        rows.onFirst().performSemanticsAction(SemanticsActions.OnLongClick)
        settle()
        compose.onNode(hasTestTag("entry-select")).performClick()
        settle()
        compose.onNode(hasTestTag("select-count") and hasText("1 chosen")).assertExists()
        compose.onNode(hasTestTag("select-all")).performClick()
        settle()
        compose.onNode(hasTestTag("select-count") and hasText("1 chosen")).assertDoesNotExist()
        picture("19-select-many")
    }

    /** Spec 13.3: tapping a category in Home's Where it went opens its page. */
    @Test fun categoryPage() {
        withSample()
        tab("Home")
        // Bills is the biggest category in the sample month, so it is always in Where it went.
        val bills = compose.onAllNodes(hasText("Bills") and hasClickAction())
        repeat(10) { if (bills.fetchSemanticsNodes().isEmpty()) settle() }
        if (bills.fetchSemanticsNodes().isEmpty()) throw AssertionError("No Bills on Home. On screen: " + screenWords())
        // A semantics tap: with large text the row can sit under the tab bar.
        bills.onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        val total = compose.onAllNodes(hasTestTag("category-total"))
        repeat(10) { if (total.fetchSemanticsNodes().isEmpty()) settle() }
        if (total.fetchSemanticsNodes().isEmpty()) throw AssertionError("No category page. On screen: " + screenWords())
        compose.onNode(hasTestTag("category-month")).assertExists()
        picture("18-category")
    }

    /** Spec 13.1: tapping an account in Plan › Accounts opens its page with its balance, line and month. */
    /** Spec 17.1: Home's Accounts card is one number and one line; tapping it opens a sheet, and a row opens the account. */
    @Test fun homeCardOpensItsSheet() {
        withSample()
        compose.onNode(hasTestTag("home-accounts")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onNode(hasTestTag("accounts-sheet")).assertExists()
        picture("30-home-accounts-sheet")
        compose.onAllNodes(hasText("HDFC Savings") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        val balance = compose.onAllNodes(hasTestTag("account-balance"))
        repeat(10) { if (balance.fetchSemanticsNodes().isEmpty()) settle() }
        if (balance.fetchSemanticsNodes().isEmpty()) throw AssertionError("No account page. On screen: " + screenWords())
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        val card = compose.onAllNodes(hasTestTag("home-accounts"))
        repeat(5) { if (card.fetchSemanticsNodes().isEmpty()) settle() }
        if (card.fetchSemanticsNodes().isEmpty()) throw AssertionError("Back didn't land on Home. On screen: " + screenWords())
        compose.onNode(hasTestTag("accounts-sheet")).assertDoesNotExist()
    }

    /** Spec 17.7: Reports shows one tab at a time; Net worth's tab shows its parts. */
    @Test fun reportTabs() {
        withSample()
        tab("Reports")
        compose.onNode(hasTestTag("report-tabs")).assertExists()
        compose.onNode(hasTestTag("report-tab-net_worth")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onAllNodes(hasText("Cash, bank and UPI")).fetchSemanticsNodes().let {
            if (it.isEmpty()) throw AssertionError("No net worth on its tab. On screen: " + screenWords())
        }
        compose.onNode(hasTestTag("report-export")).assertExists()
        picture("31-reports-net-worth")
    }

    /** Spec 17.8: an empty page has one line and one button, and the button opens the right form. */
    @Test fun emptyAccountsPageAddsAnAccount() {
        tab("Plan")
        compose.onNode(hasTestTag("shortcut-Accounts")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onAllNodes(hasText("Add an account") and hasClickAction()).fetchSemanticsNodes().let {
            if (it.isEmpty()) throw AssertionError("No Add an account button. On screen: " + screenWords())
        }
        picture("32-accounts-empty")
        compose.onAllNodes(hasText("Add an account") and hasClickAction()).onFirst().performClick()
        settle()
        compose.onAllNodes(hasText("New account")).fetchSemanticsNodes().let {
            if (it.isEmpty()) throw AssertionError("The button didn't open New account. On screen: " + screenWords())
        }
    }

    /** Spec 17.10: Entries' month header sits over the list, which starts below it and scrolls behind it. */
    @Test fun entriesTopIsSeeThrough() {
        withSample()
        tab("Entries")
        val header = compose.onNode(hasTestTag("entries-header")).fetchSemanticsNode().boundsInRoot
        val totals = compose.onNode(hasTestTag("total-spent")).fetchSemanticsNode().boundsInRoot
        // At the top, the first row starts below the header.
        assertTrue("Totals at ${totals.top} should start below the header ending at ${header.bottom}", totals.top >= header.bottom - 1)
        picture("33-entries-top")
    }

    /** Darsh, 22 Dec 2026 (D-85): the month header slides away while scrolling down, and comes back on a swipe the other way. */
    @Test fun entriesHeaderHidesWhileScrolling() {
        withSample()
        runBlocking { SampleData.fillLongMonth(db) }
        settle()
        tab("Entries")
        val shown = compose.onNode(hasTestTag("entries-header")).fetchSemanticsNode().boundsInRoot.top
        compose.onNode(hasTestTag("month-swipe")).performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.3f) }
        settle()
        val hidden = compose.onNode(hasTestTag("entries-header")).fetchSemanticsNode().boundsInRoot.top
        assertTrue("Header at $hidden should have moved up from $shown", hidden < shown - 10)
        compose.onNode(hasTestTag("month-swipe")).performTouchInput { swipeDown(startY = bottom * 0.4f, endY = bottom * 0.7f) }
        settle()
        val back = compose.onNode(hasTestTag("entries-header")).fetchSemanticsNode().boundsInRoot.top
        assertTrue("Header at $back should be back at $shown", kotlin.math.abs(back - shown) < 2f)
    }

    /** Spec 21.1: Entries opens the month of a planned entry by swiping, its row says Planned, and it goes no further. */
    @Test fun plannedMonthOpens() {
        withSample()
        val next = com.darsh.expensetracker.core.common.PayMonth.now().plusMonths(1)
        runBlocking { SampleData.planTransfer(db, next.atDay(10)) }
        settle()
        tab("Entries")
        val name = next.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy"))
        compose.onNode(hasTestTag("month-swipe")).performTouchInput { swipeLeft() }
        settle()
        if (compose.onAllNodes(hasText(name)).fetchSemanticsNodes().isEmpty()) throw AssertionError("$name didn't open. On screen: " + screenWords())
        // The first total and the row.
        assertTrue("Planned should show twice. On screen: " + screenWords(), compose.onAllNodes(hasText("Planned")).fetchSemanticsNodes().size >= 2)
        picture("34-planned-month")
        // Only transfers (spec 21.3): the chip turns on, and the planned transfer stays.
        compose.onNode(hasTestTag("filter-transfers")).performClick()
        settle()
        compose.onNode(hasText("Showing transfers only")).assertExists()
        picture("35-transfers-only")
        compose.onNode(hasTestTag("month-swipe")).performTouchInput { swipeLeft() }
        settle()
        compose.onNode(hasText(name)).assertExists()
    }

    /** Spec 21.4: Entries has its own filter button, the filters list the accounts, and Show folds them into one line. */
    @Test fun filtersOpenFromEntries() {
        withSample()
        tab("Entries")
        compose.onNode(hasTestTag("top-filter")).performClick()
        settle()
        val account = compose.onAllNodes(hasTestTag("filter-account") and hasText("HDFC Savings"))
        repeat(10) { if (account.fetchSemanticsNodes().isEmpty()) settle() }
        if (account.fetchSemanticsNodes().isEmpty()) throw AssertionError("No accounts in the filters. On screen: " + screenWords())
        account.onFirst().performSemanticsAction(SemanticsActions.OnClick)
        val show = compose.onAllNodes(hasTestTag("filters-show"))
        repeat(10) { if (show.fetchSemanticsNodes().isEmpty()) settle() }
        picture("36-filters")
        if (show.fetchSemanticsNodes().isEmpty()) throw AssertionError("No Show button. On screen: " + screenWords())
        show.onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onNode(hasTestTag("filter-words")).assertExists()
        picture("37-filtered-entries")
    }

    @Test fun accountPage() {
        withSample()
        tab("Plan")
        compose.onNode(hasTestTag("shortcut-Accounts")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onAllNodes(hasText("HDFC Savings") and hasClickAction()).onFirst().performClick()
        settle()
        val balance = compose.onAllNodes(hasTestTag("account-balance"))
        repeat(10) { if (balance.fetchSemanticsNodes().isEmpty()) settle() }
        if (balance.fetchSemanticsNodes().isEmpty()) throw AssertionError("No account page. On screen: " + screenWords())
        compose.onNode(hasTestTag("account-in")).assertExists()
        compose.onNode(hasTestTag("account-add")).assertExists()
        compose.onNode(hasTestTag("balance-line")).assertExists()
        picture("17-account")
    }

    /** D-63: Templates has an "Add to widget" row, and Add entry shows one "Use a template" button that opens a list. */
    @Test fun templatesPageAndPicker() {
        runBlocking {
            for ((i, name) in listOf("Chai", "Metro", "Lunch", "Groceries", "Petrol fill", "Flat rent share").withIndex()) {
                templates.create(name, EntryDraft(EntryType.EXPENSE, (i + 1) * 2_000L, null, null, null, null, null, emptyList()))
            }
        }
        tab("Plan")
        compose.onNode(hasTestTag("shortcut-Templates")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onNode(hasTestTag("templates-widget")).assertExists()
        compose.onNode(hasText("Petrol fill")).assertExists()
        compose.onNode(hasTestTag("templates-widget")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onNode(hasTestTag("templates-widget")).assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        tab("Home")
        compose.onNode(hasContentDescription("Add entry")).performClick()
        settle()
        // Templates load from the database a moment after the form opens.
        val picker = compose.onAllNodes(hasTestTag("template-picker"))
        repeat(10) { if (picker.fetchSemanticsNodes().isEmpty()) settle() }
        if (picker.fetchSemanticsNodes().isEmpty()) throw AssertionError("No template picker. On screen: " + screenWords())
        compose.onNode(hasText("Flat rent share")).assertDoesNotExist()
        compose.onNode(hasTestTag("template-picker")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onNode(hasText("Flat rent share")).assertExists()
    }

    /** Spec 12.6: the search button is in the top bar on all five tabs, and Settings no longer lists the six. */
    @Test fun searchIsOnEveryTab() {
        for (t in listOf("Entries", "People", "Plan", "Reports", "Home")) {
            tab(t)
            compose.onNode(hasTestTag("top-search")).assertExists()
        }
        compose.onNode(hasContentDescription("Settings")).performClick()
        settle()
        compose.onNode(hasTestTag("top-search")).assertDoesNotExist()
        for (gone in listOf("Investments", "Subscriptions", "Recurring entries")) compose.onNode(hasText(gone)).assertDoesNotExist()
    }

    /** Spec 18.2: Plan has a Yearly costs card; "Add a yearly cost" opens the subscription form on Yearly. */
    @Test fun yearlyCostsCardAddsAYearlyCost() {
        withSample()
        tab("Plan")
        val card = compose.onAllNodes(hasTestTag("yearly-costs"))
        repeat(5) { if (card.fetchSemanticsNodes().isEmpty()) settle() }
        if (card.fetchSemanticsNodes().isEmpty()) throw AssertionError("No Yearly costs card on Plan. On screen: " + screenWords())
        val add = compose.onAllNodes(hasTestTag("yearly-add"))
        if (add.fetchSemanticsNodes().isNotEmpty()) {
            add.onFirst().performSemanticsAction(SemanticsActions.OnClick)
        } else {
            card.onFirst().performSemanticsAction(SemanticsActions.OnClick)
            settle()
            compose.onNode(hasTestTag("yearly-sheet-all")).performSemanticsAction(SemanticsActions.OnClick)
        }
        settle()
        compose.onAllNodes(hasText("Yearly")).onFirst().assertExists()
    }

    /** Spec 18.5: Reports with the Year period opens Your year in review, and Close comes back. */
    @Test fun yearInReviewOpensFromReports() {
        withSample()
        tab("Reports")
        compose.onAllNodes(hasText("Year") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        val open = compose.onAllNodes(hasTestTag("year-review-open"))
        repeat(5) { if (open.fetchSemanticsNodes().isEmpty()) settle() }
        if (open.fetchSemanticsNodes().isEmpty()) throw AssertionError("No year in review button. On screen: " + screenWords())
        open.onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        val first = compose.onAllNodes(hasTestTag("review-totals"))
        repeat(5) { if (first.fetchSemanticsNodes().isEmpty()) settle() }
        if (first.fetchSemanticsNodes().isEmpty()) throw AssertionError("No first review page. On screen: " + screenWords())
        picture("year-in-review")
        compose.onAllNodes(hasContentDescription("Close")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onAllNodes(hasTestTag("year-review-open")).onFirst().assertExists()
    }

    /** Spec 21.2: marked transfers of every month are in one list on Home, and Send back fills in the way back. */
    @Test fun transfersToSendBack() {
        withSample()
        compose.onNode(hasTestTag("home-send-back")).assertDoesNotExist()
        val today = java.time.LocalDate.now()
        fun transfer(amount: String, date: java.time.LocalDate, from: String, to: String) = runBlocking {
            entries.save(null, com.darsh.expensetracker.feature.transactions.domain.EntryForm(
                type = EntryType.TRANSFER, amountText = amount, accountId = from, toAccountId = to, date = date.toString(), note = "Rent",
            ).withSendBack(true)).getOrThrow().id
        }
        val old = transfer("10000", today.minusDays(40), "acc_hdfc", "acc_gpay")
        transfer("500", today, "acc_hdfc", "acc_cash")
        runBlocking {
            entries.save(null, com.darsh.expensetracker.feature.transactions.domain.EntryForm(
                type = EntryType.TRANSFER, amountText = "4000", accountId = "acc_gpay", toAccountId = "acc_hdfc", date = today.toString(), refundOfId = old,
            )).getOrThrow()
        }
        val card = compose.onAllNodes(hasTestTag("home-send-back"))
        repeat(5) { if (card.fetchSemanticsNodes().isEmpty()) settle() }
        if (card.fetchSemanticsNodes().isEmpty()) throw AssertionError("No To send back card. On screen: " + screenWords())
        card.onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onNode(hasTestTag("send-back-sheet")).assertExists()
        compose.onAllNodes(hasText("₹6,000"), useUnmergedTree = true).onFirst().assertExists()
        compose.onAllNodes(hasText("of ₹10,000"), useUnmergedTree = true).onFirst().assertExists()
        picture("39-send-back-sheet")
        compose.onNode(hasTestTag("send-back-now-$old")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        val line = compose.onAllNodes(hasTestTag("send-back-left"))
        repeat(5) { if (line.fetchSemanticsNodes().isEmpty()) settle() }
        if (line.fetchSemanticsNodes().isEmpty()) throw AssertionError("No send back form. On screen: " + screenWords())
        picture("40-send-back-form")
        compose.onNode(hasTestTag("send-back-switch")).assertDoesNotExist()
        compose.onAllNodes(hasText("Save transfer") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        settle()
        val left = runBlocking { entries.observeToSendBack().first() }
        assertEquals(listOf(500_00L), left.map { it.leftPaise })
    }

    /** Spec 21.2: the transfer form and the transfer's page. */
    @Test fun markATransferToSendBack() {
        withSample()
        val id = runBlocking {
            entries.save(null, com.darsh.expensetracker.feature.transactions.domain.EntryForm(
                type = EntryType.TRANSFER, amountText = "10000", accountId = "acc_hdfc", toAccountId = "acc_gpay",
                date = java.time.LocalDate.now().toString(), time = "23:59", note = "For rent",
            )).getOrThrow().id
        }
        val row = compose.onAllNodes(hasText("For rent", substring = true) and hasClickAction())
        repeat(5) { if (row.fetchSemanticsNodes().isEmpty()) settle() }
        row.onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitFor("summary-edit")
        compose.onNode(hasTestTag("summary-edit")).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("send-back-switch")
        compose.onNode(hasTestTag("send-back-switch")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        picture("41-send-back-switch")
        compose.onAllNodes(hasText("Save transfer") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        settle()
        assertEquals(listOf(id), runBlocking { entries.observeToSendBack().first() }.map { it.id })
        val page = compose.onAllNodes(hasTestTag("summary-send-back"))
        repeat(5) { if (page.fetchSemanticsNodes().isEmpty()) settle() }
        if (page.fetchSemanticsNodes().isEmpty()) throw AssertionError("The page doesn't say what's left. On screen: " + screenWords())
        picture("42-send-back-page")
    }

    /** Spec 21.2: a transfer from an earlier month is found from Accounts, with nothing marked, and marked there. */
    @Test fun markAnEarlierTransfer() {
        withSample()
        fun transfer(amount: String, date: java.time.LocalDate) = runBlocking {
            entries.save(null, com.darsh.expensetracker.feature.transactions.domain.EntryForm(
                type = EntryType.TRANSFER, amountText = amount, accountId = "acc_hdfc", toAccountId = "acc_gpay", date = date.toString(), note = "For rent",
            )).getOrThrow().id
        }
        val id = transfer("10000", java.time.LocalDate.now().minusDays(70))
        val ahead = transfer("3000", java.time.LocalDate.now().plusDays(31))
        settle()
        compose.onNode(hasTestTag("home-send-back")).assertDoesNotExist()
        compose.onAllNodes(hasTestTag("home-accounts")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onAllNodes(hasTestTag("accounts-sheet-all")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitFor("accounts-send-back")
        picture("43-accounts-send-back")
        compose.onNode(hasTestTag("accounts-send-back")).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("mark-$id")
        compose.onNode(hasTestTag("mark-$id")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        // Dated a month ahead: it's at the top, and can be marked too.
        compose.onNode(hasTestTag("mark-$ahead")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        picture("44-mark-transfers")
        assertEquals(listOf(id, ahead), runBlocking { entries.observeToSendBack().first() }.map { it.id })
    }

    /** Spec 18.6: a person's page lists what's pending, item by item. */
    @Test fun personPageListsWhatsPending() {
        withSample()
        tab("People")
        compose.onAllNodes(hasText("Rahul") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        val pending = compose.onAllNodes(hasTestTag("pending"))
        repeat(5) { if (pending.fetchSemanticsNodes().isEmpty()) settle() }
        if (pending.fetchSemanticsNodes().isEmpty()) throw AssertionError("No Pending section on Rahul's page. On screen: " + screenWords())
        compose.onAllNodes(hasTestTag("pending-theirs"), useUnmergedTree = true).onFirst().assertExists()
        compose.onAllNodes(hasTestTag("pending-overall"), useUnmergedTree = true).onFirst().assertExists()
        // Darsh, 23 Dec 2026: the message itself is on the page, exactly as Copy pastes it, not only a button.
        val message = compose.onNode(hasTestTag("pending-message"), useUnmergedTree = true).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()
        if (!message.startsWith("Pending between me and Rahul")) throw AssertionError("The message isn't shown. It reads: $message")
        picture("person-pending")
        // Copy puts the list on the clipboard and says so in a line, not a pop-up.
        compose.onAllNodes(hasTestTag("pending-copy")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onAllNodes(hasText("Copied. Paste it anywhere.")).onFirst().assertExists()
    }

    private fun tagStarts(prefix: String) = androidx.compose.ui.test.SemanticsMatcher("tag starts with $prefix") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    /** Darsh, 23 Dec 2026: Vibrations lines up with Colours, and each reminder's name, time and switch share one centre line. */
    @Test fun settingsCardsLineUp() {
        withSample()
        compose.onNode(hasContentDescription("Settings")).performClick()
        settle()
        val dp = compose.density.density
        // Where each sits on the page, scrolled out of view or not.
        val appTheme = compose.onNode(hasText("App theme"), useUnmergedTree = true).fetchSemanticsNode().let { androidx.compose.ui.geometry.Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        val vibrations = compose.onNode(hasText("Vibrations"), useUnmergedTree = true).fetchSemanticsNode().let { androidx.compose.ui.geometry.Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        if (kotlin.math.abs(appTheme.left - vibrations.left) > dp) throw AssertionError("Vibrations starts ${(vibrations.left - appTheme.left) / dp} dp off App theme (App theme $appTheme, Vibrations $vibrations, dp $dp)")
        val name = compose.onNode(hasText("Afternoon"), useUnmergedTree = true).fetchSemanticsNode().let { androidx.compose.ui.geometry.Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        val time = compose.onNode(hasTestTag("reminder-time-1"), useUnmergedTree = true).fetchSemanticsNode().let { androidx.compose.ui.geometry.Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        if (kotlin.math.abs(name.center.y - time.center.y) > 2 * dp) throw AssertionError("The reminder's time isn't on the same line as its name")
        val recap = compose.onNode(hasTestTag("weekly-recap-time"), useUnmergedTree = true).fetchSemanticsNode().let { androidx.compose.ui.geometry.Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        val recapSwitch = compose.onNode(hasTestTag("weekly-recap-switch"), useUnmergedTree = true).fetchSemanticsNode().let { androidx.compose.ui.geometry.Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        if (kotlin.math.abs(recap.center.y - recapSwitch.center.y) > 2 * dp) throw AssertionError("The weekly recap time isn't beside its switch")
    }

    /** Darsh, 23 Dec 2026: tap a day on Entries to fold its entries away; it then says how many it holds. */
    @Test fun entriesDaysFold() {
        withSample()
        tab("Entries")
        val day = compose.onAllNodes(tagStarts("day-")).onFirst()
        val count = Regex("\\d+ entr(y|ies)")
        day.performSemanticsAction(SemanticsActions.OnClick)
        settle()
        val words = screenWords()
        if (!count.containsMatchIn(words)) throw AssertionError("A folded day doesn't say how many entries. On screen: $words")
        picture("36-entries-day-folded")
        // Tapping it again opens it back up.
        compose.onAllNodes(tagStarts("day-")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        settle()
        if (count.containsMatchIn(screenWords())) throw AssertionError("Tapping a folded day didn't open it again")
    }

    /** Issue 192: Filter reports shows folded sections; Categories opens to main categories only. */
    @Test fun reportFilterIsCalm() {
        withSample()
        tab("Reports")
        compose.onNode(hasContentDescription("Filter")).performClick()
        settle()
        compose.onNode(hasTestTag("filter-section-Categories")).assertExists()
        if (compose.onAllNodes(hasText("›", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) throw AssertionError("Subcategories show before a category is picked")
        compose.onNode(hasTestTag("filter-section-Categories")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onAllNodes(tagStarts("filter-cat-")).onFirst().assertExists()
        picture("37-report-filter")
    }

    /** Darsh, 23 Dec 2026: Copy on a person's row in People copies what's pending, without opening them. */

    /** Spec 20.1: Settings > Make your own > Use this colour switches the app to your colour. */
    @Test fun makeYourOwnColour() {
        compose.onNode(hasContentDescription("Settings")).performClick()
        settle()
        compose.onNode(hasTestTag("own-colour")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onNode(hasTestTag("own-colour-preview")).assertExists()
        picture("38-own-colour")
        compose.onNode(hasTestTag("own-colour-save")).performSemanticsAction(SemanticsActions.OnClick)
        settle()
        compose.onNode(hasText("Your colour is on. Tap to change it.")).assertExists()
    }

    /** Issue 190: the month start picker is a full-width grid of 7 days by 4 rows, and says what this month becomes. */
    @Test fun monthStartPickerIsATidyGrid() {
        try {
            withSample()
            compose.onNode(hasContentDescription("Settings")).performClick()
            settle()
            compose.onNode(hasTestTag("month-start")).performSemanticsAction(SemanticsActions.OnClick)
            settle()
            fun box(d: Int) = compose.onNode(hasTestTag("month-start-$d")).fetchSemanticsNode().boundsInRoot
            val sheet = compose.onNode(hasTestTag("month-start-sheet")).fetchSemanticsNode().boundsInRoot
            // Each week of 7 is one row; the next week starts under the first day.
            for (row in 0 until 4) {
                val first = box(row * 7 + 1)
                val last = box(row * 7 + 7)
                if (kotlin.math.abs(first.top - last.top) > 1f) throw AssertionError("Row ${row + 1} isn't one line")
                if (kotlin.math.abs(first.left - box(1).left) > 1f) throw AssertionError("Row ${row + 1} doesn't line up")
            }
            // The grid fills the sheet's width: no empty strip on the right.
            val gap = sheet.right - box(7).right
            if (gap > 8 * compose.density.density) throw AssertionError("Empty strip of ${gap / compose.density.density} dp on the right")
            compose.onNode(hasTestTag("month-start-21")).performSemanticsAction(SemanticsActions.OnClick)
            settle()
            val month = com.darsh.expensetracker.core.common.PayMonth.now(java.time.LocalDate.now(), 21)
            val f = java.time.format.DateTimeFormatter.ofPattern("d MMM")
            val words = "This month runs " + com.darsh.expensetracker.core.common.PayMonth.start(month, 21).format(f) + " to " +
                com.darsh.expensetracker.core.common.PayMonth.end(month, 21).format(f)
            compose.onNode(hasTestTag("month-start-preview")).assertExists()
            compose.onNode(hasText(words)).assertExists()
            picture("35-month-start-picker")
        } finally {
            com.darsh.expensetracker.core.common.PayMonth.setDay(1)
        }
    }

    /** Spec 18.1: Settings > Month starts on; Entries then shows the month's dates under its name. */
    @Test fun monthStartsOnPayday() {
        try {
            withSample()
            compose.onNode(hasContentDescription("Settings")).performClick()
            settle()
            compose.onNode(hasTestTag("month-start")).performSemanticsAction(SemanticsActions.OnClick)
            settle()
            compose.onNode(hasTestTag("month-start-25")).performSemanticsAction(SemanticsActions.OnClick)
            settle()
            compose.onNode(hasTestTag("month-start-done")).performSemanticsAction(SemanticsActions.OnClick)
            settle()
            compose.onNode(hasText("25th")).assertExists()
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            settle()
            tab("Entries")
            val dates = compose.onAllNodes(hasTestTag("month-dates"), useUnmergedTree = true)
            repeat(5) { if (dates.fetchSemanticsNodes().isEmpty()) settle() }
            if (dates.fetchSemanticsNodes().isEmpty()) throw AssertionError("No month dates on Entries. On screen: " + screenWords())
            val month = com.darsh.expensetracker.core.common.PayMonth.now(java.time.LocalDate.now(), 25)
            compose.onNode(hasText(com.darsh.expensetracker.core.common.PayMonth.dates(month, 25)!!)).assertExists()
            picture("34-month-from-payday")
        } finally {
            // The start day is shared by the whole app: put it back for the next test.
            com.darsh.expensetracker.core.common.PayMonth.setDay(1)
        }
    }
}


// A phone the size of the Samsung S25 (about 411 x 891 dp).
@HiltAndroidTest
@Config(application = HiltTestApplication::class, sdk = [35], qualifiers = "w411dp-h891dp-notnight-xxhdpi")
class ScreenPicturesLight : ScreenPictures("light", theme = ThemeChoice.LIGHT)

@HiltAndroidTest
@Config(application = HiltTestApplication::class, sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class ScreenPicturesDark : ScreenPictures("dark")

@HiltAndroidTest
@Config(application = HiltTestApplication::class, sdk = [35], qualifiers = "w411dp-h891dp-notnight-xxhdpi")
class ScreenPicturesLargeFont : ScreenPictures("large-font", fontScale = 2f)
