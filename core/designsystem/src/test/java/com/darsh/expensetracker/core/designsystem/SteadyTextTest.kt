package com.darsh.expensetracker.core.designsystem

import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

/** Issue 87: the amount box must never go back to older text while you type, or the keyboard restarts and jumps. */
class SteadyTextTest {
    private val form = mutableListOf<String>()
    private fun SteadyText.key(text: String) = type(TextFieldValue(text)) { form += it }

    @Test
    fun lateCopiesOfTypedTextAreIgnored() {
        val box = SteadyText("")
        box.key("1")
        box.key("12")
        box.sync("1") // the screen's copy of "1" arrives after "12" was typed
        assertEquals("12", box.field.text)
        box.sync("12")
        assertEquals("12", box.field.text)
        assertEquals(listOf("1", "12"), form)
    }

    @Test
    fun valueFromOutsideReplacesTheText() {
        val box = SteadyText("")
        box.key("5")
        box.sync("250") // a template filled the form
        assertEquals("250", box.field.text)
    }

    @Test
    fun theScreenCleaningUpTypedTextWins() {
        val box = SteadyText("1")
        box.key("123") // payday keeps 2 digits only
        box.sync("12")
        assertEquals("12", box.field.text)
    }

    @Test
    fun movingTheCursorDoesNotSendAChange() {
        val box = SteadyText("250")
        box.key("250")
        assertEquals(emptyList<String>(), form)
    }
}
