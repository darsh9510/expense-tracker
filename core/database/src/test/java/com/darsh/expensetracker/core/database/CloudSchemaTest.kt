package com.darsh.expensetracker.core.database

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.sync.CloudTables
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * The cloud tables in supabase/migrations match the phone's newest database layout (spec 7.1),
 * so the two can't drift apart. Adding a phone column without a cloud migration fails here.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CloudSchemaTest {
    private val sql: String = File("../../supabase/migrations").listFiles { f -> f.name.endsWith(".sql") }!!
        .sortedBy { it.name }.joinToString("\n") { it.readText() }.lowercase()

    /** Tables and columns of the cloud, read from the CREATE TABLE and ADD COLUMN statements. */
    private fun cloudTables(): Map<String, Set<String>> {
        val tables = mutableMapOf<String, MutableSet<String>>()
        Regex("""create table public\.(\w+) \((.*?)\n\);""", RegexOption.DOT_MATCHES_ALL).findAll(sql).forEach { m ->
            tables[m.groupValues[1]] = m.groupValues[2].lines().map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("primary key") }
                .map { it.substringBefore(' ') }.toMutableSet()
        }
        Regex("""alter table public\.(\w+) add column (\w+)""").findAll(sql).forEach { m ->
            tables.getOrPut(m.groupValues[1]) { mutableSetOf() }.add(m.groupValues[2])
        }
        return tables
    }

    /** Tables and columns of the phone's newest saved layout (core/database/schemas). */
    private fun phoneTables(): Map<String, Set<String>> {
        val dir = File("schemas/${AppDatabase::class.java.name}")
        val newest = dir.listFiles()!!.mapNotNull { it.nameWithoutExtension.toIntOrNull() }.max()
        val entities = JSONObject(File(dir, "$newest.json").readText()).getJSONObject("database").getJSONArray("entities")
        return (0 until entities.length()).associate { i ->
            val e = entities.getJSONObject(i)
            val fields = e.getJSONArray("fields")
            e.getString("tableName") to (0 until fields.length()).map { fields.getJSONObject(it).getString("columnName") }.toSet()
        }
    }

    @Test
    fun everySyncedTableAndColumnIsInTheCloud() {
        val cloud = cloudTables()
        val phone = phoneTables().filterKeys { it !in CloudTables.PHONE_ONLY_TABLES }
        assertEquals("Cloud tables", phone.keys.sorted(), cloud.keys.sorted())
        phone.forEach { (table, columns) ->
            val expected = columns.filterNot { CloudTables.isPhoneOnly(table, it) }.toSet() + CloudTables.SERVER_UPDATED_AT
            assertEquals("Columns of $table", expected.sorted(), cloud.getValue(table).sorted())
        }
    }

    @Test
    fun everyCloudTableIsPrivateAndKeepsTheNewestEdit() {
        cloudTables().keys.forEach { table ->
            assertTrue("$table: Row Level Security", "alter table public.$table enable row level security;" in sql)
            assertTrue("$table: own rows only", Regex("""create policy \w+ on public\.$table for all to authenticated using \(user_id = \(select auth\.uid\(\)\)\) with check \(user_id = \(select auth\.uid\(\)\)\)""").containsMatchIn(sql))
            assertTrue("$table: newest edit wins", Regex("""before insert or update on public\.$table for each row execute function public\.keep_newest\(\)""").containsMatchIn(sql))
            assertTrue("$table: index for downloads", "on public.$table (user_id, server_updated_at)" in sql)
        }
    }

    @Test
    fun theCloudHasNoForeignKeys() {
        assertTrue("Rows must be able to arrive in any order", "references" !in sql)
    }

    @Test
    fun syncGoesThroughEverySyncedTableOnce() {
        val synced = phoneTables().keys.filter { it !in CloudTables.PHONE_ONLY_TABLES }.sorted()
        assertEquals(synced, CloudTables.SYNC_ORDER.sorted())
        assertEquals(CloudTables.SYNC_ORDER.size, CloudTables.SYNC_ORDER.toSet().size)
    }
}
