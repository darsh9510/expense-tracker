package com.darsh.expensetracker.feature.sync.domain

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Invite codes for Partner mode (spec 19.1): 6 letters and digits, without look-alikes such as O and 0. */
object PartnerCode {
    const val LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    const val LENGTH = 6

    /** "  ktr m4p " becomes "KTRM4P". */
    fun clean(typed: String): String = typed.uppercase().filter { it.isLetterOrDigit() }.take(LENGTH)

    fun looksRight(code: String): Boolean = code.length == LENGTH && code.all { it in LETTERS }
}

/** Who you are linked with (spec 19.1): the other person's cloud id and name, and since when. */
data class PartnerLink(val partnerId: String, val partnerName: String, val linkedAt: Long) {
    fun encode(): String = listOf(partnerId, partnerName.replace("|", " "), linkedAt.toString()).joinToString("|")

    companion object {
        fun decode(text: String): PartnerLink? {
            val p = text.split('|')
            if (p.size != 3 || p[0].isBlank()) return null
            return PartnerLink(p[0], p[1], p[2].toLongOrNull() ?: return null)
        }
    }
}

/** What you share with your partner (spec 19.2): ticked account and budget ids, and whether notes go too. */
data class PartnerShares(val accounts: Set<String> = emptySet(), val budgets: Set<String> = emptySet(), val notes: Boolean = false) {
    val isEmpty: Boolean get() = accounts.isEmpty() && budgets.isEmpty()

    fun withAccount(id: String, on: Boolean) = copy(accounts = if (on) accounts + id else accounts - id)
    fun withBudget(id: String, on: Boolean) = copy(budgets = if (on) budgets + id else budgets - id)

    /** Stored as "a=id1,id2;b=id3;notes=1". */
    fun encode(): String = "a=" + accounts.sorted().joinToString(",") + ";b=" + budgets.sorted().joinToString(",") + ";notes=" + (if (notes) "1" else "0")

    companion object {
        fun decode(text: String): PartnerShares {
            val parts = text.split(';').mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
            fun ids(key: String) = parts[key].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            return PartnerShares(ids("a"), ids("b"), parts["notes"] == "1")
        }
    }
}

/** The words of Partner mode (spec 19.1). Plain Kotlin, so they are tested without a phone. */
object PartnerText {
    /** The cloud's refusals, in plain words. */
    fun error(cloudMessage: String?): String = when {
        cloudMessage == null -> "That didn't work. Try again in a moment."
        "bad code" in cloudMessage -> "That code didn't work. Ask for a new one."
        "own code" in cloudMessage -> "That's your own code."
        "already linked" in cloudMessage -> "One of you is already linked with someone. Stop sharing there first."
        "signed out" in cloudMessage -> "Sign in to the cloud first to share with a partner."
        "partner_" in cloudMessage || "link_partner" in cloudMessage || "PGRST202" in cloudMessage ->
            "Partner mode isn't set up in the cloud yet. Run 0005_partner.sql in Supabase (docs/CLOUD-SETUP.md)."
        else -> "That didn't work. Try again in a moment."
    }

    const val OFFLINE = "Connect to the internet to link."

    /** "Linked with Priya since 23 Dec". */
    fun since(link: PartnerLink, zone: ZoneId = ZoneId.systemDefault()): String =
        "Linked with ${link.partnerName} since " + Instant.ofEpochMilli(link.linkedAt).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM"))

    /** The name your partner sees, at first: "darsh.p" from "darsh.p@gmail.com", with a capital. */
    fun defaultName(email: String): String =
        email.substringBefore('@').trim().replaceFirstChar { it.uppercase() }.ifBlank { "Your partner" }

    /** "Priya shares 2 accounts and 1 budget", or null when nothing is shared. */
    fun shareSummary(name: String, accounts: Int, budgets: Int): String? {
        val parts = listOfNotNull(
            accounts.takeIf { it > 0 }?.let { "$it ${if (it == 1) "account" else "accounts"}" },
            budgets.takeIf { it > 0 }?.let { "$it ${if (it == 1) "budget" else "budgets"}" },
        )
        return if (parts.isEmpty()) null else "$name shares " + parts.joinToString(" and ")
    }
}

/**
 * The shared copy your phone writes for your partner after each sync (spec 19.2), and what their page shows
 * (spec 19.3). Only ticked accounts and budgets are in it; notes only when Share notes is on; never people.
 */
data class PartnerSnapshot(
    val name: String,
    val updatedAt: Long,
    val accounts: List<Account>,
    val entries: List<Entry>,
    val month: Month?,
    val budgets: List<Budget>,
) {
    data class Account(val id: String, val name: String, val type: String, val icon: String, val color: String, val balancePaise: Long)

    /** One entry as seen from one shared account: [changePaise] is what it did to that account's balance. */
    data class Entry(val id: String, val accountId: String, val date: String, val title: String, val note: String?, val changePaise: Long)

    /** This month on the shared accounts: "December 2026", the dates for a payday month, what was spent and on what. */
    data class Month(val label: String, val dates: String?, val spentPaise: Long, val top: List<Line>)

    data class Line(val name: String, val paise: Long)

    data class Budget(val name: String, val spentPaise: Long, val limitPaise: Long, val paceText: String?)

    val summary: String? get() = PartnerText.shareSummary(name, accounts.size, budgets.size)
}

/** The rules for building a shared copy (spec 19.2). */
object PartnerRules {
    /** Entries go back this many months. */
    const val MONTHS = 12L

    /**
     * How an entry is named for your partner, from one account's side. People are never named: a loan or settle up is
     * "Money in" or "Money out". A transfer names the other account only when that one is shared too.
     */
    fun entryTitle(type: String, into: Boolean, categoryName: String?, subcategoryName: String?, otherAccountName: String?, otherShared: Boolean): String = when (type) {
        "TRANSFER" -> when {
            otherShared && otherAccountName != null -> if (into) "Transfer from $otherAccountName" else "Transfer to $otherAccountName"
            else -> if (into) "Transfer in" else "Transfer out"
        }
        "DEBT" -> if (into) "Money in" else "Money out"
        "ADJUSTMENT" -> "Balance fix"
        else -> listOfNotNull(categoryName, subcategoryName).joinToString(" › ").ifBlank {
            when (type) { "INCOME" -> "Income"; "REFUND" -> "Refund"; else -> "Expense" }
        }
    }

    /** The months one shared account has entries in, newest first (spec 19.3). */
    fun months(entries: List<PartnerSnapshot.Entry>, accountId: String): List<YearMonth> =
        entries.filter { it.accountId == accountId }.mapNotNull { runCatching { YearMonth.parse(it.date.take(7)) }.getOrNull() }.distinct().sortedDescending()

    /** One account's entries in one month, newest first. */
    fun entriesIn(entries: List<PartnerSnapshot.Entry>, accountId: String, month: YearMonth): List<PartnerSnapshot.Entry> =
        entries.filter { it.accountId == accountId && it.date.startsWith(month.toString()) }.sortedByDescending { it.date }

    /** "Offline. Showing what Priya shared at 10:42 AM." (or "on 21 Dec" when it isn't today). */
    fun offlineText(name: String, updatedAt: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val then = Instant.ofEpochMilli(updatedAt).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val whenText = if (then.toLocalDate() == today) "at " + then.format(DateTimeFormatter.ofPattern("h:mm a")) else "on " + then.format(DateTimeFormatter.ofPattern("d MMM"))
        return "Offline. Showing what $name shared $whenText."
    }

    /** "Updated 5 minutes ago", "Updated 3 hours ago", "Updated on 21 Dec". */
    fun updatedText(updatedAt: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val minutes = ((now - updatedAt) / 60_000).coerceAtLeast(0)
        return when {
            minutes < 1 -> "Updated just now"
            minutes < 60 -> "Updated $minutes ${if (minutes == 1L) "minute" else "minutes"} ago"
            minutes < 24 * 60 -> (minutes / 60).let { h -> "Updated $h ${if (h == 1L) "hour" else "hours"} ago" }
            else -> "Updated on " + Instant.ofEpochMilli(updatedAt).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM"))
        }
    }
}
