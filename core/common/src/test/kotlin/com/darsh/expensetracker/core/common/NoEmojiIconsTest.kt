package com.darsh.expensetracker.core.common

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Decision D-11: no emoji anywhere in the app's code or resources. Icons come from Material Symbols. */
class NoEmojiIconsTest {
    private fun isEmoji(cp: Int) = cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x1F000..0x1F2FF

    @Test
    fun noEmojiInAppSources() {
        val root = File("../..").canonicalFile
        val offenders = listOf("app", "core", "feature")
            .map { File(root, it) }
            .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml") && "/build/" !in it.path }.toList() }
            .filter { file -> file.readText().codePoints().anyMatch(::isEmoji) }
        assertTrue("Emoji found in: $offenders", offenders.isEmpty())
    }
}
