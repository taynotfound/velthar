package app.velthar.game

import app.velthar.data.ChatMessage
import org.junit.Assert.*
import org.junit.Test

class RhythmTest {
    private fun talk(vararg t: String) = t.map { ChatMessage("assistant", it) }
    private val same = "*hebt eine Braue und legt die Feder weg* " + "Wort ".repeat(70) + "*tippt mit der Feder auf den Tisch*"
    @Test fun theSwapIsSaidAgain() { val d = Dates.PLAYS.first { it.id == "mirror" }; val h = listOf(ChatMessage("user", d.ask, quote = d.title), ChatMessage("assistant", "Na gut."), ChatMessage("user", "Was machst du heute, Tay?"))
        assertTrue("ALS Liadan" in Dates.staged(h, Dates.note(h, "Liadan"), "Liadan").last().text); val o = Dates.PLAYS.first { it.id == "wall" }; val w = listOf(ChatMessage("user", o.ask, quote = o.title)); assertEquals(w, Dates.staged(w, Dates.note(w, "Liadan"), "Liadan")) }
    @Test fun gesturesKeepTheirForm() { fun u(t: String) = ChatMessage("user", t)
        val h = listOf(u("*Ich setze mich.* Guten Abend."))
        val t = Rhythm.staged(h, null, "Liadan").last().text; assertTrue(t, t.startsWith(h[0].text) && "dritten Person" in t && "Was Liadan tut" in t)
        for ((l, n) in listOf(listOf(u("Hallo!")) to null, listOf(u("🔴 STOPP")) to null, h to "zwei Sätze in der Ich-Form", h + ChatMessage("assistant", "*nickt*") to null)) assertEquals(l, Rhythm.staged(l, n, "Liadan")) }
    @Test fun aShortWordGetsAShortAnswer() { assertTrue("25 Wörter" in Rhythm.note(talk(same, same), "ok")); assertTrue("120 Wörter" in Rhythm.note(talk(same, same), "Und dann?")); assertTrue("45 Wörter" in Rhythm.note(talk(same, same), "Ich fahr am Samstag zu meiner Schwester.")) }
    @Test fun theShapeChanges() { assertTrue("Fang mit gesprochenen" in Rhythm.note(talk(same, same), "ok")); assertTrue("ohne Handlung" in Rhythm.note(talk(same, same, same), "ok")); assertFalse("Fang mit" in Rhythm.note(talk(same, "Na gut."), "ok")) }
    @Test fun whatIsWornOutRests() { val w = Rhythm.worn(listOf(same, same, same)); assertTrue("$w", "Feder" in w); assertTrue("$w", "Braue" in w); assertTrue("$w", w.none { it.startsWith("und ") })
        assertFalse("unless you ask for it", "Feder" in Rhythm.worn(listOf(same, same, same), but = "Leih mir deine Feder!")); assertEquals(emptyList<String>(), Rhythm.worn(listOf("Na gut.", "*nickt* Ja."))) }
    @Test fun aTalkThatJustBeganIsLeftAlone() = assertEquals("", Rhythm.note(talk(same), "ok"))
    @Test fun aRoundHasItsOwn() { val h = List(6) { ChatMessage("assistant", "*zupft an der Laute* Oh ja!", speaker = if (it % 2 == 0) "Liadan" else "Brandt") }; val n = Rhythm.round(h + ChatMessage("user", "Na?")); assertTrue(n, "Liadan: Laute" in n); assertTrue("KEINE Handlungen" in n); assertFalse("Verbraucht" in Rhythm.round(emptyList())); assertTrue("EINE Figur" in Rhythm.round(emptyList())) }

    @Test fun aRefrainIsNoticed() { val r = Rhythm.refrain(listOf("*lacht* Nicht so stürmisch, Aren! Ich bin keine Laute.", "Schöner Abend, Aren.", "Ich bin keine Bardin für Decken, Aren. Bleib."))
        assertTrue(r.toString(), "»ich bin keine …«" in r && "»Aren« als Anrede" in r); assertTrue("»bleib«" in Rhythm.refrain(List(4) { "Bleib. Satz ${"abcd"[it]} hier." }))
        assertEquals(emptyList<String>(), Rhythm.refrain(listOf("Der Mond steht hoch.", "Ich habe Hunger, du auch?", "Morgen regnet es."))); assertEquals("", Rhythm.unsaid(listOf("Hm."))) }
    @Test fun theSameAnswerTwiceIsNoticed() { val old = "*zieht dich näher, bis unsere Schultern sich berühren* Aber du bist hier. Und du bleibst, wenn ich dich bitte. Das ist keine Wette."
        assertTrue(Rhythm.copied("*lehnt den Kopf an* Aber du bist hier! Und du bleibst, wenn ich dich bitte. Das ist keine Wette.", listOf(old, "Hm.")) >= Rhythm.TOO_MUCH)
        assertTrue(Rhythm.copied("Heute hat mich ein Händler um drei Münzen betrogen, und ich habe es erst am Tor gemerkt. Das ist keine Wette.", listOf(old)) < Rhythm.TOO_MUCH); assertTrue("a short yes may come twice", Rhythm.copied("Ja, mach das ruhig.", listOf("Ja, mach das ruhig.")) == 0.0) }
}
