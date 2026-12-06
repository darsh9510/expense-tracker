package com.darsh.expensetracker

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Spec 7.3: every change on the phone is marked "not uploaded yet" (sync_status = PENDING).
 * New rows get PENDING by default, so these checks look at the ways an existing row is changed.
 */
class PendingChangesTest {
    private val sources: List<File> = File("..").listFiles()!!
        .filter { it.isDirectory && it.name in setOf("app", "core", "feature") }
        .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" && "/src/main/" in it.invariantSeparatorsPath } }

    /** `row.copy(..., updatedAt = now)` must also set syncStatus, or a synced row would never upload again. */
    @Test fun everyEditedRowIsMarkedPending() {
        val offenders = sources.flatMap { f ->
            val text = f.readText()
            Regex("""\.copy\(""").findAll(text).mapNotNull { m ->
                var depth = 1
                var i = m.range.last + 1
                while (depth > 0 && i < text.length) {
                    if (text[i] == '(') depth++ else if (text[i] == ')') depth--
                    i++
                }
                val call = text.substring(m.range.first, i)
                if (Regex("""\bupdatedAt\s*=""").containsMatchIn(call) && "syncStatus" !in call) "${f.name}: ${call.take(80)}" else null
            }.toList()
        }
        assertTrue("Edits that don't mark the row pending:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }

    /** Every SQL UPDATE of a synced table also sets sync_status. */
    @Test fun everySqlUpdateMarksPending() {
        val phoneOnly = setOf("sync_state", "sync_tombstones", "nav_history", "transactions_fts")
        val offenders = sources.flatMap { f ->
            Regex("""UPDATE\s+(\w+)\s+SET([^"]*)""").findAll(f.readText())
                .filter { it.groupValues[1] !in phoneOnly && "sync_status" !in it.groupValues[2] }
                .map { "${f.name}: ${it.value.take(80)}" }.toList()
        }
        assertTrue("Updates that don't mark the row pending:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }

    /** A row deleted for good leaves a tombstone, so the cloud copy is deleted too. */
    @Test fun everyHardDeleteLeavesATombstone() {
        val deletes = sources.filter { "dao" in it.path.lowercase() }.flatMap { f ->
            Regex("""DELETE FROM (\w+)""").findAll(f.readText()).map { it.groupValues[1] }.toList()
        }.toSet()
        val tombstoned = sources.flatMap { f ->
            Regex("""SyncTombstoneEntity\("(\w+)"""").findAll(f.readText()).map { it.groupValues[1] }.toList()
        }.toSet()
        assertTrue("Deleted for good without a tombstone: ${deletes - tombstoned}", (deletes - tombstoned).isEmpty())
    }
}
