package com.darsh.expensetracker.feature.reports.domain

/** One entry as a CSV row, with names instead of ids (spec 5.9). */
data class CsvRow(
    val date: String,
    val type: String,
    val amountPaise: Long,
    val mySharePaise: Long,
    val account: String,
    val toAccount: String,
    val category: String,
    val subcategory: String,
    val tags: List<String>,
    val people: List<String>,
    val note: String,
)

/** Builds the entries CSV (spec 5.9): UTF-8, comma separated, quoted where needed, amounts as plain numbers. */
object CsvExport {
    val HEADER = listOf("Date", "Type", "Amount", "Your share", "Account", "To account", "Category", "Subcategory", "Tags", "Person", "Note")

    /** 123450 paise -> "1234.50": no ₹ sign or commas, so spreadsheets read it as a number. */
    fun amount(paise: Long): String {
        val sign = if (paise < 0) "-" else ""
        val abs = Math.abs(paise)
        return sign + (abs / 100) + "." + (abs % 100).toString().padStart(2, '0')
    }

    /** Quotes a field when it holds a comma, quote or new line, doubling any quotes inside. */
    fun field(text: String): String =
        if (text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + text.replace("\"", "\"\"") + "\"" else text

    fun line(fields: List<String>): String = fields.joinToString(",") { field(it) }

    /** The whole file, header first, rows oldest first. Lines end with CRLF, which every spreadsheet reads. */
    fun build(rows: List<CsvRow>): String = buildString {
        append(line(HEADER)).append("\r\n")
        rows.sortedBy { it.date }.forEach { r ->
            append(
                line(
                    listOf(
                        r.date, r.type.lowercase().replaceFirstChar { it.uppercase() }, amount(r.amountPaise), amount(r.mySharePaise),
                        r.account, r.toAccount, r.category, r.subcategory, r.tags.joinToString(" "), r.people.joinToString(", "), r.note,
                    ),
                ),
            ).append("\r\n")
        }
    }

    /** "expenses_2026-12.csv", "expenses_2026.csv", "expenses_2026-11-30_to_2026-12-06.csv". */
    fun fileName(prefix: String, period: Period, extension: String): String {
        val part = when (period.kind) {
            PeriodKind.MONTH -> period.start.toString().substring(0, 7)
            PeriodKind.YEAR -> period.start.year.toString()
            else -> "${period.start}_to_${period.end}"
        }
        return "${prefix}_$part.$extension"
    }
}
