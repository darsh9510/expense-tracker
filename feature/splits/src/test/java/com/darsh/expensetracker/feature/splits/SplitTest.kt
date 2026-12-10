package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.LedgerLine
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.splits.domain.SplitMethod
import com.darsh.expensetracker.feature.splits.domain.SplitPart
import com.darsh.expensetracker.feature.splits.domain.SplitPlan
import com.darsh.expensetracker.feature.splits.domain.Splits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The split rules from specs/v0.3/3.3-split.md and 3.4 that need no database. */
class SplitTest {
    private fun form(method: SplitMethod, vararg inputs: Pair<String, String>) =
        SplitForm(method = method, people = listOf("rahul", "priya"), inputs = inputs.toMap())

    @Test fun dinnerOf1200SplitEquallyIs400Each() {
        val plan = form(SplitMethod.EQUAL).toPlan()
        assertEquals(listOf(400_00L, 400_00L, 400_00L), Splits.amounts(1_200_00, plan))
        assertEquals(400_00L, Splits.myShare(1_200_00, plan))
        assertEquals(
            listOf(LedgerLine("rahul", 400_00, LedgerKind.SPLIT, "2026-12-05", "Dinner"), LedgerLine("priya", 400_00, LedgerKind.SPLIT, "2026-12-05", "Dinner")),
            Splits.lines(1_200_00, plan, "2026-12-05", "Dinner"),
        )
    }

    @Test fun severalPeoplePickedAtOnceAreAllAddedOnceInOrder() {
        val form = SplitForm(people = listOf("rahul")).withPeople(listOf("priya", "rahul", "amit"))
        assertEquals(listOf("rahul", "priya", "amit"), form.people)
        assertEquals(listOf(25_00L, 25_00L, 25_00L, 25_00L), Splits.amounts(100_00, form.toPlan()))
    }

    @Test fun hundredThreeWaysGivesTheSparePaisaToTheFirst() {
        assertEquals(listOf(33_34L, 33_33L, 33_33L), Splits.amounts(100_00, form(SplitMethod.EQUAL).toPlan()))
    }

    @Test fun shares2to1to1On1000() {
        val plan = form(SplitMethod.SHARES, "me" to "2", "rahul" to "1", "priya" to "1").toPlan()
        assertEquals(listOf(500_00L, 250_00L, 250_00L), Splits.amounts(1_000_00, plan))
        assertNull(Splits.error(1_000_00, plan))
    }

    @Test fun percent50to30to20On999() {
        val plan = form(SplitMethod.PERCENT, "me" to "50", "rahul" to "30", "priya" to "20").toPlan()
        assertEquals(listOf(499_50L, 299_70L, 199_80L), Splits.amounts(999_00, plan))
        assertNull(Splits.error(999_00, plan))
    }

    @Test fun exactAmountsThatDontAddUpCantBeSaved() {
        assertEquals("₹200 left to assign", Splits.error(1_200_00, form(SplitMethod.EXACT, "me" to "500", "rahul" to "300", "priya" to "200").toPlan()))
        assertEquals("₹50 more than the bill", Splits.error(1_000_00, form(SplitMethod.EXACT, "me" to "500", "rahul" to "300", "priya" to "250").toPlan()))
        assertNull(Splits.error(1_000_00, form(SplitMethod.EXACT, "me" to "500", "rahul" to "300", "priya" to "200").toPlan()))
    }

    @Test fun percentsMustReach100() {
        assertEquals("10% left to assign", Splits.error(999_00, form(SplitMethod.PERCENT, "me" to "50", "rahul" to "20", "priya" to "20").toPlan()))
        assertEquals("0.5% more than the bill", Splits.error(999_00, form(SplitMethod.PERCENT, "me" to "50.5", "rahul" to "30", "priya" to "20").toPlan()))
    }

    @Test fun aSplitNeedsSomeoneElse() {
        assertEquals("Pick at least one person to split with.", Splits.error(100_00, SplitForm().toPlan()))
    }

    @Test fun youCanLeaveYourselfOutWhenYouPaidForOthers() {
        val plan = form(SplitMethod.EQUAL).withMe(false).toPlan()
        assertEquals(0L, Splits.myShare(1_200_00, plan))
        assertEquals(listOf(600_00L, 600_00L), Splits.lines(1_200_00, plan, "2026-12-05", null).map { it.amountPaise })
    }

    @Test fun reopeningASplitShowsTheSameMethodAndNumbers() {
        val typed = form(SplitMethod.PERCENT, "me" to "50", "rahul" to "33.33", "priya" to "16.67")
        val back = SplitForm.from(typed.toPlan())
        assertEquals(typed, back)
        assertEquals(form(SplitMethod.EQUAL), SplitForm.from(form(SplitMethod.EQUAL).toPlan()))
    }

    @Test fun someoneElsePaidSoOnlyYourShareIsOwedToThem() {
        val plan = SplitForm(people = listOf("priya")).withPaidBy("rahul").toPlan()
        assertEquals(listOf(null, "priya", "rahul"), plan.parts.map { it.personId })
        assertEquals(listOf(LedgerLine("rahul", -300_00, LedgerKind.SPLIT, "2026-12-05", "Cab")), Splits.lines(900_00, plan, "2026-12-05", "Cab"))
        val notMe = SplitPlan(SplitMethod.EXACT, listOf(SplitPart(null, 0), SplitPart("rahul", 900_00)), paidBy = "rahul")
        assertEquals("Your share is ₹0, so there's nothing for you to record.", Splits.error(900_00, notMe))
    }

    @Test fun aRefundOfASplitBillIsSplitTheSameWay() {
        val bill = form(SplitMethod.EQUAL).toPlan()
        val (mine, lines) = Splits.refund(300_00, 1_200_00, bill, "2026-12-06", "Refund")
        assertEquals(100_00L, mine)
        assertEquals(listOf(-100_00L, -100_00L), lines.map { it.amountPaise })
    }

    @Test fun percentText() {
        assertEquals("50%", Splits.percentText(5000))
        assertEquals("33.33%", Splits.percentText(3333))
        assertEquals("0.5%", Splits.percentText(50))
    }

    @Test fun justMyShareIsSavedAsYourPartOfAnUnknownTotal() {
        val f = SplitForm().withPaidBy("rahul").copy(onlyMyShare = true)
        val plan = f.toPlan(300_00)
        assertNull(Splits.error(300_00, plan))
        assertEquals(300_00L, Splits.myShare(300_00, plan))
        assertEquals(listOf(-300_00L), Splits.lines(300_00, plan, "2026-12-05", null).map { it.amountPaise })
        assertEquals(f, SplitForm.from(plan))
        assertEquals("Your share is ₹0, so there's nothing for you to record.", Splits.error(0, f.toPlan(0)))
    }

    @Test fun takingThePayerOutOfTheSplitIsNotPossibleWhileTheyPaid() {
        val f = SplitForm().withPaidBy("rahul")
        assertEquals(listOf("rahul"), f.people)
        assertEquals(true, f.withMe(false).includeMe)
    }
}
