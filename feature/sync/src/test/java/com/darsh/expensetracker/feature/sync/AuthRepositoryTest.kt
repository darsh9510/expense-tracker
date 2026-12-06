package com.darsh.expensetracker.feature.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.feature.sync.data.AuthRepository
import com.darsh.expensetracker.feature.sync.data.HttpResponse
import com.darsh.expensetracker.feature.sync.data.SupabaseAuth
import com.darsh.expensetracker.feature.sync.domain.AccountState
import com.darsh.expensetracker.feature.sync.domain.SignInResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 7.2 checks with a real database and a pretend cloud. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AuthRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private val cloud = FakeCloud()
    private val config = CloudConfig("https://x.supabase.co", "sb_publishable_test", "web.apps.googleusercontent.com")
    private lateinit var repo: AuthRepository

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsStore(db.settingsDao())
        repo = AuthRepository(config, SupabaseAuth(config, cloud), settings)
    }

    @After fun close() = db.close()

    @Test fun signingInStoresTheAccountAndShowsTheEmail() = runTest {
        cloud.handler = { FakeCloud.session("u1", "darsh@example.com") }
        assertEquals(SignInResult.Success("darsh@example.com"), repo.signIn("google-token", "raw-nonce", now = 1_000))
        assertEquals(AccountState.SignedIn("darsh@example.com"), repo.observeState().first())
        assertEquals("u1", settings.getString(Key.DataOwnerId))
        val sent = cloud.requests.single()
        assertTrue(sent.url.endsWith("/auth/v1/token?grant_type=id_token"))
        assertTrue(sent.body!!.contains("\"nonce\":\"raw-nonce\""))
        assertEquals("sb_publishable_test", sent.headers["apikey"])
    }

    @Test fun anotherAccountIsRefused() = runTest {
        cloud.handler = { FakeCloud.session("u1", "darsh@example.com") }
        repo.signIn("t", "n")
        repo.signOut()
        cloud.handler = { r -> if (r.url.endsWith("/logout")) HttpResponse(204, "") else FakeCloud.session("u2", "other@example.com") }
        assertEquals(SignInResult.WrongAccount, repo.signIn("t", "n"))
        assertEquals(AccountState.SignedOut, repo.observeState().first())
        assertEquals("u1", settings.getString(Key.DataOwnerId))
    }

    @Test fun signOutKeepsTheDataOwner() = runTest {
        cloud.handler = { FakeCloud.session("u1", "darsh@example.com") }
        repo.signIn("t", "n")
        repo.signOut()
        assertFalse(repo.isSignedIn())
        assertEquals("u1", repo.dataOwnerId())
    }

    @Test fun anExpiredAccessIsRenewedWithoutAskingAgain() = runTest {
        cloud.handler = { FakeCloud.session("u1", "d@example.com", access = "old", expiresIn = 3600) }
        repo.signIn("t", "n", now = 0)
        assertEquals("old", repo.accessToken(now = 1_000))
        cloud.handler = { FakeCloud.session("u1", "d@example.com", access = "new") }
        assertEquals("new", repo.accessToken(now = 3_600_000))
        assertTrue(cloud.requests.last().url.endsWith("grant_type=refresh_token"))
    }

    @Test fun aRefusedRenewalSignsYouOut() = runTest {
        cloud.handler = { FakeCloud.session("u1", "d@example.com") }
        repo.signIn("t", "n", now = 0)
        cloud.handler = { HttpResponse(400, """{"error_description":"Invalid Refresh Token"}""") }
        assertNull(repo.accessToken(now = 10_000_000))
        assertFalse(repo.isSignedIn())
    }

    @Test fun offlineSignInChangesNothing() = runTest {
        cloud.offline = true
        assertEquals(SignInResult.Offline, repo.signIn("t", "n"))
        assertEquals(AccountState.SignedOut, repo.observeState().first())
    }

    @Test fun aBuildWithoutCloudSettingsSaysSo() = runTest {
        val bare = AuthRepository(CloudConfig("", "", ""), SupabaseAuth(CloudConfig("", "", ""), cloud), settings)
        assertEquals(AccountState.NotSetUp, bare.observeState().first())
    }
}
