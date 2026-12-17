package com.darsh.expensetracker.feature.transactions.domain

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/**
 * A statement file read into a table (spec 16.1): the row of column names and the rows under it, all as text.
 * Numbers are kept exactly as written, so amounts never pass through a decimal number.
 */
data class StatementTable(val header: List<String>, val rows: List<List<String>>) {
    fun cell(row: List<String>, column: Int?): String = column?.let { row.getOrNull(it) }?.trim().orEmpty()
}

/** What came of reading a file. */
sealed interface StatementRead {
    data class Read(val table: StatementTable) : StatementRead
    /** A PDF: the user downloads the Excel or CSV statement instead. */
    data class Unsupported(val kind: String) : StatementRead
    data object Unreadable : StatementRead
    /** A password-protected Excel file, such as SBI's (spec 16.3): ask for the password. */
    data object Locked : StatementRead
    data object WrongPassword : StatementRead
}

/** Reads CSV, Excel (.xlsx) and JSON files (spec 16.1). Plain Kotlin and java.*, so it is checked without a phone. */
object StatementFile {
    /** How far down a bank's account details can go before the row of column names. */
    const val HEADER_SEARCH = 40

    /** Reads a file; [password] opens a locked Excel file (never kept). */
    fun read(bytes: ByteArray, password: String? = null): StatementRead {
        if (bytes.size >= 4 && String(bytes, 0, 4, Charsets.ISO_8859_1) == "%PDF") return StatementRead.Unsupported("a PDF")
        if (StatementOffice.isCompound(bytes)) {
            val cfb = runCatching { StatementOffice.Cfb(bytes) }.getOrNull() ?: return StatementRead.Unreadable
            val grid = if (StatementOffice.isLocked(cfb)) {
                if (password == null) return StatementRead.Locked
                val opened = try { StatementOffice.unlock(cfb, password) } catch (_: StatementOffice.WrongPassword) { return StatementRead.WrongPassword } catch (_: Exception) { return StatementRead.Unreadable }
                runCatching { xlsx(opened) }.getOrNull()
            } else {
                (cfb.stream("Workbook") ?: cfb.stream("Book"))?.let { wb -> runCatching { StatementOffice.xls(wb) }.getOrNull() }
            }
            return grid?.let(::table)?.let { StatementRead.Read(it) } ?: StatementRead.Unreadable
        }
        val grid: List<List<String>>? = runCatching {
            if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) xlsx(bytes)
            else {
                val text = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
                val start = text.trimStart().firstOrNull()
                when (start) {
                    '[', '{' -> json(text)
                    // "Excel" files that are really a web page table.
                    '<' -> StatementOffice.html(text)
                    else -> csv(text)
                }
            }
        }.getOrNull()
        val table = grid?.let(::table) ?: return StatementRead.Unreadable
        return StatementRead.Read(table)
    }

    /** Finds the row of column names in the first [HEADER_SEARCH] rows and keeps the rows under it. */
    fun table(grid: List<List<String>>): StatementTable? {
        val at = grid.take(HEADER_SEARCH).indexOfFirst { row ->
            val keys = row.map(StatementColumns::key)
            keys.any { it in StatementColumns.DATE_NAMES || it.contains("date") } &&
                keys.any { StatementColumns.isAmountName(it) }
        }
        if (at < 0) return null
        val header = grid[at].map { it.trim() }
        val rows = grid.drop(at + 1).filter { r -> r.any { it.isNotBlank() } }
        return StatementTable(header, rows)
    }

    // ---- CSV ----

    /** Comma, semicolon or tab separated, with "quoted" cells that can hold the separator, quotes ("") and new lines. */
    fun csv(text: String): List<List<String>> {
        val firstLines = text.lineSequence().take(HEADER_SEARCH).joinToString("\n")
        val sep = listOf(',', ';', '\t').maxBy { c -> firstLines.count { it == c } }
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                c == '"' && (quoted || cell.isBlank()) -> { if (!quoted) cell.clear(); quoted = !quoted }
                quoted -> cell.append(c)
                c == sep -> { row += cell.toString(); cell.clear() }
                c == '\r' -> {}
                c == '\n' -> { row += cell.toString(); cell.clear(); rows += row; row = mutableListOf() }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row += cell.toString(); rows += row }
        return rows
    }

    // ---- JSON ----

    /** A list of objects, or an object holding one: each key is a column, in the order first seen. */
    fun json(text: String): List<List<String>>? {
        val value = Json.parse(text)
        val list = when (value) {
            is List<*> -> value
            is Map<*, *> -> value.values.firstOrNull { it is List<*> && it.any { x -> x is Map<*, *> } } as? List<*>
            else -> null
        } ?: return null
        val objects = list.filterIsInstance<Map<*, *>>()
        if (objects.isEmpty()) return null
        val keys = LinkedHashSet<String>()
        objects.forEach { o -> o.keys.forEach { keys += it.toString() } }
        val header = keys.toList()
        return listOf(header) + objects.map { o -> header.map { k -> Json.text(o[k]) } }
    }

    // ---- Excel (.xlsx) ----

    /** The first sheet of an .xlsx: a zip of XML files. Shared text lives in sharedStrings.xml. */
    fun xlsx(bytes: ByteArray): List<List<String>> {
        var shared: String? = null
        var sheet: String? = null
        var firstSheetName: String? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                val name = e.name
                when {
                    name == "xl/sharedStrings.xml" -> shared = zip.readBytes().toString(Charsets.UTF_8)
                    name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
                        // sheet1.xml is the first sheet; keep the lowest number.
                        if (firstSheetName == null || sheetNumber(name) < sheetNumber(firstSheetName!!)) {
                            firstSheetName = name
                            sheet = zip.readBytes().toString(Charsets.UTF_8)
                        }
                    }
                }
            }
        }
        val strings = shared?.let(::sharedStrings).orEmpty()
        return sheetRows(sheet ?: error("No sheet"), strings)
    }

    private fun sheetNumber(name: String) = name.filter { it.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE

    private val SI = Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL)
    private val T = Regex("<t(?:\\s[^>]*)?>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
    private val ROW = Regex("<row\\b[^>]*?(?:/>|>(.*?)</row>)", RegexOption.DOT_MATCHES_ALL)
    private val C = Regex("<c\\b([^>]*?)(?:/>|>(.*?)</c>)", RegexOption.DOT_MATCHES_ALL)
    private val ATTR_R = Regex("\\br=\"([A-Z]+)\\d+\"")
    private val ATTR_T = Regex("\\bt=\"([a-zA-Z]+)\"")
    private val V = Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)

    private fun sharedStrings(xml: String): List<String> =
        SI.findAll(xml).map { si -> T.findAll(si.groupValues[1]).joinToString("") { unescape(it.groupValues[1]) } }.toList()

    private fun sheetRows(xml: String, strings: List<String>): List<List<String>> =
        ROW.findAll(xml).map { r ->
            val cells = sortedMapOf<Int, String>()
            var next = 0
            C.findAll(r.groupValues[1]).forEach { c ->
                val attrs = c.groupValues[1]
                val body = c.groupValues[2]
                val col = ATTR_R.find(attrs)?.groupValues?.get(1)?.let(::columnIndex) ?: next
                next = col + 1
                val type = ATTR_T.find(attrs)?.groupValues?.get(1)
                val v = V.find(body)?.groupValues?.get(1)?.let(::unescape)
                cells[col] = when (type) {
                    "s" -> v?.toIntOrNull()?.let { strings.getOrNull(it) }.orEmpty()
                    "inlineStr" -> T.findAll(body).joinToString("") { unescape(it.groupValues[1]) }
                    else -> v.orEmpty()
                }
            }
            val width = (cells.keys.maxOrNull() ?: -1) + 1
            List(width) { cells[it].orEmpty() }
        }.toList()

    /** "A" is 0, "Z" is 25, "AA" is 26. */
    fun columnIndex(letters: String): Int = letters.fold(0) { acc, ch -> acc * 26 + (ch - 'A' + 1) } - 1

    private fun unescape(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        .replace("&apos;", "'").replace("&amp;", "&")
}

/**
 * A small JSON reader and writer. Numbers stay as the text written in the file ([Num]),
 * so "3054.95" is never turned into a decimal number on the way to paise.
 */
object Json {
    data class Num(val text: String)

    fun parse(text: String): Any? = Reader(text).run { val v = value(); space(); require(at == s.length) { "Extra text" }; v }

    /** A cell's text: strings as they are, numbers as written, true/false, null as empty. */
    fun text(v: Any?): String = when (v) {
        null -> ""
        is Num -> v.text
        is String -> v
        is Boolean -> v.toString()
        else -> ""
    }

    fun write(v: Any?): String = when (v) {
        null -> "null"
        is Num -> v.text
        is Number, is Boolean -> v.toString()
        is String -> quote(v)
        is Map<*, *> -> v.entries.joinToString(",", "{", "}") { quote(it.key.toString()) + ":" + write(it.value) }
        is Iterable<*> -> v.joinToString(",", "[", "]") { write(it) }
        else -> quote(v.toString())
    }

    private fun quote(s: String) = buildString {
        append('"')
        s.forEach { c ->
            when (c) {
                '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); '\r' -> append("\\r"); '\t' -> append("\\t")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
        }
        append('"')
    }

    private class Reader(val s: String) {
        var at = 0
        fun space() { while (at < s.length && s[at].isWhitespace()) at++ }
        fun value(): Any? {
            space()
            require(at < s.length) { "End of text" }
            return when (val c = s[at]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> word("true", true)
                'f' -> word("false", false)
                'n' -> word("null", null)
                else -> if (c == '-' || c.isDigit()) num() else error("Unexpected $c")
            }
        }
        fun word(w: String, v: Any?): Any? { require(s.startsWith(w, at)); at += w.length; return v }
        fun num(): Num {
            val start = at
            while (at < s.length && (s[at].isDigit() || s[at] in "+-.eE")) at++
            return Num(s.substring(start, at))
        }
        fun str(): String {
            at++
            val b = StringBuilder()
            while (true) {
                require(at < s.length) { "Open string" }
                val c = s[at++]
                when (c) {
                    '"' -> return b.toString()
                    '\\' -> {
                        when (val e = s[at++]) {
                            'n' -> b.append('\n'); 't' -> b.append('\t'); 'r' -> b.append('\r'); 'b' -> b.append('\b'); 'f' -> b.append('\u000C')
                            'u' -> { b.append(s.substring(at, at + 4).toInt(16).toChar()); at += 4 }
                            else -> b.append(e)
                        }
                    }
                    else -> b.append(c)
                }
            }
        }
        fun arr(): List<Any?> {
            at++
            val out = mutableListOf<Any?>()
            space()
            if (s[at] == ']') { at++; return out }
            while (true) {
                out += value(); space()
                when (s[at++]) { ',' -> continue; ']' -> return out; else -> error("Bad list") }
            }
        }
        fun obj(): Map<String, Any?> {
            at++
            val out = LinkedHashMap<String, Any?>()
            space()
            if (s[at] == '}') { at++; return out }
            while (true) {
                space(); val k = str(); space()
                require(s[at++] == ':')
                out[k] = value(); space()
                when (s[at++]) { ',' -> continue; '}' -> return out; else -> error("Bad object") }
            }
        }
    }
}
