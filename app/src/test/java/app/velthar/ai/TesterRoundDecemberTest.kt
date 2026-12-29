package app.velthar.ai

import app.velthar.data.Character
import app.velthar.data.ChatMessage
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

    @Test fun pipKnowsEveryBuildingAndWhatStandsAlready() {   // "Einen Aussichtsturm kenne ich nicht" (26.12.2026)
        val sys = Prompts.pipHelp("Tay", listOf(app.velthar.data.Built("velthar", "lookout", 1L)))
        app.velthar.game.Build.CATALOGUE.forEach { assertTrue(it.id, it.name in sys && it.why in sys && "${it.cost} Münzen" in sys) }
        assertTrue(sys, "SCHON GEBAUT hat der Spieler: ${app.velthar.game.Build.blueprint("lookout")!!.name}." in sys)
        assertTrue("noch nichts" in Prompts.pipHelp(null))
    }

    // ---- three Liadans (26.12.2026)

    private val juna = Character(id = "j", name = "Liadan Weber"); private val brann = Character(id = "b", name = "Brandt Eisen"); private val vex = Character(id = "v", name = "Berenike")
    private val people = listOf(juna, brann, vex)
    private val hour = 3_600_000L
    private val talk = app.velthar.data.Talk("j", "b", "Taverne", 10 * hour, "Der kaputte Krug", listOf(
        app.velthar.data.TalkLine("j", "*lacht* Du hast den Krug fallen lassen!"), app.velthar.data.TalkLine("b", "Der Krug war vorher schon kaputt."), app.velthar.data.TalkLine("j", "Natürlich, Brandt.")))
    private fun note(c: Character, vararg said: String, talks: List<app.velthar.data.Talk> = listOf(talk)) =
        Overheard.note(c, said.map { ChatMessage("user", it) }, talks, people, "Tay", 13 * hour)
    private val paste = "Mitgehört · Liadan & Brandt\nLiadan: lacht Du hast den Krug fallen lassen!\nBrandt: Der Krug war vorher schon kaputt."

    @Test fun aPastedTalkIsRememberedAndNobodyIsTakenForJuna() {
        val n = note(juna, paste)
        assertTrue(n, "zwischen DIR und Brandt (vor 3 Stunden, Taverne" in n && "DU (Liadan): »*lacht* Du hast" in n && "Brandt: »Der Krug war" in n)
        assertTrue(n, "Spieler heißt Tay und ist KEINER der Sprecher" in n && "EINE Person namens Liadan" in n)
        assertTrue(note(juna, paste, "Und was meintest du damit?").contains("BELAUSCHT"))   // still the subject one turn later
        assertTrue(note(vex, paste).contains("NICHT dabei"))
    }

    @Test fun aTalkNoLongerStoredIsReadFromItsLabels() {
        val n = note(juna, paste, talks = emptyList())
        assertTrue(n, "DIR (Liadan) und Brandt" in n && "hast DU gesagt" in n)
        assertEquals("", note(juna, "Einkaufen: Brot\nLiadan: das bist du", talks = emptyList()))
    }

    @Test fun mentioningTheOtherOneBringsTheTalkBackAndSmallTalkDoesNot() {
        assertTrue(note(juna, "Was hast du mit Brandt besprochen?").contains("ERINNERST"))
        assertEquals("", note(juna, "Wie war dein Tag?"))
        assertEquals("", note(vex, "Wie geht es Brandt?"))
    }

    @Test fun onlyThePastedMessageIsFramed() {
        val names = people.map { it.name }
        assertTrue(Overheard.frame(ChatMessage("user", paste), listOf(talk), names).text.startsWith("[Der Spieler zeigt"))
        for (m in listOf(ChatMessage("user", "Hallo Liadan"), ChatMessage("assistant", paste))) assertEquals(m, Overheard.frame(m, listOf(talk), names))
    }
}
