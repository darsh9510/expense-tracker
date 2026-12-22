package com.darsh.expensetracker.core.common

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Spec 17.4: the app's words say what happened and never scold. This looks through the text in the app's code for
 * words we don't use, and for exclamation marks. The AI's own replies aren't checked here; its instructions carry the
 * same rule.
 */
class KindWordsTest {
    private val banned = listOf("overspent", "overspending", "exceeded", "warning", "careful", "uh oh", "oops")
    private val literal = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")

    @Test
    fun noScoldingWordsInAppText() {
        val root = File("../..").canonicalFile
        val problems = listOf("app", "core", "feature")
            .map { File(root, it) }
            .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" && "/build/" !in it.path && "/src/main/" in it.path }.toList() }
            .flatMap { file ->
                file.readLines().withIndex().flatMap { (i, line) ->
                    val code = line.trim()
                    if (code.startsWith("//") || code.startsWith("*") || code.startsWith("/*")) return@flatMap emptyList()
                    literal.findAll(line).map { it.groupValues[1] }
                        // Only words people read: at least two letters in a row.
                        .filter { Regex("[A-Za-z]{2}").containsMatchIn(it) }
                        .filter { text -> banned.any { text.contains(it, ignoreCase = true) } || Regex("[A-Za-z)\\d]!(\\s|$)").containsMatchIn(text) }
                        .map { "${file.relativeTo(root)}:${i + 1}: \"$it\"" }
                        .toList()
                }
            }
        assertTrue("Words that scold, or exclamation marks:\n" + problems.joinToString("\n"), problems.isEmpty())
    }
}
