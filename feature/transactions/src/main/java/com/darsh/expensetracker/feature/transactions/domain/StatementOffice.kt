package com.darsh.expensetracker.feature.transactions.domain

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Old Office files for statement upload (spec 16.3): the compound file box that old Excel (.xls) and
 * password-protected .xlsx files come in, the old Excel sheet format (BIFF8), and opening a locked .xlsx.
 * Plain Kotlin and java.*, no library (D-13).
 */
object StatementOffice {
    // ---- Compound file (CFB) ----

    /** The streams in a compound file, by name. */
    class Cfb(private val b: ByteArray) {
        private val buf = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        private val sectorSize = 1 shl buf.getShort(0x1E).toInt()
        private val miniSize = 1 shl buf.getShort(0x20).toInt()
        private val cutoff = buf.getInt(0x38)
        private val fat: IntArray
        private val miniFat: IntArray
        private val entries: List<Entry>
        private val miniStream: ByteArray

        private data class Entry(val name: String, val type: Int, val start: Int, val size: Long)

        init {
            require(b.size >= 512 && buf.getLong(0) == SIGNATURE) { "Not a compound file" }
            // Where the FAT lives: 109 places in the header, then a chain of DIFAT sectors.
            val fatSectors = mutableListOf<Int>()
            val numFat = buf.getInt(0x2C)
            for (i in 0 until 109) { val s = buf.getInt(0x4C + i * 4); if (s >= 0 && fatSectors.size < numFat) fatSectors += s }
            var difat = buf.getInt(0x44)
            var guard = 0
            while (difat >= 0 && fatSectors.size < numFat && guard++ < 10_000) {
                val per = sectorSize / 4 - 1
                for (i in 0 until per) { val s = buf.getInt(offset(difat) + i * 4); if (s >= 0 && fatSectors.size < numFat) fatSectors += s }
                difat = buf.getInt(offset(difat) + per * 4)
            }
            fat = IntArray(fatSectors.size * sectorSize / 4).also { f ->
                fatSectors.forEachIndexed { i, s -> for (j in 0 until sectorSize / 4) f[i * sectorSize / 4 + j] = readInt(offset(s) + j * 4) }
            }
            val dir = chain(buf.getInt(0x30), Long.MAX_VALUE)
            val dirBuf = ByteBuffer.wrap(dir).order(ByteOrder.LITTLE_ENDIAN)
            entries = (0 until dir.size / 128).map { i ->
                val o = i * 128
                val nameLen = (dirBuf.getShort(o + 0x40).toInt() and 0xFFFF).coerceIn(0, 64)
                val name = String(dir, o, (nameLen - 2).coerceAtLeast(0), Charsets.UTF_16LE)
                Entry(name, dir[o + 0x42].toInt(), dirBuf.getInt(o + 0x74), dirBuf.getInt(o + 0x78).toLong() and 0xFFFFFFFFL)
            }
            val numMini = buf.getInt(0x40)
            miniFat = if (numMini > 0) chain(buf.getInt(0x3C), Long.MAX_VALUE).let { m ->
                val mb = ByteBuffer.wrap(m).order(ByteOrder.LITTLE_ENDIAN)
                IntArray(m.size / 4) { mb.getInt(it * 4) }
            } else IntArray(0)
            val root = entries.first { it.type == 5 }
            miniStream = if (root.start >= 0) chain(root.start, root.size) else ByteArray(0)
        }

        private fun readInt(at: Int) = if (at + 4 <= b.size) buf.getInt(at) else -1
        private fun offset(sector: Int) = (sector + 1) * sectorSize

        private fun chain(start: Int, size: Long): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            var s = start
            var guard = 0
            while (s >= 0 && out.size() < size && guard++ < 1_000_000) {
                val o = offset(s)
                if (o >= b.size) break
                out.write(b, o, minOf(sectorSize, b.size - o))
                s = fat.getOrElse(s) { -2 }
            }
            val all = out.toByteArray()
            return if (size < all.size) all.copyOf(size.toInt()) else all
        }

        private fun miniChain(start: Int, size: Long): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            var s = start
            var guard = 0
            while (s >= 0 && out.size() < size && guard++ < 1_000_000) {
                val o = s * miniSize
                if (o >= miniStream.size) break
                out.write(miniStream, o, minOf(miniSize, miniStream.size - o))
                s = miniFat.getOrElse(s) { -2 }
            }
            return out.toByteArray().copyOf(size.toInt())
        }

        /** A stream's bytes, or null. Names are compared ignoring case. */
        fun stream(name: String): ByteArray? {
            val e = entries.firstOrNull { it.type == 2 && it.name.equals(name, ignoreCase = true) } ?: return null
            return if (e.size < cutoff) miniChain(e.start, e.size) else chain(e.start, e.size)
        }
    }

    private const val SIGNATURE = -0x1ee54e5e1fee3030L // D0 CF 11 E0 A1 B1 1A E1, little endian

    fun isCompound(bytes: ByteArray) = bytes.size >= 8 && ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getLong(0) == SIGNATURE

    // ---- Old Excel (BIFF8) ----

    /** The first sheet of an old .xls as rows of text. Numbers come as plain text ("3054.95", "46363.0"). */
    fun xls(workbook: ByteArray): List<List<String>> {
        val bb = ByteBuffer.wrap(workbook).order(ByteOrder.LITTLE_ENDIAN)
        // Records: type, length, data. Gather them so SST can follow its CONTINUE records.
        data class Rec(val type: Int, val start: Int, val len: Int)
        val recs = mutableListOf<Rec>()
        var at = 0
        while (at + 4 <= workbook.size) {
            val type = bb.getShort(at).toInt() and 0xFFFF
            val len = bb.getShort(at + 2).toInt() and 0xFFFF
            if (at + 4 + len > workbook.size) break
            recs += Rec(type, at + 4, len)
            at += 4 + len
        }
        var sst: List<String> = emptyList()
        val cells = sortedMapOf<Int, java.util.TreeMap<Int, String>>()
        fun put(r: Int, c: Int, v: String) { cells.getOrPut(r) { java.util.TreeMap() }[c] = v }
        var bofs = 0
        var pendingString: Pair<Int, Int>? = null
        var i = 0
        while (i < recs.size) {
            val rec = recs[i]
            val o = rec.start
            when (rec.type) {
                0x0809 -> { bofs++; if (bofs > 2) break }
                0x00FC -> {
                    val parts = mutableListOf(rec.start + 8 to rec.len - 8)
                    var j = i + 1
                    while (j < recs.size && recs[j].type == 0x003C) { parts += recs[j].start to recs[j].len; j++ }
                    sst = readSst(workbook, parts, bb.getInt(rec.start + 4))
                }
                else -> if (bofs == 2) when (rec.type) {
                    0x00FD -> put(u16(bb, o), u16(bb, o + 2), sst.getOrElse(bb.getInt(o + 6)) { "" })
                    0x0203 -> put(u16(bb, o), u16(bb, o + 2), num(bb.getDouble(o + 6)))
                    0x027E -> put(u16(bb, o), u16(bb, o + 2), num(rk(bb.getInt(o + 6))))
                    0x00BD -> {
                        val row = u16(bb, o); val first = u16(bb, o + 2)
                        val n = (rec.len - 6) / 6
                        for (k in 0 until n) put(row, first + k, num(rk(bb.getInt(o + 4 + k * 6 + 2))))
                    }
                    0x0204 -> put(u16(bb, o), u16(bb, o + 2), xlString(workbook, o + 6, wideLength = true))
                    0x0006 -> {
                        val row = u16(bb, o); val col = u16(bb, o + 2)
                        if ((bb.getShort(o + 12).toInt() and 0xFFFF) == 0xFFFF) {
                            when (workbook[o + 6].toInt()) {
                                0 -> pendingString = row to col
                                1 -> put(row, col, if (workbook[o + 8].toInt() != 0) "TRUE" else "FALSE")
                            }
                        } else put(row, col, num(bb.getDouble(o + 6)))
                    }
                    0x0207 -> pendingString?.let { (r, c) -> put(r, c, xlString(workbook, o, wideLength = true)); pendingString = null }
                    0x000A -> break
                }
            }
            i++
        }
        val last = cells.keys.maxOrNull() ?: return emptyList()
        return (0..last).map { r ->
            val row = cells[r] ?: return@map emptyList()
            val width = (row.keys.maxOrNull() ?: -1) + 1
            List(width) { row[it].orEmpty() }
        }
    }

    private fun u16(bb: ByteBuffer, at: Int) = bb.getShort(at).toInt() and 0xFFFF

    private fun rk(v: Int): Double {
        val d = if (v and 2 != 0) (v shr 2).toDouble() else java.lang.Double.longBitsToDouble((v.toLong() and 0xFFFFFFFCL) shl 32)
        return if (v and 1 != 0) d / 100 else d
    }

    /** 180.0 -> "180", 3054.95 -> "3054.95": shortest text that reads back the same number. */
    private fun num(d: Double): String = if (d == Math.floor(d) && kotlin.math.abs(d) < 1e15) d.toLong().toString() else d.toString()

    /** An XLUnicodeString (LABEL, STRING): length, a flags byte, then 1- or 2-byte characters. */
    private fun xlString(b: ByteArray, at: Int, wideLength: Boolean): String {
        val len = if (wideLength) (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) else b[at].toInt() and 0xFF
        val p = at + if (wideLength) 2 else 1
        val wide = b[p].toInt() and 1 != 0
        return if (wide) String(b, p + 1, minOf(len * 2, b.size - p - 1), Charsets.UTF_16LE) else String(b, p + 1, minOf(len, b.size - p - 1), Charsets.ISO_8859_1)
    }

    /** The shared strings table, which can run on over CONTINUE records; each run of characters restarts with a flags byte. */
    private fun readSst(b: ByteArray, parts: List<Pair<Int, Int>>, unique: Int): List<String> {
        var part = 0
        var pos = parts[0].first
        var end = parts[0].first + parts[0].second
        fun next(): Boolean { part++; if (part >= parts.size) return false; pos = parts[part].first; end = pos + parts[part].second; return true }
        fun byte(): Int { if (pos >= end && !next()) throw IndexOutOfBoundsException(); return b[pos++].toInt() and 0xFF }
        fun u16() = byte() or (byte() shl 8)
        fun i32() = u16() or (u16() shl 16)
        fun skip(n: Int) { var left = n; while (left > 0) { if (pos >= end && !next()) return; val k = minOf(left, end - pos); pos += k; left -= k } }
        val out = ArrayList<String>(unique.coerceIn(0, 1_000_000))
        try {
            repeat(unique) {
                val cch = u16()
                val flags = byte()
                var wide = flags and 1 != 0
                val runs = if (flags and 8 != 0) u16() else 0
                val ext = if (flags and 4 != 0) i32() else 0
                val sb = StringBuilder(cch)
                var left = cch
                while (left > 0) {
                    if (pos >= end) { if (!next()) break; wide = byte() and 1 != 0 }
                    if (wide) {
                        val n = minOf(left, (end - pos) / 2)
                        sb.append(String(b, pos, n * 2, Charsets.UTF_16LE)); pos += n * 2; left -= n
                        if (n == 0) { pos = end }
                    } else {
                        val n = minOf(left, end - pos)
                        sb.append(String(b, pos, n, Charsets.ISO_8859_1)); pos += n; left -= n
                    }
                }
                skip(runs * 4 + ext)
                out += sb.toString()
            }
        } catch (_: IndexOutOfBoundsException) { }
        return out
    }

    // ---- Web-page "Excel" ----

    private val TR = Regex("<tr\\b[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TD = Regex("<t[dh]\\b[^>]*>(.*?)</t[dh]>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TAG = Regex("<[^>]+>")

    /** The rows of the tables in a web page ("xls" files that are really HTML). */
    fun html(text: String): List<List<String>> = TR.findAll(text).map { tr ->
        TD.findAll(tr.groupValues[1]).map { td ->
            TAG.replace(td.groupValues[1], " ").replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
                .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace(Regex("\\s+"), " ").trim()
        }.toList()
    }.toList()

    // ---- Locked .xlsx ----

    class WrongPassword : Exception("That password didn't open the file.")

    /** Whether a compound file is a locked Office file (it holds EncryptionInfo and EncryptedPackage). */
    fun isLocked(cfb: Cfb) = cfb.stream("EncryptionInfo") != null && cfb.stream("EncryptedPackage") != null

    /** Opens a locked .xlsx with [password]: Agile (Office 2010 and later) or Standard (Office 2007) encryption. */
    fun unlock(cfb: Cfb, password: String): ByteArray {
        val info = cfb.stream("EncryptionInfo") ?: error("Not locked")
        val pkg = cfb.stream("EncryptedPackage") ?: error("Not locked")
        val ib = ByteBuffer.wrap(info).order(ByteOrder.LITTLE_ENDIAN)
        val major = ib.getShort(0).toInt(); val minor = ib.getShort(2).toInt()
        return when {
            major == 4 && minor == 4 -> agile(String(info, 8, info.size - 8, Charsets.UTF_8), pkg, password)
            (major == 3 || major == 4) && minor == 2 -> standard(info, pkg, password)
            else -> error("Unknown lock")
        }
    }

    private fun attr(xml: String, element: String, name: String): String? =
        Regex("<(?:\\w+:)?$element\\b[^>]*?\\s$name=\"([^\"]*)\"", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)

    private fun hashOf(alg: String): MessageDigest = MessageDigest.getInstance(
        when (alg.uppercase()) { "SHA1", "SHA-1" -> "SHA-1"; "SHA256" -> "SHA-256"; "SHA384" -> "SHA-384"; else -> "SHA-512" },
    )

    private fun le32(i: Int) = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(i).array()

    private fun fit(b: ByteArray, n: Int, pad: Byte) = if (b.size >= n) b.copyOf(n) else b + ByteArray(n - b.size) { pad }

    private fun aesCbc(key: ByteArray, iv: ByteArray, data: ByteArray): ByteArray =
        Cipher.getInstance("AES/CBC/NoPadding").run { init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv)); doFinal(data) }

    private fun agile(xml: String, pkg: ByteArray, password: String): ByteArray {
        val d64 = Base64.getDecoder()
        val kdSalt = d64.decode(attr(xml, "keyData", "saltValue")!!)
        val kdHash = attr(xml, "keyData", "hashAlgorithm") ?: "SHA512"
        val kdBlock = attr(xml, "keyData", "blockSize")?.toInt() ?: 16
        val ek = "encryptedKey"
        val spin = attr(xml, ek, "spinCount")!!.toInt()
        val salt = d64.decode(attr(xml, ek, "saltValue")!!)
        val hashAlg = attr(xml, ek, "hashAlgorithm") ?: "SHA512"
        val keyBytes = (attr(xml, ek, "keyBits")?.toInt() ?: 256) / 8
        val hashSize = attr(xml, ek, "hashSize")?.toInt() ?: 64
        val verIn = d64.decode(attr(xml, ek, "encryptedVerifierHashInput")!!)
        val verHash = d64.decode(attr(xml, ek, "encryptedVerifierHashValue")!!)
        val keyValue = d64.decode(attr(xml, ek, "encryptedKeyValue")!!)
        val md = hashOf(hashAlg)
        var h = md.digest(salt + password.toByteArray(Charsets.UTF_16LE))
        for (i in 0 until spin) h = md.digest(le32(i) + h)
        fun keyFor(block: ByteArray) = fit(md.digest(h + block), keyBytes, 0x36)
        val input = aesCbc(keyFor(BLOCK_VERIFIER_INPUT), salt, verIn).copyOf(salt.size)
        val expected = aesCbc(keyFor(BLOCK_VERIFIER_HASH), salt, verHash).copyOf(hashSize)
        if (!md.digest(input).copyOf(hashSize).contentEquals(expected)) throw WrongPassword()
        val key = aesCbc(keyFor(BLOCK_KEY), salt, keyValue).copyOf(keyBytes)
        val size = ByteBuffer.wrap(pkg).order(ByteOrder.LITTLE_ENDIAN).getLong(0)
        val out = java.io.ByteArrayOutputStream()
        val kdMd = hashOf(kdHash)
        var seg = 0
        var at = 8
        while (at < pkg.size) {
            val n = minOf(4096, pkg.size - at)
            val chunk = pkg.copyOfRange(at, at + n - n % 16)
            val iv = fit(kdMd.digest(kdSalt + le32(seg)), kdBlock, 0x36)
            out.write(aesCbc(key, iv, chunk))
            at += n; seg++
        }
        return out.toByteArray().copyOf(size.toInt())
    }

    private fun standard(info: ByteArray, pkg: ByteArray, password: String): ByteArray {
        val ib = ByteBuffer.wrap(info).order(ByteOrder.LITTLE_ENDIAN)
        val headerSize = ib.getInt(8)
        val keyBits = ib.getInt(12 + 16)
        val v = 12 + headerSize
        val saltSize = ib.getInt(v)
        val salt = info.copyOfRange(v + 4, v + 4 + saltSize)
        val encVerifier = info.copyOfRange(v + 4 + saltSize, v + 20 + saltSize)
        val encVerifierHash = info.copyOfRange(v + 24 + saltSize, v + 56 + saltSize)
        val sha1 = MessageDigest.getInstance("SHA-1")
        var h = sha1.digest(salt + password.toByteArray(Charsets.UTF_16LE))
        for (i in 0 until 50_000) h = sha1.digest(le32(i) + h)
        val hf = sha1.digest(h + le32(0))
        val x1 = sha1.digest(ByteArray(64) { (0x36 xor (hf.getOrElse(it) { 0 }.toInt())).toByte() })
        val x2 = sha1.digest(ByteArray(64) { (0x5C xor (hf.getOrElse(it) { 0 }.toInt())).toByte() })
        val key = (x1 + x2).copyOf(keyBits / 8)
        val ecb = Cipher.getInstance("AES/ECB/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES")) }
        val verifier = ecb.doFinal(encVerifier)
        val verifierHash = ecb.doFinal(encVerifierHash).copyOf(20)
        if (!sha1.digest(verifier).contentEquals(verifierHash)) throw WrongPassword()
        val size = ByteBuffer.wrap(pkg).order(ByteOrder.LITTLE_ENDIAN).getLong(0)
        val body = pkg.copyOfRange(8, 8 + (pkg.size - 8) / 16 * 16)
        return ecb.doFinal(body).copyOf(size.toInt())
    }

    private val BLOCK_VERIFIER_INPUT = byteArrayOf(0xfe.toByte(), 0xa7.toByte(), 0xd2.toByte(), 0x76, 0x3b, 0x4b, 0x9e.toByte(), 0x79)
    private val BLOCK_VERIFIER_HASH = byteArrayOf(0xd7.toByte(), 0xaa.toByte(), 0x0f, 0x6d, 0x30, 0x61, 0x34, 0x4e)
    private val BLOCK_KEY = byteArrayOf(0x14, 0x6e, 0x0b, 0xe7.toByte(), 0xab.toByte(), 0xac.toByte(), 0xd0.toByte(), 0xd6.toByte())
}
