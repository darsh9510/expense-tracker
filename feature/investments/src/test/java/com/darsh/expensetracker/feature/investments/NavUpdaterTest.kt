package com.darsh.expensetracker.feature.investments

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.investments.data.AmfiClient
import com.darsh.expensetracker.feature.investments.data.InvestmentRepository
import com.darsh.expensetracker.feature.investments.data.NavUpdater
import com.darsh.expensetracker.feature.investments.domain.AmfiScheme
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Spec 6.7: only your funds' NAVs are saved, and missing funds are noted. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class NavUpdaterTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: InvestmentRepository
    private lateinit var updater: NavUpdater
    private val day = LocalDate.of(2026, 12, 4)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = InvestmentRepository(db)
        updater = NavUpdater(db, AmfiClient(), repo)
    }

    @After fun close() = db.close()

    private fun count(sql: String): Int = db.openHelper.readableDatabase.query(sql).use { it.moveToFirst(); it.getInt(0) }

    @Test fun savesOnlyYourFunds() = runTest {
        repo.addFund(AmfiScheme("120716", "UTI Nifty 50", "UTI", null, null), "groww", false, null, null, day)
        repo.addFund(AmfiScheme("555555", "Closed Fund", "X", null, null), "groww", false, null, null, day)
        val file = listOf(
            AmfiScheme("120716", "UTI Nifty 50", "UTI", 1_784_512, day),
            AmfiScheme("122639", "Parag Parikh Flexi Cap", "PPFAS", 923_456, day),
        )
        val missing = updater.save(file)
        assertEquals(setOf("555555"), missing)
        assertEquals(1, count("SELECT COUNT(*) FROM nav_history"))
        assertEquals(1_784_512, count("SELECT nav_x10000 FROM nav_history"))
        // The same NAV again changes nothing.
        updater.save(file)
        assertEquals(1, count("SELECT COUNT(*) FROM nav_history"))
    }
}
