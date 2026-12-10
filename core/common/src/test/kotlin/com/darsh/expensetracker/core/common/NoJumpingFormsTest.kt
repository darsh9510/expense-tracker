package com.darsh.expensetracker.core.common

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Issue 87: the Add entry screen jumped up and down on every digit typed in the amount. The whole scrolling screen
 * was padded by the keyboard's height (`imePadding()` before `verticalScroll`), and Samsung's keyboard changes height
 * a little as you type. Scrolling forms put `KeyboardSpace()` at the bottom of their content instead.
 */
class NoJumpingFormsTest {
    private val pattern = Regex("""imePadding\(\)[^\n]*verticalScroll\(""")

    @Test
    fun noScrollingScreenIsPaddedByTheKeyboard() {
        val root = File("../..").canonicalFile
        val offenders = listOf("app", "core", "feature")
            .map { File(root, it) }
            .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" && "/build/" !in it.path && "/test/" !in it.path }.toList() }
            .filter { pattern.containsMatchIn(it.readText()) }
            .map { it.relativeTo(root).path }
        assertTrue("Scrolling screens padded by the keyboard (use KeyboardSpace() instead): $offenders", offenders.isEmpty())
    }
}
