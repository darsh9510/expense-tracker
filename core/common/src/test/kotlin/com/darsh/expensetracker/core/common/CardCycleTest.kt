package com.darsh.expensetracker.core.common

import com.darsh.expensetracker.core.common.CardMove.Kind.CHARGE
import com.darsh.expensetracker.core.common.CardMove.Kind.CREDIT
import com.darsh.expensetracker.core.common.CardMove.Kind.PAYMENT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Spec 4.2 checks. Amounts in paise. */
class CardCycleTest {
    private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate.of(y, m, day)
    private val opened = d(1, 1)
    private fun status(moves: List<CardMove>, today: LocalDate, statementDay: Int = 28, dueDay: Int = 18, limit: Long? = null) =
        CardCycle.status(moves, statementDay, dueDay, limit, today, opened)

    @Test fun aStatementIncludesItsOwnDay() {
        val moves = listOf(CardMove(d(11, 27), 100_00, CHARGE), CardMove(d(11, 28), 200_00, CHARGE), CardMove(d(11, 29), 400_00, CHARGE))
        val s = status(moves, today = d(12, 2))
        assertEquals(d(11, 28), s.lastStatement)
        assertEquals(300_00, s.billedPaise)
        assertEquals(400_00, s.unbilledPaise)
        assertEquals(d(12, 18), s.dueDate)
    }

    @Test fun statementDay31IsTheLastDayOfShortMonths() {
        assertEquals(d(11, 30), CardCycle.statementDate(YearMonth.of(2026, 11), 31))
        assertEquals(d(2, 28), CardCycle.statementDate(YearMonth.of(2026, 2), 31))
        assertEquals(d(2, 29, 2028), CardCycle.statementDate(YearMonth.of(2028, 2), 31))
        assertEquals(d(11, 30), CardCycle.lastStatement(d(12, 5), 31))
    }

    @Test fun onTheStatementDayTheNewStatementIsMade() {
        assertEquals(d(12, 28), CardCycle.lastStatement(d(12, 28), 28))
        assertEquals(d(11, 28), CardCycle.lastStatement(d(12, 27), 28))
    }

    @Test fun dueDateIsTheNextDueDayAfterTheStatement() {
        assertEquals(d(12, 18), CardCycle.dueAfter(d(11, 28), 18))
        assertEquals(d(11, 25), CardCycle.dueAfter(d(11, 5), 25))
        assertEquals(d(2, 28), CardCycle.dueAfter(d(1, 31), 30))
    }

    @Test fun aPartPaymentLeavesTheRestDue() {
        val moves = listOf(CardMove(d(11, 20), 12_400_00, CHARGE), CardMove(d(12, 3), 10_000_00, PAYMENT))
        val s = status(moves, today = d(12, 5))
        assertEquals(12_400_00, s.billedPaise)
        assertEquals(2_400_00, s.billedLeft)
        assertEquals("Billed ₹2,400, due 18 Dec", CardCycle.billedText(s))
    }

    @Test fun payingMoreThanTheBillLowersUnbilled() {
        val moves = listOf(
            CardMove(d(11, 20), 12_400_00, CHARGE),
            CardMove(d(12, 1), 5_000_00, CHARGE),
            CardMove(d(12, 3), 15_000_00, PAYMENT),
        )
        val s = status(moves, today = d(12, 5))
        assertTrue(s.isPaid)
        assertEquals(5_000_00 - 2_600_00, s.unbilledPaise)
        assertEquals("Billed: paid", CardCycle.billedText(s))
    }

    @Test fun aRefundLowersThePeriodItFallsIn() {
        val moves = listOf(CardMove(d(12, 1), 3_000_00, CHARGE), CardMove(d(12, 2), 500_00, CREDIT))
        assertEquals(2_500_00, status(moves, today = d(12, 5)).unbilledPaise)
        val billedRefund = listOf(CardMove(d(11, 1), 3_000_00, CHARGE), CardMove(d(11, 2), 500_00, CREDIT))
        assertEquals(2_500_00, status(billedRefund, today = d(12, 5)).billedPaise)
    }

    @Test fun aCardAddedMidCycleHasNoBillUntilItsFirstStatement() {
        val s = CardCycle.status(listOf(CardMove(d(12, 1), 900_00, CHARGE)), 28, 18, null, d(12, 5), openingDate = d(11, 30))
        assertNull(s.lastStatement)
        assertEquals(0, s.billedLeft)
        assertEquals(900_00, s.unbilledPaise)
        assertEquals("No statement yet", CardCycle.billedText(s))
    }

    @Test fun anOverpaidCardShowsACredit() {
        val moves = listOf(CardMove(d(11, 20), 1_000_00, CHARGE), CardMove(d(12, 1), 1_500_00, PAYMENT))
        val s = status(moves, today = d(12, 5))
        assertTrue(s.isPaid)
        assertEquals(0, s.unbilledPaise)
        assertEquals(500_00, s.creditPaise)
        assertEquals("₹500 in your favour", CardCycle.unbilledText(s))
    }

    @Test fun unpaidOlderBillsCarryIntoTheNextStatement() {
        val moves = listOf(CardMove(d(10, 20), 1_000_00, CHARGE), CardMove(d(11, 20), 2_000_00, CHARGE))
        assertEquals(3_000_00, status(moves, today = d(12, 5)).billedPaise)
    }

    @Test fun availableIsTheLimitMinusEverythingOwed() {
        val moves = listOf(CardMove(d(11, 20), 10_000_00, CHARGE), CardMove(d(12, 1), 2_000_00, CHARGE))
        assertEquals(88_000_00L, status(moves, today = d(12, 5), limit = 100_000_00).availablePaise)
    }

    @Test fun formDays() {
        assertNull(CardCycle.daysError("", ""))
        assertNull(CardCycle.daysError("28", "18"))
        assertEquals("Enter both the statement day and the due day, or leave both empty.", CardCycle.daysError("28", ""))
        assertEquals("Days are from 1 to 31.", CardCycle.daysError("32", "18"))
    }
}
