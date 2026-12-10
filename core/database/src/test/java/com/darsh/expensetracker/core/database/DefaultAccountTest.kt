package com.darsh.expensetracker.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.accounts.DefaultAccount
import com.darsh.expensetracker.core.database.entity.AccountEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 9.8: the starter Cash account, the default account and "+ New account". */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DefaultAccountTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var accounts: DefaultAccount

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsStore(db.settingsDao())
        accounts = DefaultAccount(db.accountDao(), settings)
    }

    @After fun close() = db.close()

    private suspend fun account(id: String, type: String, name: String = id, archived: Boolean = false, deleted: Boolean = false) = db.accountDao().upsert(
        AccountEntity(
            id = id, createdAt = 1, updatedAt = 1, isDeleted = deleted, name = name, type = type, icon = "Bank", color = "#2E7D32",
            openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = archived, sortOrder = 0,
        ),
    )

    private suspend fun usable() = db.accountDao().observeWithBalances().first().filter { !it.isArchived }

    @Test fun freshInstallGetsCashAsDefault() = runTest {
        accounts.ensureStarter()
        val all = usable()
        assertEquals(listOf("Cash"), all.map { it.name })
        assertEquals(DefaultAccount.STARTER_CASH_ID, accounts.pick(all))
    }

    @Test fun existingCashIsUsedNotDoubled() = runTest {
        account("my_cash", "CASH", "Wallet cash")
        account("hdfc", "BANK")
        accounts.ensureStarter()
        assertEquals(1, usable().count { it.type == "CASH" })
        assertEquals("my_cash", accounts.pick(usable()))
    }

    @Test fun runsOnlyOnceSoADeletedCashStaysDeleted() = runTest {
        accounts.ensureStarter()
        account(DefaultAccount.STARTER_CASH_ID, "CASH", "Cash", deleted = true)
        accounts.ensureStarter()
        assertTrue(usable().none { it.type == "CASH" })
    }

    @Test fun chosenDefaultWinsUntilArchived() = runTest {
        accounts.ensureStarter()
        account("hdfc", "BANK")
        accounts.setDefault("hdfc")
        assertEquals("hdfc", accounts.pick(usable()))
        account("hdfc", "BANK", archived = true)
        assertEquals(DefaultAccount.STARTER_CASH_ID, accounts.pick(usable()))
    }

    @Test fun newAccountFromAnEntry() = runTest {
        val added = accounts.add("Paytm", DefaultAccount.Type.UPI_WALLET, 500_00)
        assertTrue(added is DefaultAccount.Added.Ok)
        val row = db.accountDao().get((added as DefaultAccount.Added.Ok).id)!!
        assertEquals("UPI_WALLET", row.type)
        assertEquals(500_00, row.openingBalancePaise)
        assertEquals(
            DefaultAccount.Added.Invalid("You already have an account called paytm."),
            accounts.add(" paytm ", DefaultAccount.Type.BANK, 0),
        )
        assertEquals(DefaultAccount.Added.Invalid("Give the account a name."), accounts.add("  ", DefaultAccount.Type.BANK, 0))
    }
}
