package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Spec 11.2: Home your way. */
class HomeLayoutTest {

    @Test fun noSavedLayoutIsTheV10Home() {
        val l = HomeLayout.decode("")
        assertEquals(
            listOf(HomeCard.SAFE, HomeCard.TOTALS, HomeCard.WHERE, HomeCard.UPCOMING, HomeCard.ACCOUNTS, HomeCard.SEND_BACK, HomeCard.LATEST),
            l.visible(),
        )
        assertEquals(listOf(HomeCard.BUDGETS, HomeCard.PEOPLE, HomeCard.GOALS), l.cards.filter { !it.shown }.map { it.card })
        assertEquals(HomeOptions(), l.options)
        assertEquals(3, l.options.whereCount)
        assertEquals(30, l.options.upcomingDays)
        assertEquals(3, l.options.upcomingCount)
        assertEquals(5, l.options.latestCount)
    }

    @Test fun aChangedLayoutRoundTripsThroughText() {
        val l = HomeLayout.DEFAULT.move(HomeCard.LATEST, 0).withShown(HomeCard.ACCOUNTS, false).withShown(HomeCard.BUDGETS, true)
            .withOptions {
                it.copy(
                    safeShowHint = false, totalsPeriod = HomePeriod.WEEK, showSalary = false, whereCount = 3,
                    wherePeriod = HomePeriod.WEEK, upcomingDays = 7, upcomingCount = 5, hiddenAccounts = setOf("acc_1", "acc_2"),
                    showCardLines = false, showAccountsTotal = false, latestCount = 10, budgetsOnlyAlerting = true,
                    safeShowPerDay = false, safeShowTiles = false, totalsShowSpent = false, totalsShowEarned = false,
                    whereShowBars = false, whereShowAmounts = false, budgetsShowAmounts = false,
                    peopleShowTotals = false, peopleShowTop = false, goalsShowAmounts = false,
                )
            }
        val back = HomeLayout.decode(l.encode())
        assertEquals(l, back)
        assertEquals(HomeCard.LATEST, back.visible().first())
        assertFalse(HomeCard.ACCOUNTS in back.visible())
        assertTrue(HomeCard.BUDGETS in back.visible())
    }

    @Test fun unknownCardsAndBadValuesAreSkipped() {
        val l = HomeLayout.decode("cards=latest:1,rocket:1,safe:0;whereCount=99;latestCount=abc;nonsense")
        assertEquals(HomeCard.LATEST, l.cards.first().card)
        assertFalse(HomeCard.SAFE in l.visible())
        assertEquals("cards missing from the saved list come at the end, hidden", HomeCard.entries.size, l.cards.size)
        assertFalse(HomeCard.TOTALS in l.visible())
        assertEquals(3, l.options.whereCount)
        assertEquals(5, l.options.latestCount)
    }

    @Test fun moveUpAndDown() {
        val l = HomeLayout.DEFAULT
        assertEquals(HomeCard.TOTALS, l.moveBy(HomeCard.TOTALS, -1).cards.first().card)
        assertEquals(HomeCard.SAFE, l.moveBy(HomeCard.SAFE, -1).cards.first().card)
        val last = l.cards.last().card
        assertEquals(last, l.moveBy(last, 1).cards.last().card)
        assertEquals(listOf(HomeCard.TOTALS, HomeCard.SAFE), l.moveBy(HomeCard.SAFE, 1).cards.take(2).map { it.card })
    }

    @Test fun everyCardHiddenIsEmpty() {
        val l = HomeCard.entries.fold(HomeLayout.DEFAULT) { acc, c -> acc.withShown(c, false) }
        assertTrue(l.visible().isEmpty())
    }

    @Test fun periodsUseMondayWeeksAndEndToday() {
        val thu = LocalDate.of(2026, 12, 10)
        assertEquals("2026-12-01" to "2026-12-31", HomePeriod.MONTH.range(thu))
        assertEquals("2026-12-07" to "2026-12-10", HomePeriod.WEEK.range(thu))
        assertEquals("2026-12-10" to "2026-12-10", HomePeriod.TODAY.range(thu))
        assertEquals("2026-11-30" to "2026-12-01", HomePeriod.WEEK.range(LocalDate.of(2026, 12, 1)))
        // Spec 18.1: a month that starts on payday.
        PayMonth.setDay(25)
        try { assertEquals("2026-11-25" to "2026-12-24", HomePeriod.MONTH.range(thu)) } finally { PayMonth.setDay(1) }
    }

    @Test fun accountsOnHome() {
        val o = HomeOptions(hiddenAccounts = setOf("b"))
        assertEquals(listOf("a", "c"), o.accountsShown(listOf("a", "b", "c")) { it })
        assertEquals("Total shown", o.totalLabel(listOf("a", "b", "c")) { it })
        assertEquals("Total", o.totalLabel(listOf("a", "c")) { it })
    }

    @Test fun aLayoutSavedBeforeFieldsExistedKeepsEveryFieldOn() {
        val o = HomeLayout.decode("cards=safe:1,totals:1;whereCount=5").options
        assertTrue(o.safeShowPerDay && o.safeShowTiles && o.totalsShowSpent && o.totalsShowEarned && o.whereShowBars && o.peopleShowTop)
        assertEquals(5, o.whereCount)
    }

    @Test fun dragTargetFollowsCardHeights() {
        // Cards 100, 300, 50 and 200 tall. Dragging the first card down by 260 puts its middle (50 + 260 = 310) past
        // the second card's middle (100 + 150 = 250) but not the third's (425), so it lands second.
        val heights = listOf(100, 300, 50, 200)
        assertEquals(1, HomeLayout.dropIndex(heights, from = 0, dragY = 260f))
        assertEquals(0, HomeLayout.dropIndex(heights, from = 0, dragY = 100f))
        assertEquals(3, HomeLayout.dropIndex(heights, from = 0, dragY = 2_000f))
        assertEquals(0, HomeLayout.dropIndex(heights, from = 3, dragY = -2_000f))
        assertEquals(2, HomeLayout.dropIndex(heights, from = 3, dragY = -150f))
        assertEquals(3, HomeLayout.dropIndex(heights, from = 3, dragY = -100f))
    }
}
