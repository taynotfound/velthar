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
    @Test fun friendsReadItToo() { val raw = "Es knistert.\n<doc kind=\"Brief\" title=\"An David\" by=\"M.\">Komm »nicht« zum Turm.\nBitte.</doc>\nWas tut ihr?"; val sent = Finds.share(raw); assertFalse("<" in sent); val (page, p) = Finds.read(sent); assertEquals(Written("Brief", "An David", "Komm »nicht« zum Turm.\nBitte.", "M.", 1), p); assertEquals("Es knistert.\n\nWas tut ihr?", page)
        for (k in Finds.Kind.entries) Written(k.key, "", "Hallo.").let { assertEquals(it, Finds.read("Da.\n\n" + Finds.plain(it)).second) }; assertEquals("Nur Text. »Ja.«" to null, Finds.read("Nur Text. »Ja.«")); assertEquals("Nur Text.", Finds.share(" Nur Text. ")) }
    @Test fun someoneWritesToYou() { for (x in listOf("Schreib mir einen Brief!", "Kannst du mir das Rezept aufschreiben?", "*lächelt* Schreibst du mir ein Gedicht?", "Write me a letter.", "Hinterlass mir einen Zettel")) assertTrue(x, Finds.wants(x)); for (x in listOf("Ich schreibe dir einen Brief.", "I write a letter.", "Der Brief war schön.", "Hallo!")) assertFalse(x, Finds.wants(x))
        val c = Character(id = "y", name = "Ysolde", affection = 40); fun talk(n: Int) = List(n) { ChatMessage("assistant", "Hm.") }
        assertEquals("", Finds.chatNote(c, "Hallo!", talk(3))); assertTrue("Sonst lass es" in Finds.chatNote(c, "Hallo!", talk(14))); assertEquals("", Finds.chatNote(c.copy(affection = 5), "Hallo!", talk(14))); assertTrue("wirklich" in Finds.chatNote(c, "Schreib mir einen Brief!", talk(1))) }
    @Test fun itLiesWhereItWasRead() { val p = OutputParser.parse("Regen.\n\nDavid liest vor:\n\n<doc kind=\"Notiz\" title=\"\" by=\"\">Lauft.</doc>\n\nDann ist es still.\nOPTION: Ich laufe.\nOPTION: Ich bleibe."); assertEquals(2, p.paper!!.at); assertEquals("Regen.\n\nDavid liest vor:" to "Dann ist es still.", Finds.split(p.text, p.paper)); assertEquals(0, OutputParser.parse(letter).paper!!.at)
        val m = ChatMessage("assistant", p.text, paper = p.paper); assertTrue(Regex("vor:\\s+Lauft\\.\\s+Dann").containsMatchIn(Finds.aloud(m))); assertEquals(p.paper, Finds.take(m.told().text).second); assertEquals(listOf("Told", "Found", "Told"), StoryBook.parts(Story(messages = listOf(m))).map { it.javaClass.simpleName }) }
    @Test fun signedOnce() { fun t(end: String) = Finds.take("<doc kind=\"Brief\" title=\"x\" by=\"Ysolde\">Komm wieder.\n\n$end</doc>").second!!.text
        assertEquals("Komm wieder.", t("Y.")); assertEquals("Komm wieder.", t("— Ysolde")); assertEquals("Komm wieder.\n\nBald.", t("Bald.")) }
    @Test fun yourLetterIsRead() { val m = ChatMessage("user", "*Ich gebe dir einen Brief.*", paper = Written("Brief", "An Ysolde", "Danke für den Schal.", "Tay")); assertTrue("Danke für den Schal." in m.told().text); assertTrue("BRIEF" in Finds.letterNote(m)); assertEquals("", Finds.letterNote(ChatMessage("user", "Hallo."))); assertEquals("", Finds.letterNote(m.copy(role = "assistant"))) }
    @Test fun whatItIsWrittenOn() { for ((s, k) in listOf("Steckbrief" to Finds.Kind.WANTED, "Brief" to Finds.Kind.LETTER, "Tagebuch" to Finds.Kind.BOOK, "Grabstein" to Finds.Kind.STONE, "letter" to Finds.Kind.LETTER, "Terminal" to Finds.Kind.SCREEN, "Zettel" to Finds.Kind.NOTE, "Zeitung" to Finds.Kind.NOTICE, "Schuldschein" to Finds.Kind.CONTRACT, "" to Finds.Kind.NOTE)) assertEquals(s, k, Finds.kindOf(s))
        for (k in Finds.Kind.entries) { assertEquals(k, Finds.kindOf(k.key)); assertTrue(k.key in Finds.RULE) } }
    @Test fun theNarratorRemembersTheWording() { val p = OutputParser.parse(letter).paper!!; val m = ChatMessage("assistant", "Es knistert.", paper = p); assertEquals(p, Finds.take(m.told().text).second); assertNull(m.told().paper); assertTrue("An den Lotsen" in Finds.aloud(m)); assertEquals("Hm.", Finds.aloud(ChatMessage("assistant", "Hm."))) }
    @Test fun nowAndThenThereIsSomethingToRead() { fun s(n: Int, at: Int = -1) = Story(title = "x", messages = (0 until n).flatMap { listOf(ChatMessage("user", "Weiter."), ChatMessage("assistant", "Es regnet.", paper = if (it == at) Written("Brief", "", "Hallo.") else null)) })
        assertEquals("", Finds.nudge(s(3))); assertTrue("FUNDSTÜCK" in Finds.nudge(s(4))); assertEquals("only now and then", "", Finds.nudge(s(5))); assertEquals("", Finds.nudge(s(6, 4))); assertEquals("", Finds.nudge(s(4).copy(learn = "Italienisch"))); assertEquals(listOf(9), Finds.of(s(6, 4)).map { it.first })
        assertTrue(StoryBook.parts(s(6, 4)).any { it is StoryBook.Found }) }
}
