package com.darsh.expensetracker.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.BackupCrypto
import com.darsh.expensetracker.core.database.backup.BackupTooNewException
import com.darsh.expensetracker.core.database.backup.DatabaseBackup
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.TagEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.core.database.entity.TransactionHistoryEntity
import com.darsh.expensetracker.core.database.entity.TransactionTagEntity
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
import java.io.File

/** Checks from specs/v0.2/2.14-backup-restore.md. Few key rounds keep the tests quick. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BackupTest {
    private lateinit var context: Context
    private lateinit var phone: AppDatabase
    private lateinit var newPhone: AppDatabase
    private val password = "monsoon-2026".toCharArray()

    @Before
    fun open() {
        context = ApplicationProvider.getApplicationContext()
        phone = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        newPhone = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun close() {
        phone.close()
        newPhone.close()
    }

    private fun backupOf(db: AppDatabase, name: String) =
        DatabaseBackup(db, File(context.filesDir, "$name-safety.etbak").also { it.delete() }, { "phone-key".toCharArray() }, rounds = 1_000)

    private suspend fun fill(db: AppDatabase) {
        db.accountDao().upsert(account("hdfc", "HDFC Savings", 10_000_00))
        db.accountDao().upsert(account("cash", "Cash", 500_00))
        db.transactionDao().upsert(entry("e1", "EXPENSE", 450_00, "hdfc", "Weekly DMart run"))
        db.transactionDao().upsert(entry("e2", "INCOME", 50_000_00, "hdfc", "Salary"))
        db.transactionDao().upsert(entry("e3", "EXPENSE", 40_00, "cash", null).copy(isDeleted = true, deletedAt = 9, refundOfId = "e1"))
        db.tagDao().upsert(TagEntity(id = "t1", createdAt = 1, updatedAt = 1, name = "Groceries", color = null, taxSection = null))
        db.tagDao().upsertLink(TransactionTagEntity(id = "l1", createdAt = 1, updatedAt = 1, transactionId = "e1", tagId = "t1"))
        db.historyDao().insert(
            TransactionHistoryEntity(id = "h1", createdAt = 1, updatedAt = 1, transactionId = "e1", version = 1, action = "CREATE", snapshot = "{}"),
        )
    }

    private fun account(id: String, name: String, opening: Long) = AccountEntity(
        id = id, createdAt = 1, updatedAt = 1, name = name, type = "BANK", icon = "Bank", color = "#2E7D32",
        openingBalancePaise = opening, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
    )

    private fun entry(id: String, type: String, paise: Long, account: String, note: String?) = TransactionEntity(
        id = id, createdAt = 1, updatedAt = 1, type = type, amountPaise = paise, mySharePaise = paise, date = "2026-12-04",
        time = null, accountId = account, toAccountId = null, categoryId = null, subcategoryId = null, note = note,
        direction = null, personId = null, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
        subscriptionId = null, incomeSourceId = null, sipId = null,
    )

    private suspend fun balances(db: AppDatabase): List<AccountWithBalance> = db.accountDao().observeWithBalances().first()

    private fun count(db: AppDatabase, sql: String): Int =
        db.openHelper.readableDatabase.query(sql).use { it.moveToFirst(); it.getInt(0) }

    @Test fun backUpThenRestoreOnANewPhoneBringsEverythingBack() = runTest {
        fill(phone)
        val file = backupOf(phone, "a").create(password)
        val restore = backupOf(newPhone, "b")
        val opened = restore.open(file, password)
        assertEquals(2, opened.summary.entries)
        assertEquals(2, opened.summary.accounts)
        restore.restore(opened)

        assertEquals(balances(phone), balances(newPhone))
        assertEquals(3, count(newPhone, "SELECT COUNT(*) FROM transactions"))
        assertEquals(1, count(newPhone, "SELECT COUNT(*) FROM transaction_tags"))
        assertEquals(1, count(newPhone, "SELECT COUNT(*) FROM tags"))
        assertEquals(1, count(newPhone, "SELECT COUNT(*) FROM transaction_history"))
        // The link from a refund, or a transfer sent back (spec 21.2), comes along.
        assertEquals("e1", newPhone.transactionDao().get("e3")!!.refundOfId)
        // Restored rows count as changed now, so they win over the cloud copy (spec 7.3).
        assertEquals(newPhone.transactionDao().get("e1")!!.copy(updatedAt = 1), phone.transactionDao().get("e1"))
        // The search index covers the restored notes.
        assertEquals(1, count(newPhone, "SELECT COUNT(*) FROM transactions_fts WHERE transactions_fts MATCH 'dmart*'"))
    }

    @Test fun aWrongPasswordChangesNothing() = runTest {
        fill(phone)
        val file = backupOf(phone, "a").create(password)
        newPhone.accountDao().upsert(account("mine", "Mine", 1_00))
        val before = balances(newPhone)
        val restore = backupOf(newPhone, "b")
        try {
            restore.open(file, "not-the-password".toCharArray())
            throw AssertionError("A wrong password must be refused")
        } catch (_: BackupCrypto.WrongPasswordException) {
        }
        assertEquals(before, balances(newPhone))
        assertFalse(restore.canUndoRestore())
    }

    @Test fun restoringReplacesEverythingAndKeepsASafetyCopyThatCanBeRestored() = runTest {
        fill(phone)
        val file = backupOf(phone, "a").create(password)
        newPhone.accountDao().upsert(account("mine", "Mine", 1_00))
        val restore = backupOf(newPhone, "b")
        restore.restore(restore.open(file, password))
        assertEquals(listOf("cash", "hdfc"), balances(newPhone).map { it.id }.sorted())
        assertTrue(restore.canUndoRestore())

        restore.undoRestore()
        assertEquals(listOf("mine"), balances(newPhone).map { it.id })
        assertFalse(restore.canUndoRestore())
    }

    @Test fun aBackupFromANewerAppIsRefused() = runTest {
        val json = DatabaseBackup.dump(AppDatabase.VERSION + 1, 1) { phone.openHelper.readableDatabase.query(it) }
        val file = BackupCrypto.encrypt(json.toString().toByteArray(), password, rounds = 1_000)
        try {
            backupOf(newPhone, "b").open(file, password)
            throw AssertionError("A newer backup must be refused")
        } catch (e: BackupTooNewException) {
            assertTrue(e.message!!.contains("Update the app first"))
        }
    }

    @Test fun anotherEncryptedFileIsNotABackup() {
        val file = BackupCrypto.encrypt(JSONObject().put("hello", 1).toString().toByteArray(), password, rounds = 1_000)
        try {
            backupOf(newPhone, "b").open(file, password)
            throw AssertionError("Not a backup")
        } catch (_: BackupCrypto.NotABackupException) {
        }
    }

    /** Spec 2.14: a backup made on database version 1 restores on version 2. */
    @Test fun aBackupFromDatabaseVersion1RestoresOnTheCurrentVersion() = runTest {
        val v1 = context.getDatabasePath("backup_v1.db").also { it.parentFile?.mkdirs(); it.delete() }
        MigrationTest.createFromSchema(v1, 1)
        val json = SQLiteDatabase.openDatabase(v1.path, null, SQLiteDatabase.OPEN_READWRITE).use { old ->
            old.execSQL(
                "INSERT INTO accounts (id, user_id, created_at, updated_at, is_deleted, sync_status, name, type, icon, color, " +
                    "opening_balance_paise, opening_date, include_in_net_worth, is_archived, sort_order) " +
                    "VALUES ('hdfc', 'local', 1, 1, 0, 'PENDING', 'HDFC', 'BANK', 'Bank', '#000000', 100000, '2026-01-01', 1, 0, 0)",
            )
            old.execSQL(
                "INSERT INTO transactions (id, user_id, created_at, updated_at, is_deleted, sync_status, type, amount_paise, " +
                    "my_share_paise, date, account_id, note) VALUES ('e1', 'local', 1, 1, 0, 'PENDING', 'EXPENSE', 2500, 2500, '2026-11-02', 'hdfc', 'DMart')",
            )
            DatabaseBackup.dump(1, 1) { sql -> old.rawQuery(sql, null) }
        }
        val file = BackupCrypto.encrypt(json.toString().toByteArray(), password, rounds = 1_000)
        val restore = backupOf(newPhone, "b")
        val opened = restore.open(file, password)
        assertEquals(1, opened.summary.databaseVersion)
        restore.restore(opened)
        assertEquals(100000L - 2500L, balances(newPhone).single().balancePaise)
        assertEquals(1, count(newPhone, "SELECT COUNT(*) FROM transactions_fts WHERE transactions_fts MATCH 'dmart*'"))
    }

    @Test fun restoredRowsArePendingAndTheCloudSignInIsKept() = runTest {
        fill(phone)
        val file = backupOf(phone, "a").create(password)
        val sql = newPhone.openHelper.writableDatabase
        SettingsStore(newPhone.settingsDao()).set(SettingsStore.Key.CloudRefreshToken, "refresh-now")
        SettingsStore(newPhone.settingsDao()).set(SettingsStore.Key.DataOwnerId, "u1")
        newPhone.historyDao().insertTombstone(com.darsh.expensetracker.core.database.entity.SyncTombstoneEntity("transactions", "gone", 5))
        sql.execSQL("INSERT INTO sync_state (table_name, last_pulled_at, last_pushed_at) VALUES ('transactions', 99, 99)")
        val restore = backupOf(newPhone, "b")
        restore.restore(restore.open(file, password), now = 12_345)

        assertEquals(0, count(newPhone, "SELECT COUNT(*) FROM transactions WHERE sync_status != 'PENDING' OR updated_at != 12345"))
        assertEquals(0, count(newPhone, "SELECT COUNT(*) FROM accounts WHERE sync_status != 'PENDING' OR updated_at != 12345"))
        val settings = SettingsStore(newPhone.settingsDao())
        assertEquals("refresh-now", settings.getString(SettingsStore.Key.CloudRefreshToken))
        assertEquals("u1", settings.getString(SettingsStore.Key.DataOwnerId))
        assertEquals(1, count(newPhone, "SELECT COUNT(*) FROM sync_tombstones WHERE row_id = 'gone'"))
        assertEquals(0, count(newPhone, "SELECT COUNT(*) FROM sync_state"))
    }
}
