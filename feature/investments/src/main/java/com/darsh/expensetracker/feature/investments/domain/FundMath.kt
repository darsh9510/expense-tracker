package com.darsh.expensetracker.feature.investments.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * Units and NAV have four decimals, so they are stored multiplied by 10,000 (docs/DATABASE.md section 1).
 * Money is paise. All maths here is whole numbers, rounded half up only at the end.
 */
object FundMath {
    private val MILLION = BigInteger.valueOf(1_000_000)

    /** Units bought for [amountPaise] at [navX10000], rounded to 4 decimals. ₹3,000 at ₹45.6789 buys 65.6758 units. */
    fun units(amountPaise: Long, navX10000: Long): Long {
        require(navX10000 > 0)
        return BigDecimal(BigInteger.valueOf(amountPaise).multiply(MILLION))
            .divide(BigDecimal.valueOf(navX10000), 0, RoundingMode.HALF_UP).toLong()
    }

    /** What [unitsX10000] units are worth at [navX10000], in paise. */
    fun value(unitsX10000: Long, navX10000: Long): Long =
        BigDecimal(BigInteger.valueOf(unitsX10000).multiply(BigInteger.valueOf(navX10000)))
            .divide(BigDecimal(MILLION), 0, RoundingMode.HALF_UP).toLong()

    /** Gain as a percent with one decimal, in tenths (125 = 12.5%). Null when nothing was invested. */
    fun gainTenths(investedPaise: Long, valuePaise: Long): Long? {
        if (investedPaise <= 0) return null
        return BigDecimal.valueOf((valuePaise - investedPaise) * 1000)
            .divide(BigDecimal.valueOf(investedPaise), 0, RoundingMode.HALF_UP).toLong()
    }

    /** "12.5%" or "−3.0%". */
    fun percentText(tenths: Long?): String {
        if (tenths == null) return "–"
        val sign = if (tenths < 0) "−" else if (tenths > 0) "+" else ""
        val a = kotlin.math.abs(tenths)
        return sign + (a / 10) + "." + (a % 10) + "%"
    }

    /** "65.6758" from 656758. */
    fun fourDecimals(x10000: Long): String {
        val a = kotlin.math.abs(x10000)
        return (if (x10000 < 0) "-" else "") + (a / 10_000) + "." + (a % 10_000).toString().padStart(4, '0')
    }

    /** Reads typed units or NAV ("65.6758", "45.5") as × 10,000. Null for anything else, or more than 4 decimals. */
    fun parseFourDecimals(text: String): Long? {
        val t = text.trim().replace(",", "")
        if (t.isEmpty() || !t.all { it.isDigit() || it == '.' } || t.count { it == '.' } > 1) return null
        val parts = t.split('.')
        val whole = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return null
        val frac = parts.getOrNull(1).orEmpty()
        if (frac.length > 4 || whole > 100_000_000_000L) return null
        return whole * 10_000 + frac.padEnd(4, '0').ifEmpty { "0" }.toLong()
    }
}
