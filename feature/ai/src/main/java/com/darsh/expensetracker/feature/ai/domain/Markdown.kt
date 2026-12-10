package com.darsh.expensetracker.feature.ai.domain

/**
 * The little Markdown the AI writes (spec 8.4): headings, bullet and numbered lists, and **bold**.
 * The app draws it itself, with no library (D-13).
 */
sealed interface MdBlock {
    data class Heading(val text: String, val level: Int) : MdBlock
    data class Bullet(val text: String, val marker: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

/** A piece of a line: plain or bold. */
data class MdSpan(val text: String, val bold: Boolean)

object Markdown {
    private val NUMBERED = Regex("^(\\d+)[.)]\\s+(.*)$")

    fun blocks(text: String): List<MdBlock> {
        val out = mutableListOf<MdBlock>()
        val para = StringBuilder()
        fun flush() {
            if (para.isNotBlank()) out += MdBlock.Paragraph(para.toString().trim())
            para.clear()
        }
        for (raw in text.lines()) {
            val line = raw.trim()
            val numbered = NUMBERED.find(line)
            when {
                line.isEmpty() -> flush()
                line.startsWith("#") -> {
                    flush()
                    val level = line.takeWhile { it == '#' }.length
                    out += MdBlock.Heading(line.drop(level).trim(), level.coerceAtMost(3))
                }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ") -> {
                    flush()
                    out += MdBlock.Bullet(line.drop(2).trim(), "•")
                }
                numbered != null -> {
                    flush()
                    out += MdBlock.Bullet(numbered.groupValues[2].trim(), numbered.groupValues[1] + ".")
                }
                else -> {
                    if (para.isNotEmpty()) para.append(' ')
                    para.append(line)
                }
            }
        }
        flush()
        return out
    }

    /** Splits **bold** parts from plain ones. An unmatched ** is kept as text. */
    fun spans(text: String): List<MdSpan> {
        val parts = text.split("**")
        if (parts.size < 3 || parts.size % 2 == 0) return listOf(MdSpan(text.replace("**", ""), false)).filter { it.text.isNotEmpty() }
        return parts.mapIndexedNotNull { i, p -> if (p.isEmpty()) null else MdSpan(p, i % 2 == 1) }
    }
}
