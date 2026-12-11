package com.darsh.expensetracker.core.database.testdata

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.room.Room
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.DatabaseKeyProvider
import com.darsh.expensetracker.core.database.DatabaseKeyUpgrade
import com.darsh.expensetracker.core.database.Migrations
import com.darsh.expensetracker.core.database.SqlCipherFiles
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.time.LocalDate

/**
 * Developer switch > Use test data (spec 9.5): the app opens a separate test database filled with ten years of
 * made-up data, and your own database is left alone. Test builds only: the daily app never opens it, even
 * though both builds share the phone's storage. Sync and the AI are off while it is on.
 */
object TestData {
    const val DB_NAME = "expense-tracker-testdata.db"
    private const val PREFS = "test_data"
    private const val ON = "on"

    private fun isTestBuild(context: Context) = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** Whether this start uses the test database. Always false in the daily app. */
    fun isOn(context: Context): Boolean =
        isTestBuild(context) && context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ON, false)

    fun setOn(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ON, on && isTestBuild(context)).commit()
    }

    /** The database's key: the same direct key scheme as the real one (issue 76), so timings match. */
    fun key(context: Context): ByteArray {
        System.loadLibrary("sqlcipher")
        return DatabaseKeyUpgrade(SqlCipherFiles(context)).keyFor(DB_NAME, DatabaseKeyProvider(context).getPassphrase())
    }

    /** Makes the test database with ten years of data, unless it is already there. Slow: run it off the main thread. */
    fun prepare(context: Context, today: LocalDate = LocalDate.now(), progress: (String) -> Unit = {}) {
        if (!isTestBuild(context)) return
        val db = Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
            .openHelperFactory(SupportOpenHelperFactory(key(context)))
            .addMigrations(*Migrations.ALL)
            .build()
        try {
            val sql = db.openHelper.writableDatabase
            val empty = sql.query("SELECT COUNT(*) FROM transactions").use { it.moveToFirst(); it.getLong(0) == 0L }
            if (empty) TenYears.fill(sql, today, progress = progress)
        } finally {
            db.close()
        }
    }
}
