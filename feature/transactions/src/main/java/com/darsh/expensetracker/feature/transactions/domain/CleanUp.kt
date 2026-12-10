package com.darsh.expensetracker.feature.transactions.domain

/** The automatic clean up rules (spec 9.4). No Android here. */
object CleanUp {
    const val DAY_MS = 86_400_000L

    /** How long an entry waits in Trash by default. */
    const val DEFAULT_DAYS = 90

    /** The Trash periods to pick from. Null means never. */
    val CHOICES: List<Int?> = listOf(30, 90, 180, null)

    /** History of an entry deleted for good goes this many days later (spec 2.9). */
    const val HISTORY_DAYS = 90

    /** Exports are removed after a day, and the "before restore" safety copy after 30 days. */
    const val EXPORT_MAX_AGE_MS = DAY_MS
    const val SAFETY_COPY_MAX_AGE_MS = 30 * DAY_MS

    private const val NEVER = "never"

    /** The stored setting: "30", "90", "180" or "never". Anything else is the default. */
    fun parse(stored: String): Int? = if (stored == NEVER) null else stored.toIntOrNull()?.takeIf { it > 0 } ?: DEFAULT_DAYS

    fun store(days: Int?): String = days?.toString() ?: NEVER

    fun label(days: Int?): String = days?.let { "$it days" } ?: "Never"

    fun cutoff(now: Long, days: Int): Long = now - days * DAY_MS

    /** An entry in Trash: when it went there, and the expense it refunds, if any. */
    data class Trashed(val id: String, val deletedAt: Long?, val refundOfId: String?)

    /**
     * When each entry in Trash will be deleted for good, by id (spec 9.4). A refund whose expense is also in
     * Trash follows the expense's date, so they go together. Empty for "Never".
     */
    fun goesAt(trash: List<Trashed>, days: Int?): Map<String, Long> {
        if (days == null) return emptyMap()
        val byId = trash.associateBy { it.id }
        return trash.mapNotNull { t ->
            val clock = t.refundOfId?.let(byId::get)?.deletedAt ?: t.deletedAt ?: return@mapNotNull null
            t.id to clock + days * DAY_MS
        }.toMap()
    }

    /**
     * The entries to delete for good now. A refund whose expense is also in Trash is left out: deleting
     * the expense takes its refunds with it (2.11), on the expense's date.
     */
    fun due(trash: List<Trashed>, now: Long, days: Int?): List<String> {
        if (days == null) return emptyList()
        val inTrash = trash.map { it.id }.toSet()
        val goes = goesAt(trash, days)
        return trash.filter { t -> t.refundOfId !in inTrash && (goes[t.id] ?: Long.MAX_VALUE) <= now }.map { it.id }
    }

    /** How many entries [due] removes, counting refunds that go with their expense. */
    fun dueCount(trash: List<Trashed>, now: Long, days: Int?): Int {
        val due = due(trash, now, days).toSet()
        return due.size + trash.count { it.refundOfId in due }
    }

    /** A file older than [maxAgeMs] is removed. */
    fun isOld(lastModified: Long, now: Long, maxAgeMs: Long): Boolean = lastModified > 0 && now - lastModified > maxAgeMs

    /** The last clean up, stored as "time|count". */
    fun storeLast(at: Long, removed: Int): String = "$at|$removed"

    fun parseLast(stored: String): Pair<Long, Int>? {
        val parts = stored.split('|')
        val at = parts.getOrNull(0)?.toLongOrNull() ?: return null
        return at to (parts.getOrNull(1)?.toIntOrNull() ?: 0)
    }
}
