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
}
