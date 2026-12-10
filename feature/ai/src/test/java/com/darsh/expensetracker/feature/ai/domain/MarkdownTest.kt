package com.darsh.expensetracker.feature.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 8.4: the AI's text is drawn with simple formatting. */
class MarkdownTest {
    @Test fun headingsListsAndParagraphs() {
        val blocks = Markdown.blocks(
            """
            ## The month in short
            You spent **₹45,230**,
            up 12%.

            - Food delivery: ₹6,200
            * Travel: ₹4,000
            1. Cook twice more a week
            2) Use the metro
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                MdBlock.Heading("The month in short", 2),
                MdBlock.Paragraph("You spent **₹45,230**, up 12%."),
                MdBlock.Bullet("Food delivery: ₹6,200", "•"),
                MdBlock.Bullet("Travel: ₹4,000", "•"),
                MdBlock.Bullet("Cook twice more a week", "1."),
                MdBlock.Bullet("Use the metro", "2."),
            ),
            blocks,
        )
    }

    @Test fun boldParts() {
        assertEquals(listOf(MdSpan("You spent ", false), MdSpan("₹45,230", true), MdSpan(" in all", false)), Markdown.spans("You spent **₹45,230** in all"))
        assertEquals(listOf(MdSpan("an odd * star", false)), Markdown.spans("an odd * star"))
        assertEquals(listOf(MdSpan("unmatched bold", false)), Markdown.spans("unmatched **bold"))
    }
}
