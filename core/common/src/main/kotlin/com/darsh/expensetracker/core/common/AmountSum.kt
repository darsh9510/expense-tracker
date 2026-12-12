package com.darsh.expensetracker.core.common

/**
 * Sums in the amount box (spec 12.8): "120+45+30" is worked out to ₹195. Only + and −, no ×, ÷ or brackets.
 * A sum is never stored; only its result is saved. A plain amount like "250.50" reads the same as before.
 */
object AmountSum {
    private const val MINUS = '−'

    private fun isSign(c: Char) = c == '+' || c == '-' || c == MINUS

    /** The numbers and the signs between them: "120+45-5" -> ["120", "45", "5"] and ['+', '-']. */
    private fun split(text: String): Pair<List<String>, List<Char>> {
        val terms = mutableListOf<String>()
        val signs = mutableListOf<Char>()
        val now = StringBuilder()
        for (c in text) {
            if (isSign(c)) { terms += now.toString(); signs += if (c == '+') '+' else '-'; now.clear() } else now.append(c)
        }
        terms += now.toString()
        return terms to signs
    }

    private fun clean(text: String) = text.replace(" ", "").replace(",", "").replace("₹", "")

    /** True when the text has at least two numbers joined by + or −, so it needs working out. */
    fun isSum(text: String): Boolean = split(clean(text)).first.count { it.isNotEmpty() } >= 2

    /**
     * What the amount box holds, in paise: a plain amount or a sum. A sum ending in + or − ignores the last sign.
     * Null when it can't be read. The result can be ₹0 or less, which the form then refuses to save.
     */
    fun paise(text: String): Long? {
        val t = clean(text).trim()
        if (t.isEmpty()) return null
        val (terms, signs) = split(t)
        // The first number can't have a sign in front of it.
        if (terms.first().isEmpty()) return null
        val last = terms.size - 1
        var total = 0L
        for (i in terms.indices) {
            val term = terms[i]
            if (term.isEmpty() && i == last && i > 0) break
            val value = Money.parse(term) ?: return null
            total = if (i == 0 || signs[i - 1] == '+') total + value else total - value
            if (total > Money.MAX_PAISE || total < -Money.MAX_PAISE) return null
        }
        return total
    }

    /**
     * Whether the box may hold this text while typing: numbers with up to 2 decimals, joined by + or −.
     * The number being typed may still be empty or just ".".
     */
    fun accepts(text: String): Boolean {
        if (text.isEmpty()) return true
        if (',' in text || ' ' in text) return false
        val (terms, _) = split(text)
        if (terms.first().isEmpty()) return false
        return terms.withIndex().all { (i, term) ->
            when {
                term.isEmpty() -> i == terms.size - 1
                term == "." -> i == terms.size - 1
                else -> Money.parse(term) != null
            }
        }
    }

    /** The line under the amount while typing a sum: "120 + 45 + 30 = ₹195". Null for a plain amount. */
    fun line(text: String): String? {
        if (!isSum(text)) return null
        val total = paise(text) ?: return null
        val (terms, signs) = split(clean(text))
        val shown = StringBuilder(terms[0])
        for (i in signs.indices) {
            if (terms[i + 1].isEmpty()) break
            shown.append(if (signs[i] == '+') " + " else " $MINUS ").append(terms[i + 1])
        }
        return "$shown = ${Money.formatDetail(total).removeSuffix(".00")}"
    }

    /** What "=" puts in the box: the result as a plain amount, "195" or "100.01". Null when it can't be worked out. */
    fun result(text: String): String? {
        val total = paise(text)?.takeIf { it > 0 } ?: return null
        val rest = total % 100
        return (total / 100).toString() + if (rest == 0L) "" else "." + rest.toString().padStart(2, '0').trimEnd('0')
    }

    /** Draws Indian commas in each number of a sum while it's typed, and − for minus (see Money.groupTyped). */
    fun groupTyped(raw: String): Pair<String, IntArray> {
        val out = StringBuilder()
        val at = IntArray(raw.length + 1)
        var start = 0
        while (true) {
            var end = start
            while (end < raw.length && !isSign(raw[end])) end++
            val (shown, map) = Money.groupTyped(raw.substring(start, end))
            val base = out.length
            for (i in 0 until end - start) at[start + i] = base + map[i]
            out.append(shown)
            if (end >= raw.length) break
            at[end] = out.length
            out.append(if (raw[end] == '+') '+' else MINUS)
            start = end + 1
        }
        at[raw.length] = out.length
        return out.toString() to at
    }
}
