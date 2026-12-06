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
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.PersonEntity
import com.darsh.expensetracker.feature.ai.domain.AiFailure
import com.darsh.expensetracker.feature.sync.data.HttpResponse
import com.darsh.expensetracker.feature.sync.data.HttpTransport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Spec 8.5 checks (and the names rule of 8.2) with a real database and a pretend cloud. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AiChatRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: AiChatRepository
    private val sent = mutableListOf<JSONObject>()
    private var reply: () -> HttpResponse = { HttpResponse(200, """{"text":"Person 1 owes you ₹500.","model":"Groq (test)"}""") }
    private val today = LocalDate.of(2026, 12, 6)

    private val cloud = object : HttpTransport {
        override suspend fun send(method: String, url: String, headers: Map<String, String>, body: String?): HttpResponse {
            sent += JSONObject(body!!)
            return reply()
        }
    }

    /** A summary that names Rahul, as the People source does. */
    private val source = object : AiSummarySource {
        override val order = 1
        override suspend fun tables(scope: AiScope) =
            listOf(AiTable("People balances today", listOf(AiColumn("They owe you")), listOf(AiRow("Rahul", listOf(500_00L)))))
    }

    @Before fun open() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        db.personDao().upsert(PersonEntity("p1", createdAt = 1, updatedAt = 1, name = "Rahul", phone = null, contactKey = null, note = null, isArchived = false))
        val client = AiClient(CloudConfig("https://x.supabase.co", "sb_publishable_x", "web"), cloud, AccessTokens { "tok" })
        repo = AiChatRepository(db.aiDao(), AiSummaryRepository(setOf(source), db.reportDao()), client)
    }

    @After fun close() = db.close()

    @Test fun aQuestionAndItsAnswerAreSavedInOrderWithNamesHidden() = runTest {
        val r = repo.ask(null, "How much does Rahul owe me?", today, now = 1_000) as AskResult.Answered
        assertEquals("Groq (test)", r.model)
        val msgs = db.aiDao().messages(r.conversationId)
        assertEquals(listOf("USER", "AI"), msgs.map { it.role })
        assertEquals("How much does Rahul owe me?", msgs[0].content)
        assertEquals("Rahul owes you ₹500.", msgs[1].content)
        val body = sent.single()
        assertEquals("How much does Person 1 owe me?", body.getString("question"))
        assertFalse(body.getString("summary").contains("Rahul"))
        assertTrue(body.getString("summary").contains("Person 1"))
        assertEquals("How much does Rahul owe me?", db.aiDao().observeConversations().first().single().title)
    }

    @Test fun onlyTheLast6MessagesAreSent() = runTest {
        var id: String? = null
        repeat(5) { i -> id = (repo.ask(id, "Question $i", today, now = 1_000L + i * 10) as AskResult.Answered).conversationId }
        repo.ask(id, "Last one", today, now = 2_000)
        val history = sent.last().getJSONArray("history")
        assertEquals(6, history.length())
        assertEquals("Question 2", history.getJSONObject(0).getString("content"))
        assertEquals("Person 1 owes you ₹500.", history.getJSONObject(1).getString("content")) // names hidden again
    }

    @Test fun aFailedQuestionSavesNothing() = runTest {
        reply = { HttpResponse(429, """{"error":"limit"}""") }
        assertEquals(AskResult.Failed(AiFailure.LIMIT), repo.ask(null, "Hi", today))
        assertTrue(db.aiDao().observeConversations().first().isEmpty())
    }

    @Test fun deletingAChatHidesItAndUndoBringsItBack() = runTest {
        val id = (repo.ask(null, "Hi", today, now = 1_000) as AskResult.Answered).conversationId
        val at = repo.delete(id, now = 5_000)
        assertTrue(db.aiDao().observeConversations().first().isEmpty())
        repo.undoDelete(id, at, now = 6_000)
        assertEquals(2, db.aiDao().messages(id).size)
    }
}
