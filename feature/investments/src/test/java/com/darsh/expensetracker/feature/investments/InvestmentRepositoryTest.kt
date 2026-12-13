package com.darsh.expensetracker.feature.investments

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.investments.data.InvestmentRepository
import com.darsh.expensetracker.feature.investments.data.SipInput
import com.darsh.expensetracker.feature.investments.domain.AmfiScheme
import com.darsh.expensetracker.feature.investments.domain.FundShare
import com.darsh.expensetracker.feature.investments.domain.Sips
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Specs 6.5 and 6.6 with a real database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class InvestmentRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: InvestmentRepository
    private fun d(s: String) = LocalDate.parse(s)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = InvestmentRepository(db)
    }

    @After fun close() = db.close()

    private fun count(sql: String): Int = db.openHelper.readableDatabase.query(sql).use { it.moveToFirst(); it.getInt(0) }

    private suspend fun twoFunds(): Pair<String, String> {
        val a = repo.addFund(AmfiScheme("120716", "UTI Nifty 50 Index Fund - Direct - Growth", "UTI Mutual Fund", null, null), "groww", false, null, null, d("2026-12-01"))
        val b = repo.addFund(AmfiScheme("122639", "Parag Parikh Flexi Cap Fund - Direct - Growth", "PPFAS", null, null), "groww", false, null, null, d("2026-12-01"))
        return a to b
    }

    private fun input(
        a: String, b: String, mode: String = Sips.AUTO, total: Long = 5_000_00,
        split: List<FundShare> = listOf(FundShare(a, 3_000_00), FundShare(b, 2_000_00)), changeFrom: LocalDate? = null, start: String = "2026-12-01",
    ) = SipInput("Index SIP", 5, "hdfc", mode, total, split, d(start), null, changeFrom)

    @Test fun automaticSipMakesOneTransferAndTwoPurchases() = runTest {
        val (a, b) = twoFunds()
        repo.saveNav(a, d("2026-12-05"), 456_789)
        val id = repo.saveSip(null, input(a, b), d("2026-12-01"))
        repo.runDue(d("2026-12-05"))
        assertEquals(1, count("SELECT COUNT(*) FROM transactions WHERE sip_id = '$id' AND type = 'TRANSFER' AND amount_paise = 500000 AND to_account_id = 'groww'"))
        assertEquals(2, count("SELECT COUNT(*) FROM fund_transactions WHERE sip_id = '$id'"))
        // Fund A had that day's NAV: ₹3,000 at ₹45.6789 = 65.6758 units. Fund B waits for its NAV.
        assertEquals(656_758, count("SELECT units_x10000 FROM fund_transactions WHERE fund_id = '$a'"))
        assertEquals(0, count("SELECT units_x10000 FROM fund_transactions WHERE fund_id = '$b'"))
        repo.saveNav(b, d("2026-12-05"), 1_000_000)
        assertEquals(1, repo.fillPendingUnits())
        assertEquals(200_000, count("SELECT units_x10000 FROM fund_transactions WHERE fund_id = '$b'")) // 20 units
        // Running again the same day makes nothing more.
        repo.runDue(d("2026-12-05"))
        assertEquals(1, count("SELECT COUNT(*) FROM transactions WHERE sip_id = '$id'"))
    }

    @Test fun missedInstalmentsAreMadeOnceEach() = runTest {
        val (a, b) = twoFunds()
        // Set up in October, then the phone was off until December.
        val id = repo.saveSip(null, input(a, b, start = "2026-10-01"), d("2026-10-01"))
        assertEquals("2026-10-05", db.investmentDao().sip(id)!!.nextDate)
        repo.runDue(d("2026-12-07"))
        assertEquals(3, count("SELECT COUNT(*) FROM transactions WHERE sip_id = '$id'"))
        assertEquals("2027-01-05", db.investmentDao().sip(id)!!.nextDate)
    }

    @Test fun reminderSipMakesNothingUntilRecorded() = runTest {
        val (a, b) = twoFunds()
        val id = repo.saveSip(null, input(a, b, mode = Sips.REMIND), d("2026-12-01"))
        repo.runDue(d("2026-12-05"))
        assertEquals(0, count("SELECT COUNT(*) FROM transactions"))
        assertEquals(1, repo.planned(d("2026-12-05"), java.time.ZoneId.of("Asia/Kolkata")).size)
        assertTrue(repo.recordInstalment(id, d("2026-12-05")))
        assertEquals(1, count("SELECT COUNT(*) FROM transactions WHERE sip_id = '$id'"))
    }

    @Test fun pausedSipMakesNothing() = runTest {
        val (a, b) = twoFunds()
        val id = repo.saveSip(null, input(a, b), d("2026-12-01"))
        repo.setStatus(id, Sips.PAUSED, d("2026-12-01"))
        repo.runDue(d("2026-12-05"))
        assertEquals(0, count("SELECT COUNT(*) FROM transactions"))
    }

    @Test fun stepUpKeepsEarlierInstalmentsOnTheOldAmount() = runTest {
        val (a, b) = twoFunds()
        val id = repo.saveSip(null, input(a, b), d("2026-12-01"))
        repo.runDue(d("2026-12-05"))
        repo.saveSip(id, input(a, b, total = 7_500_00, split = listOf(FundShare(a, 4_500_00), FundShare(b, 3_000_00)), changeFrom = d("2027-01-05")), d("2026-12-06"))
        repo.runDue(d("2027-01-05"))
        assertEquals(500_000, count("SELECT amount_paise FROM transactions WHERE sip_id = '$id' AND date = '2026-12-05'"))
        assertEquals(750_000, count("SELECT amount_paise FROM transactions WHERE sip_id = '$id' AND date = '2027-01-05'"))
        assertEquals(2, repo.observeSips().first().single().versions.size)
        // Renaming adds no version.
        repo.saveSip(id, input(a, b, total = 7_500_00, split = listOf(FundShare(a, 4_500_00), FundShare(b, 3_000_00))).copy(name = "Nifty SIP"), d("2027-01-06"))
        assertEquals(2, repo.observeSips().first().single().versions.size)
    }

    @Test fun existingHoldingsAndLiveValue() = runTest {
        val a = repo.addFund(AmfiScheme("120716", "UTI Nifty 50", "UTI", 450_000, d("2026-12-04")), "groww", false, 1_000_000, 4_000_00, d("2026-12-05"))
        val f = repo.observeFunds().first().single { it.fund.id == a }
        assertEquals(1_000_000L, f.unitsX10000)
        assertEquals(4_500_00L, f.valuePaise)
        assertEquals(500_00L, f.gainPaise)
        assertEquals(125L, f.gainTenths)
    }

    /** Spec 6.4: an active SIP is listed in the next 30 days; a paused one isn't. */
    @Test fun upcomingLeavesOutPausedSips() = runTest {
        val (a, b) = twoFunds()
        val id = repo.saveSip(null, input(a, b), d("2026-12-01"))
        assertEquals(listOf(d("2026-12-05")), repo.upcoming(d("2026-12-01"), d("2026-12-31")).map { it.date })
        repo.setStatus(id, Sips.PAUSED, d("2026-12-01"))
        assertTrue(repo.upcoming(d("2026-12-01"), d("2026-12-31")).isEmpty())
    }

    /** Spec 14.3: Paid on a SIP records one instalment, dated today when early, and never two for the same month. */
    @Test fun paidOnASipRecordsOneInstalment() = runTest {
        val (a, b) = twoFunds()
        val id = repo.saveSip(null, input(a, b, mode = Sips.REMIND), d("2026-12-01"))
        val row = repo.upcoming(d("2026-12-02"), d("2027-01-01")).first()
        assertEquals("sip_pay:$id:2026-12-05", row.payRoute)
        val tx = repo.payDue(id, d("2026-12-05"), today = d("2026-12-02"))
        assertTrue(tx != null)
        assertEquals(1, count("SELECT COUNT(*) FROM transactions WHERE sip_id = '$id' AND date = '2026-12-02'"))
        assertEquals("2027-01-05", db.investmentDao().sip(id)!!.nextDate)
        // A second tap, and the 5th itself, make nothing more.
        assertEquals(null, repo.payDue(id, d("2026-12-05"), today = d("2026-12-02")))
        repo.runDue(d("2026-12-05"))
        assertEquals(1, count("SELECT COUNT(*) FROM transactions WHERE sip_id = '$id'"))
    }
}
