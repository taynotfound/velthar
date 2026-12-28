package app.velthar.game

import app.velthar.ai.OutputParser
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class FindsTest {
    private val letter = "Unter dem Kissen knistert es.\n<doc kind=\"Brief\" title=\"An den Lotsen\" by=\"M.\">Komm nicht zum Turm.\nNicht *vor* Mitternacht.</doc>\nOPTION: Ich gehe hin.\nOPTION: Ich warte.\nOPTION: Ich frage Pim.\n<state>{\"beat\":\"Ein Brief\"}</state>"
    @Test fun theWordingLiesOnThePage() { val p = OutputParser.parse(letter); assertEquals("Unter dem Kissen knistert es.", p.text); assertEquals(3, p.options.size); assertEquals("Ein Brief", p.state!!.beat); assertEquals(Written("Brief", "An den Lotsen", "Komm nicht zum Turm.\nNicht vor Mitternacht.", "M."), p.paper)
        assertNull(OutputParser.parse("Nichts zu lesen.\nOPTION: Weiter.").paper) }
    @Test fun theHeadingIsNotSaidTwice() { assertEquals("Oda, Wirtin.", Finds.take("<doc kind=\"Steckbrief\" title=\"Gesucht\">GESUCHT: Oda, Wirtin.</doc>").second!!.text); assertEquals("Oda ist fort.", Finds.take("<doc kind=\"Notiz\" title=\"Oda\">Oda ist fort.</doc>").second!!.text) }
    @Test fun aBrokenOneHurtsNobody() { val p = OutputParser.parse("Du findest etwas.\n<doc kind=\"Notiz\" title=\"x\">Drei Fässer\nOPTION: Ich zähle.\nOPTION: Ich gehe.\nOPTION: Ich rufe."); assertNull(p.paper); assertEquals(3, p.options.size); assertFalse("<doc" in p.text || "Drei Fässer" in p.text)
        assertNull(OutputParser.parse("A.<doc kind=\"Brief\"> </doc>").paper); val long = Finds.take("<doc kind='Brief' title='Lang'>" + "Wort ".repeat(400) + "</doc>").second!!; assertTrue(long.text.length < 910 && long.text.endsWith("…")) }
    @Test fun whatItIsWrittenOn() { for ((s, k) in listOf("Steckbrief" to Finds.Kind.WANTED, "Brief" to Finds.Kind.LETTER, "Tagebuch" to Finds.Kind.BOOK, "Grabstein" to Finds.Kind.STONE, "letter" to Finds.Kind.LETTER, "Terminal" to Finds.Kind.SCREEN, "Zettel" to Finds.Kind.NOTE, "Zeitung" to Finds.Kind.NOTICE, "Schuldschein" to Finds.Kind.CONTRACT, "" to Finds.Kind.NOTE)) assertEquals(s, k, Finds.kindOf(s))
        for (k in Finds.Kind.entries) { assertEquals(k, Finds.kindOf(k.key)); assertTrue(k.key in Finds.RULE) } }
    @Test fun theNarratorRemembersTheWording() { val p = OutputParser.parse(letter).paper!!; val m = ChatMessage("assistant", "Es knistert.", paper = p); assertEquals(p, Finds.take(m.told().text).second); assertNull(m.told().paper); assertTrue("An den Lotsen" in Finds.aloud(m)); assertEquals("Hm.", Finds.aloud(ChatMessage("assistant", "Hm."))) }
    @Test fun nowAndThenThereIsSomethingToRead() { fun s(n: Int, at: Int = -1) = Story(title = "x", messages = (0 until n).flatMap { listOf(ChatMessage("user", "Weiter."), ChatMessage("assistant", "Es regnet.", paper = if (it == at) Written("Brief", "", "Hallo.") else null)) })
        assertEquals("", Finds.nudge(s(3))); assertTrue("FUNDSTÜCK" in Finds.nudge(s(4))); assertEquals("only now and then", "", Finds.nudge(s(5))); assertEquals("", Finds.nudge(s(6, 4))); assertEquals("", Finds.nudge(s(4).copy(learn = "Italienisch"))); assertEquals(listOf(9), Finds.of(s(6, 4)).map { it.first })
        assertTrue(StoryBook.parts(s(6, 4)).any { it is StoryBook.Found }) }
}
