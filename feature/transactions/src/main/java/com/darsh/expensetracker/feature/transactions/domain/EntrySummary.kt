package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.SendBack

/**
 * What the read-only summary page shows for one entry (spec 10.4 item 2). Built from the saved rows by
 * [EntrySummaries.build], so it can be checked without a phone. Amounts are paise.
 */
data class EntrySummary(
    val id: String,
    val type: EntryType,
    val amountPaise: Long,
    /** Your part of a split bill; the same as [amountPaise] when it's all yours. */
    val mySharePaise: Long,
    val date: String,
    val time: String?,
    val categoryName: String?,
    val categoryIcon: String?,
    val categoryColor: String?,
    val subcategoryName: String?,
    val accountName: String?,
    /** Only for transfers. */
    val toAccountName: String?,
    val note: String?,
    /** The accounts' ids, so their names open their pages (spec 13.1). */
    val accountId: String? = null,
    val toAccountId: String? = null,
    val tags: List<String>,
    /** Who was in a split and each share, you first. Empty when it's not split. */
    val shares: List<ShareLine>,
    /** Someone else paid the bill (spec 3.4). */
    val paidByName: String?,
    /** Refunds of this expense (spec 2.6), or the transfers that sent this one back (spec 21.2). */
    val refunds: List<LinkedEntry>,
    /** The expense this refund belongs to, or the transfer this one sends back. */
    val refundOf: LinkedEntry?,
    /** "Made by a recurring schedule" and so on, or null when typed by hand. */
    val source: String?,
    /** How many times it was changed after it was made. */
    val edits: Int,
    /** A transfer marked to send back (spec 21.2): what is left to send, 0 when it has all gone back. Null when not marked. */
    val sendBackLeftPaise: Long? = null,
) {
    val isSplit: Boolean get() = shares.isNotEmpty()
}

/** One person's part of a split. [isMe] marks your own share. */
data class ShareLine(val name: String, val paise: Long, val isMe: Boolean)

/** Another entry linked to this one, which opens its own summary. */
data class LinkedEntry(val id: String, val date: String, val amountPaise: Long)

/** The saved rows a summary is built from. */
data class SummaryRows(
    val id: String,
    val type: String,
    val amountPaise: Long,
    val mySharePaise: Long,
    val date: String,
    val time: String?,
    val categoryId: String?,
    val subcategoryId: String?,
    val accountId: String?,
    val toAccountId: String?,
    val note: String?,
    val tags: List<String>,
    /** (person id, or null for you; share in paise), in the order typed. */
    val shares: List<Pair<String?, Long>>,
    val paidByPersonId: String?,
    val refunds: List<LinkedEntry>,
    val refundOf: LinkedEntry?,
    val recurringRuleId: String?,
    val sipId: String?,
    val subscriptionId: String?,
    val incomeSourceId: String?,
    /** Rows in the edit history, the first being "Created". */
    val historyRows: Int,
    val sendBackLeftPaise: Long? = null,
)

object EntrySummaries {

    fun build(
        rows: SummaryRows,
        categories: List<CategoryItem>,
        accountNames: Map<String, String>,
        peopleNames: Map<String, String>,
    ): EntrySummary {
        val cat = categories.firstOrNull { it.id == rows.categoryId }
        val sub = categories.firstOrNull { it.id == rows.subcategoryId }
        val shares = rows.shares.map { (person, paise) ->
            if (person == null) ShareLine("You", paise, isMe = true)
            else ShareLine(peopleNames[person] ?: "Someone removed", paise, isMe = false)
        }.sortedByDescending { it.isMe }
        return EntrySummary(
            id = rows.id,
            type = EntryType.from(rows.type),
            amountPaise = rows.amountPaise,
            mySharePaise = rows.mySharePaise,
            date = rows.date,
            time = rows.time,
            categoryName = cat?.name,
            categoryIcon = cat?.icon,
            categoryColor = cat?.color,
            subcategoryName = sub?.name,
            accountName = rows.accountId?.let { accountNames[it] },
            toAccountName = rows.toAccountId?.let { accountNames[it] },
            accountId = rows.accountId,
            toAccountId = rows.toAccountId,
            note = rows.note?.takeIf { it.isNotBlank() },
            // The mark has its own line on the page (spec 21.2).
            tags = if (rows.sendBackLeftPaise != null) rows.tags.filterNot(SendBack::isTag) else rows.tags,
            shares = shares,
            paidByName = rows.paidByPersonId?.let { peopleNames[it] ?: "Someone removed" },
            refunds = rows.refunds,
            refundOf = rows.refundOf,
            source = when {
                rows.sipId != null -> "Made by a SIP"
                rows.subscriptionId != null -> "A subscription payment"
                rows.incomeSourceId != null -> "Made by your salary schedule"
                rows.recurringRuleId != null -> "Made by a recurring schedule"
                else -> null
            },
            edits = (rows.historyRows - 1).coerceAtLeast(0),
            sendBackLeftPaise = rows.sendBackLeftPaise,
        )
    }

    /** "Edited once", "Edited 3 times", or null when never edited. */
    fun editsText(edits: Int): String? = when (edits) {
        0 -> null
        1 -> "Edited once"
        else -> "Edited $edits times"
    }
}
