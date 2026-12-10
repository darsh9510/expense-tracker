package com.darsh.expensetracker.core.common

/**
 * Money is always a whole number of paise (₹12.50 = 1250), never a decimal (CLAUDE.md).
 * This turns paise into ₹ text with Indian grouping (₹1,23,456.50) and back.
 * Spec: specs/v0.1/1.7-rupee-formatting.md.
 */
object Money {
    /** The largest amount allowed: ₹9,99,99,99,999.99 (about ₹1,000 crore). */
    const val MAX_PAISE: Long = 999_999_999_999L

    private const val SYMBOL = "₹"
    private const val MINUS = "−" // a proper minus sign, wider than a hyphen
    private const val LAKH_PAISE = 1_00_000_00L
    private const val CRORE_PAISE = 1_00_00_000_00L

    /** For lists: ₹500 for whole rupees, ₹12.50 otherwise. */
    fun formatList(paise: Long): String = format(paise, alwaysShowPaise = false)

    /** For detail views: always two decimals, ₹500.00. */
    fun formatDetail(paise: Long): String = format(paise, alwaysShowPaise = true)

    /** For tight spaces: ₹1.2L (lakh) and ₹3.4Cr (crore). Below one lakh it is the list format. */
    fun formatShort(paise: Long): String {
        val sign = if (paise < 0) MINUS else ""
        val abs = Math.abs(paise)
        if (abs < LAKH_PAISE) return formatList(paise)
        // Tenths of a lakh, rounded half up. If that reaches 100 lakh, show crore instead.
        val tenthsOfLakh = (abs * 10 + LAKH_PAISE / 2) / LAKH_PAISE
        if (tenthsOfLakh < 1000) return sign + SYMBOL + tenths(tenthsOfLakh) + "L"
        val tenthsOfCrore = (abs * 10 + CRORE_PAISE / 2) / CRORE_PAISE
        return sign + SYMBOL + tenths(tenthsOfCrore) + "Cr"
    }

    /**
     * Reads typed text as paise. Accepts "1,23,456.5", "₹ 500" and ".5".
     * Returns null for anything else: negatives, more than two decimals, text, or above [MAX_PAISE].
     */
    /**
     * Adds Indian thousands commas to an amount while it is typed (D-32): "108942.5" shows as "1,08,942.5".
     * Only the rupee part is grouped; what was typed after the point is left as it is.
     * Returns the shown text and, for each typed character, where it sits in the shown text.
     */
    fun groupTyped(raw: String): Pair<String, IntArray> {
        val point = raw.indexOf('.').let { if (it < 0) raw.length else it }
        val whole = raw.substring(0, point)
        val out = StringBuilder()
        val at = IntArray(raw.length + 1)
        for (i in whole.indices) {
            val left = whole.length - i
            if (i > 0 && (left == 3 || (left > 3 && (left - 3) % 2 == 0))) out.append(',')
            at[i] = out.length
            out.append(whole[i])
        }
        for (i in point until raw.length) {
            at[i] = out.length
            out.append(raw[i])
        }
        at[raw.length] = out.length
        return out.toString() to at
    }

    fun parse(input: String): Long? {
        val cleaned = input.replace(SYMBOL, "").replace(",", "").replace(" ", "").trim()
        if (cleaned.isEmpty() || !cleaned.all { it.isDigit() || it == '.' }) return null
        val parts = cleaned.split('.')
        if (parts.size > 2) return null
        val rupeeText = parts[0].ifEmpty { "0" }
        val paiseText = if (parts.size == 2) parts[1] else ""
        if (paiseText.length > 2 || (parts.size == 2 && paiseText.isEmpty() && parts[0].isEmpty())) return null
        if (rupeeText.length > 10) return null
        val rupees = rupeeText.toLongOrNull() ?: return null
        val paise = paiseText.padEnd(2, '0').toLong()
        val total = rupees * 100 + paise
        return if (total > MAX_PAISE) null else total
    }

    private fun format(paise: Long, alwaysShowPaise: Boolean): String {
        val sign = if (paise < 0) MINUS else ""
        val abs = Math.abs(paise)
        val rupees = abs / 100
        val rest = abs % 100
        val decimals = if (alwaysShowPaise || rest != 0L) "." + rest.toString().padStart(2, '0') else ""
        return sign + SYMBOL + groupIndian(rupees) + decimals
    }

    /** How TalkBack reads an amount (spec 9.6): 25050 -> "250 rupees 50 paise", with "minus" for money out. */
    fun spoken(paise: Long): String {
        val abs = Math.abs(paise)
        val rupees = abs / 100
        val rest = abs % 100
        val parts = mutableListOf<String>()
        if (rupees > 0 || rest == 0L) parts += groupIndian(rupees) + if (rupees == 1L) " rupee" else " rupees"
        if (rest > 0) parts += "$rest " + if (rest == 1L) "paisa" else "paise"
        return (if (paise < 0) "minus " else "") + parts.joinToString(" ")
    }

    /** 1234567 -> "12,34,567": the last three digits, then groups of two. Also used for counts. */
    fun groupIndian(rupees: Long): String {
        val digits = rupees.toString()
        if (digits.length <= 3) return digits
        val last3 = digits.takeLast(3)
        val head = digits.dropLast(3)
        val groups = head.reversed().chunked(2).map { it.reversed() }.reversed()
        return groups.joinToString(",") + "," + last3
    }

    private fun tenths(value: Long): String =
        if (value % 10 == 0L) (value / 10).toString() else "${value / 10}.${value % 10}"
}
