package com.darsh.expensetracker.feature.ai.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.AiColumn
import com.darsh.expensetracker.core.common.AiRow
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummarySource
import com.darsh.expensetracker.core.common.AiTable
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.common.ReminderChannel
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.feature.sync.data.HttpResponse
import com.darsh.expensetracker.feature.sync.data.HttpTransport
import com.darsh.expensetracker.feature.sync.data.OfflineException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset

/** Spec 8.3 checks with a real database, a pretend summary and a pretend cloud. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AiMonthlyJobTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var job: AiMonthlyJob
    private var online = true
    private var hasEntries = true
    private val sent = mutableListOf<JSONObject>()

    private val cloud = object : HttpTransport {
        override suspend fun send(method: String, url: String, headers: Map<String, String>, body: String?): HttpResponse {
            if (!online) throw OfflineException(IOException("offline"))
            sent += JSONObject(body!!)
            return HttpResponse(200, """{"text":"## The month in short\nPerson 1 owes you ₹500.","model":"Groq (test)"}""")
        }
    }

    /** One Totals table when there are entries, like the Reports source. */
    private val source = object : AiSummarySource {
        override val order = 1
        override suspend fun tables(scope: AiScope) =
            if (hasEntries) listOf(AiTable("Totals", listOf(AiColumn("This period")), listOf(AiRow("Spent", listOf(100_00L))))) else emptyList()
    }

    private fun at(date: String) = LocalDate.parse(date).atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Before fun open() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsStore(db.settingsDao())
        settings.set(Key.DevShowUnfinished, "true")
        val summaries = AiSummaryRepository(setOf(source), db.reportDao())
        val client = AiClient(CloudConfig("https://x.supabase.co", "sb_publishable_x", "web"), cloud, AccessTokens { "tok" })
        job = AiMonthlyJob(AiReportRepository(db.aiDao(), summaries, client), settings)
    }

    @After fun close() = db.close()

    @Test fun onTheFirstLastMonthIsReviewedOnce() = runTest {
        val notices = job.run(at("2026-12-01"), ZoneOffset.UTC)
        assertEquals(1, notices.size)
        assertEquals(ReminderChannel.AI_REVIEWS, notices[0].channel)
        assertEquals("Your November review is ready", notices[0].title)
        val saved = db.aiDao().observeReports().first().single()
        assertEquals("MONTHLY" to "2026-11-01", saved.kind to saved.periodStart)
        assertEquals("2026-11-30", saved.periodEnd)
        assertEquals("ai_review:${saved.id}", notices[0].openRoute)
        assertEquals("MONTHLY", sent.single().getString("kind"))
        // Running the job again (or the next day) doesn't make a second one.
        assertTrue(job.run(at("2026-12-01"), ZoneOffset.UTC).isEmpty())
        assertTrue(job.run(at("2026-12-02"), ZoneOffset.UTC).isEmpty())
        assertEquals(1, db.aiDao().observeReports().first().size)
        assertEquals(1, sent.size)
    }

    @Test fun offlineOnTheFirstIsTriedAgainUntilTheSeventh() = runTest {
        online = false
        assertTrue(job.run(at("2026-12-01"), ZoneOffset.UTC).isEmpty())
        assertTrue(db.aiDao().observeReports().first().isEmpty())
        online = true
        assertTrue(job.run(at("2026-12-08"), ZoneOffset.UTC).isEmpty()) // too late
        assertEquals(1, job.run(at("2026-12-07"), ZoneOffset.UTC).size)
    }

    @Test fun settingOffOrAMonthWithNoEntriesMakesNothing() = runTest {
        settings.set(Key.AiMonthlyReview, "false")
        assertTrue(job.run(at("2026-12-01"), ZoneOffset.UTC).isEmpty())
        settings.set(Key.AiMonthlyReview, "true")
        hasEntries = false
        assertTrue(job.run(at("2026-12-01"), ZoneOffset.UTC).isEmpty())
        assertTrue(sent.isEmpty())
    }

    @Test fun aDeletedMonthlyReviewIsNotMadeAgain() = runTest {
        job.run(at("2026-12-01"), ZoneOffset.UTC)
        val id = db.aiDao().observeReports().first().single().id
        db.aiDao().setReportDeleted(id, true, 1L, 1L)
        assertTrue(job.run(at("2026-12-02"), ZoneOffset.UTC).isEmpty())
    }
}
