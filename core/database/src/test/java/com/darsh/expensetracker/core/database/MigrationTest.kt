package com.darsh.expensetracker.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * Migration safety (PLAN.md v0.1 feature 1.14).
 *
 * 1. The layout of every database version is saved in core/database/schemas/ (committed to Git).
 * 2. A database made with every OLD layout upgrades to the newest version through Migrations.ALL,
 *    and Room confirms the result matches the newest layout exactly. A missing or wrong
 *    migration fails this test, so it can never reach the phone.
 * 3. The data-wiping fallback is never used anywhere in the code.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MigrationTest {
    private val schemaDir = File("schemas/${AppDatabase::class.java.name}")

    @Test
    fun everyVersionHasASavedSchema() {
        for (version in 1..AppDatabase.VERSION) {
            assertTrue("Missing schema file for version $version", File(schemaDir, "$version.json").exists())
        }
    }

    @Test
    fun everyOldVersionUpgradesToTheNewest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        for (version in 1 until AppDatabase.VERSION) {
            val file = context.getDatabasePath("migration_test_v$version.db")
            file.parentFile?.mkdirs()
            file.delete()
            createFromSchema(file, version)
            val db = Room.databaseBuilder(context, AppDatabase::class.java, file.absolutePath)
                .addMigrations(*Migrations.ALL)
                .allowMainThreadQueries()
                .build()
            // Opening runs the migrations, then Room checks every table against the newest layout.
            db.openHelper.writableDatabase.query("SELECT 1").close()
            db.close()
        }
    }

    @Test
    fun theDataWipingFallbackIsNeverUsed() {
        val offenders = File("src/main").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { f -> f.readLines().any { line -> !line.trim().startsWith("//") && "fallbackToDestructiveMigration" in line } }
            .toList()
        assertTrue("fallbackToDestructiveMigration used in $offenders", offenders.isEmpty())
    }

    /** Builds a database file exactly as an old app version would have, from its saved schema. */
    private fun createFromSchema(file: File, version: Int) {
        val json = JSONObject(File(schemaDir, "$version.json").readText()).getJSONObject("database")
        val sqlite = SQLiteDatabase.openOrCreateDatabase(file, null)
        val entities = json.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            sqlite.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                sqlite.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
        }
        val setup = json.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) sqlite.execSQL(setup.getString(i))
        sqlite.version = version
        sqlite.close()
    }
}
