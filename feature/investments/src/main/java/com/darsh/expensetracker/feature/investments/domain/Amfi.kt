package com.darsh.expensetracker.feature.investments.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One scheme from the AMFI NAV file (spec 6.7). [navX10000] is null when AMFI shows "N.A.". */
data class AmfiScheme(val code: String, val name: String, val fundHouse: String?, val navX10000: Long?, val navDate: LocalDate?)

/**
 * Reads AMFI's public NAV file, https://portal.amfiindia.com/spages/NAVAll.txt. Its data lines look like
 * `119551;INF209KA12Z1;INF209KA13Z9;Aditya Birla Sun Life Banking & PSU Debt Fund - Direct - IDCW;105.9615;04-Dec-2026`.
 * Lines without five semicolons are headings: a scheme type such as "Open Ended Schemes(Debt Scheme)", or a fund house.
 */
object Amfi {
    const val URL = "https://portal.amfiindia.com/spages/NAVAll.txt"
    private val DATE = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH)

    fun parse(lines: Sequence<String>): List<AmfiScheme> {
        var house: String? = null
        val out = mutableListOf<AmfiScheme>()
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val parts = line.split(';')
            if (parts.size < 6) {
                if (!isSchemeType(line)) house = line
                continue
            }
            val code = parts[0].trim()
            if (code.isEmpty() || !code.all(Char::isDigit)) continue // the header line
            out += AmfiScheme(
                code = code,
                name = parts[3].trim().replace(Regex("\\s+"), " "),
                fundHouse = house,
                navX10000 = FundMath.parseFourDecimals(parts[4]),
                navDate = runCatching { LocalDate.parse(parts[5].trim(), DATE) }.getOrNull(),
            )
        }
        return out
    }

    /** Throws when the file doesn't look like AMFI's, so nothing wrong is ever saved (spec 6.7). */
    fun parseOrFail(lines: Sequence<String>): List<AmfiScheme> {
        val list = parse(lines)
        check(list.size >= 100) { "The AMFI file had only ${list.size} schemes" }
        return list
    }

    private fun isSchemeType(line: String): Boolean =
        line.startsWith("Open Ended", ignoreCase = true) || line.startsWith("Close Ended", ignoreCase = true) ||
            line.startsWith("Interval Fund", ignoreCase = true)

    /** Funds whose name has every word typed, best matches first, for the "Add fund" search. */
    fun search(schemes: List<AmfiScheme>, query: String, limit: Int = 50): List<AmfiScheme> {
        val words = query.lowercase().split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return schemes.asSequence()
            .filter { s -> val n = s.name.lowercase(); words.all { it in n } }
            .sortedWith(compareBy({ !it.name.contains("direct", ignoreCase = true) }, { !it.name.contains("growth", ignoreCase = true) }, { it.name.length }))
            .take(limit)
            .toList()
    }
}
