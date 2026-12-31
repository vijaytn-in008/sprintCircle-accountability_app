package com.example

import com.example.ui.help.LocalHelpBotEngine
import com.example.ui.notes.DailyNoteParser
import com.example.ui.notes.NoteBlockKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesAndHelpUnitTest {

    @Test
    fun dailyNoteParser_parsesHeadingsBulletsCheckboxesQuotesAndDividers() {
        val raw = """
            # Morning Plan
            ## Health
            • Drink water
            [ ] Run 5km
            [x] Stretch
            > Stay consistent
            ---
            Plain thought
        """.trimIndent()

        val blocks = DailyNoteParser.parse(raw)
        assertEquals(8, blocks.size)
        assertEquals(NoteBlockKind.H1, blocks[0].kind)
        assertEquals("Morning Plan", blocks[0].text)
        assertEquals(NoteBlockKind.H2, blocks[1].kind)
        assertEquals("Health", blocks[1].text)
        assertEquals(NoteBlockKind.BULLET, blocks[2].kind)
        assertEquals("Drink water", blocks[2].text)
        assertEquals(NoteBlockKind.CHECK_OPEN, blocks[3].kind)
        assertEquals(NoteBlockKind.CHECK_DONE, blocks[4].kind)
        assertEquals(NoteBlockKind.QUOTE, blocks[5].kind)
        assertEquals(NoteBlockKind.DIVIDER, blocks[6].kind)
        assertEquals(NoteBlockKind.BODY, blocks[7].kind)
    }

    @Test
    fun dailyNoteParser_togglesCheckboxAndTruncatesConvertedTitle() {
        val raw = "[ ] Ship update\n[x] Review notes"
        val toggled1 = DailyNoteParser.toggleCheckbox(raw, 0)
        assertTrue(toggled1.startsWith("[x] Ship update"))
        val toggled2 = DailyNoteParser.toggleCheckbox(toggled1, 1)
        assertTrue(toggled2.endsWith("[ ] Review notes"))

        val longLine = "a".repeat(120)
        val parsed = DailyNoteParser.parse(longLine).first()
        assertEquals(80, DailyNoteParser.extractConvertibleTitle(parsed).length)
    }

    @Test
    fun localHelpBot_answersCoreTopicsOffline() {
        assertTrue(LocalHelpBotEngine.reply("how do I get started?").contains("Today tab"))
        assertTrue(LocalHelpBotEngine.reply("find people by handle").contains("@handle"))
        assertTrue(LocalHelpBotEngine.reply("convert daily note to goal").contains("Weekly Goal"))
        assertTrue(LocalHelpBotEngine.reply("is my data encrypted").contains("AES-256-GCM"))
        assertTrue(LocalHelpBotEngine.reply("offline backup").contains("recovery passphrase"))
        assertTrue(LocalHelpBotEngine.reply("github update apk").contains("full-screen update"))
        assertTrue(LocalHelpBotEngine.reply("random unknown xyz").contains("no internet or API keys"))
    }
}
