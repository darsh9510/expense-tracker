package com.darsh.expensetracker.feature.investments

import com.darsh.expensetracker.feature.investments.domain.FundShare
import com.darsh.expensetracker.feature.investments.domain.SipHistoryText
import com.darsh.expensetracker.feature.investments.domain.SipVersion
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SipHistoryTextTest {
    @Test fun readsLikeTheSpec() {
        val v = SipVersion("v", LocalDate.of(2026, 4, 1), 7_500_00, "Step up after appraisal", listOf(FundShare("a", 4_500_00), FundShare("b", 3_000_00)))
        assertEquals("From Apr 2026: ₹7,500 (₹4,500 + ₹3,000), step up after appraisal", SipHistoryText.line(v))
    }
}
