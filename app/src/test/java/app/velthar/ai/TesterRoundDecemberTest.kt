package app.velthar.ai

import app.velthar.game.Skills
import org.junit.Assert.*
import org.junit.Test

/** Bugs from the tester round on 15.–17.12.2026. */
class TesterRoundDecemberTest {
    @Test fun aBillingNoticeIsNotStoryText() {
        assertTrue(isProviderNotice("This request needs about \$0.0011 available. That is more than your balance. [Complete a Quest](<https://enter.pollinations.ai/quests?ref=agent_low_balance_quests>) or [top up](<https://enter.pollinations.ai/top-up>).\n\nIf this isn’t your Pollinations account, contact whoever runs the app or service you’re using."))
        assertFalse(isProviderNotice("*Dagny wiegt das Brot in der Hand.* Dein Guthaben bei mir ist aufgebraucht, Elaisa."))
    }

    @Test fun aProxyErrorPageIsCutToItsTitle() {
        assertEquals("504 Gateway Time-out", errorText("<html>\n<head><title>504 Gateway Time-out</title></head>\n<body>\n<center><h1>504 Gateway Time-out</h1></center>\n<hr><center>openresty</center>\n</body>\n</html>"))
        assertEquals("Provider returned error", errorText("{\"error\":{\"message\":\"Provider returned error\"}}"))
    }

    @Test fun lessonAnswersAreGradedLeniently() {
        assertTrue(Skills.answerMatches("Wärme, Wasser, Sonnenlicht, Nährstoffe, CO²", listOf("Wasser und Licht")))
        assertTrue(Skills.answerMatches("Wurzelwerk", listOf("Wurzel")))
        assertTrue(Skills.answerMatches("Gelbe Korbblüten", listOf("gelb")))
        assertTrue(Skills.answerMatches("Kamillenblüten", listOf("Kamille")))
        assertTrue(Skills.answerMatches("Laub", listOf("Blätter", "Laub")))
        assertFalse(Skills.answerMatches("Laub", listOf("Blätter")))
        assertFalse(Skills.answerMatches("", listOf("grün")))
        assertFalse(Skills.answerMatches("blau", listOf("grün")))
    }

    @Test fun aLessonCutOffMidReplyKeepsItsCompleteQuestions() {
        val raw = "[{\"q\":\"Farbe der Blätter?\",\"a\":\"grün\",\"alt\":[]},{\"q\":\"Was fällt im Herbst?\",\"a\":\"Blätter\",\"alt\":[\"Laub\"]},{\"q\":\"Teil unter der Erde?\",\"a\":\"Wurzel\"},{\"q\":\"Blüte des Löw"
        val items = Skills.parseQuiz(raw)
        assertEquals(3, items.size)
        assertEquals(listOf("Laub"), items[1].third)
        assertTrue(Skills.parseQuiz("[").isEmpty())
    }

    // ---- Ambereye Test-Protokoll #11–#13 (18.12.2026)

    @Test fun aBillingNoticeIsCaughtHoweverLongTheReplyAroundIt() {
        val notice = "This request needs about \$0.0016 available. That is more than your balance. [top up](https://enter.pollinations.ai/top-up?ref=agent_low_balance_topup)."
        assertTrue(isProviderNotice("<think>" + "x".repeat(3000) + "</think>" + notice))
    }

    @Test fun theKeylessCloudUsesAModelNameThatStillExists() {
        assertEquals("openai-fast", ProviderDefs.FREE.defaultModel)
    }

    @Test fun onlyQuotedSpeechWasSaidAloud() {
        val note = Prompts.speechNote("Ich frage mich, ob sie mir die Sache mit der Säge noch übel nimmt. »Schöner Abend, oder?«", "Dagny")
        assertTrue("NUR das hat er laut gesagt" in note)
        assertEquals("", Prompts.speechNote("Schöner Abend, oder?", "Dagny"))                       // plain message: spoken as always
        assertEquals("", Prompts.speechNote("*setzt sich* »Schöner Abend, oder?«", "Dagny"))        // action + speech: nothing hidden
    }

    @Test fun aBuildingIsNewsForAWeek() {
        val day = 86_400_000L; val now = 100 * day
        val built = listOf(app.velthar.data.Built("m", "well", now - 2 * day), app.velthar.data.Built("m", "bath", now - 9 * day), app.velthar.data.Built("m", "well"))
        val note = app.velthar.game.Build.freshNote(built, "m", now)
        assertTrue("Brunnenplatz (vor 2 Tagen)" in note || "Well square (vor 2 Tagen)" in note)
        assertFalse("Badehaus" in note || "Bathhouse" in note)
        assertEquals("", app.velthar.game.Build.freshNote(built, "other", now))
    }

    // ---- Pip's treehouse (19.12.2026)

    @Test fun pipsTreehouseStandsOnEveryMapAndTakesNoOtherLot() {
        for (m in app.velthar.game.Life.MAPS) {
            val l = app.velthar.game.Build.layout(m)
            assertNotNull("${m.id} has no treehouse", l.pip)
            assertFalse(l.pip in l.buildings)
            assertFalse(l.pip in app.velthar.game.Build.houses(m, 0, 60))
        }
    }

    @Test fun pipAnswersFromHerSheetAndStaysOutOfRoleplay() {
        val sys = Prompts.pipHelp("Tay")
        assertTrue("Kein Rollenspiel" in sys && "Erfinde keine Knöpfe" in sys)
        assertTrue("Bauplatz" in sys && "Stadttor" in sys && "Antwort holen" in sys)
    }
}
