package com.darsh.expensetracker.feature.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.feature.sync.data.PartnerJson
import com.darsh.expensetracker.feature.sync.domain.PartnerSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 19.2: the shared copy goes to the cloud and comes back on the partner's phone exactly as it was. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PartnerJsonTest {
    private val copy = PartnerSnapshot(
        name = "Darsh",
        updatedAt = 1_766_000_000_000,
        accounts = listOf(PartnerSnapshot.Account("a1", "Joint", "BANK", "bank", "#336699", 1_250_000)),
        entries = listOf(
            PartnerSnapshot.Entry("t1", "a1", "2026-12-20", "Food › Groceries", null, -45_000),
            PartnerSnapshot.Entry("t2", "a1", "2026-12-01", "Income", "December", 5_000_000),
        ),
        month = PartnerSnapshot.Month("December 2026", null, 45_000, listOf(PartnerSnapshot.Line("Food", 45_000))),
        budgets = listOf(PartnerSnapshot.Budget("All spending", 45_000, 2_000_000, "On track")),
    )

    @Test fun roundTrip() {
        assertEquals(copy, PartnerJson.read(PartnerJson.write(copy)))
    }

    @Test fun emptyCopyRoundTrips() {
        val empty = PartnerSnapshot("Priya", 1, emptyList(), emptyList(), null, emptyList())
        assertEquals(empty, PartnerJson.read(PartnerJson.write(empty)))
    }

    @Test fun moneyStaysWholePaise() {
        assertFalse(PartnerJson.write(copy).contains("12500.0"))
    }
}
