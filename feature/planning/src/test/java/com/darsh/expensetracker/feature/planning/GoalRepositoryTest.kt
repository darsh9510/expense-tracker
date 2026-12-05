package com.darsh.expensetracker.feature.planning

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.planning.data.GoalInput
import com.darsh.expensetracker.feature.planning.data.GoalRepository
import com.darsh.expensetracker.feature.planning.domain.Goals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** Spec 6.2 checks with a real database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class GoalRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: GoalRepository
    private val dec = YearMonth.of(2026, 12)
    private val day = LocalDate.of(2026, 12, 5)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = GoalRepository(db)
    }

    @After fun close() = db.close()

    private suspend fun laptop(target: Long = 60_000_00) = repo.save(null, GoalInput("Laptop", target, null, 3_000_00, "Shopping", "#2196F3"))

    @Test fun addAndTakeBackLeavesBalancesAlone() = runTest {
        val id = laptop()
        assertTrue(repo.contribute(id, 2_000_00, day, null))
        assertTrue(repo.contribute(id, -500_00, day, "Needed it"))
        val g = repo.observeGoals(dec).first().single()
        assertEquals(1_500_00L, g.savedPaise)
        assertEquals(2_000_00L, g.addedThisMonthPaise)
        assertEquals(0, db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM transactions").use { it.moveToFirst(); it.getInt(0) })
    }

    @Test fun takingBackTooMuchIsRefused() = runTest {
        val id = laptop()
        repo.contribute(id, 1_000_00, day, null)
        assertFalse(repo.contribute(id, -2_000_00, day, null))
        assertEquals(1_000_00L, repo.observeGoals(dec).first().single().savedPaise)
    }

    @Test fun reachingTheTargetMarksDone() = runTest {
        val id = laptop(target = 5_000_00)
        repo.contribute(id, 4_000_00, day, null)
        assertEquals(Goals.ACTIVE, repo.get(id)!!.status)
        repo.contribute(id, 1_000_00, day, null)
        assertEquals(Goals.DONE, repo.get(id)!!.status)
    }
}
