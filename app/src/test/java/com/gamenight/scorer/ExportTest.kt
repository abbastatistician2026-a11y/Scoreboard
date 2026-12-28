package com.gamenight.scorer

import com.gamenight.scorer.logic.Export
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportTest {
    @Test
    fun fileNamesKeepEveryLanguage() {
        assertEquals("Game_Night", Export.safeName("Game Night"))
        assertEquals("விளையாட்டு_இரவு", Export.safeName("விளையாட்டு இரவு"))
        assertEquals("a_b", Export.safeName("a/b"))
        assertEquals("event", Export.safeName(" / "))
    }

    @Test
    fun csvFileStartsWithUtf8Mark() {
        assertEquals("\uFEFFTeam,அணி", Export.csvFileText("Team,அணி"))
    }
}
