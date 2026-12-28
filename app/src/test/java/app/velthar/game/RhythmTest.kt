package app.velthar.game

import app.velthar.data.ChatMessage
import org.junit.Assert.*
import org.junit.Test

class RhythmTest {
    private fun talk(vararg t: String) = t.map { ChatMessage("assistant", it) }
    private val same = "*hebt eine Braue und legt die Feder weg* " + "Wort ".repeat(70) + "*tippt mit der Feder auf den Tisch*"
    @Test fun aShortWordGetsAShortAnswer() { assertTrue("25 Wörter" in Rhythm.note(talk(same, same), "ok")); assertTrue("120 Wörter" in Rhythm.note(talk(same, same), "Und dann?")); assertTrue("45 Wörter" in Rhythm.note(talk(same, same), "Ich fahr am Samstag zu meiner Schwester.")) }
    @Test fun theShapeChanges() { assertTrue("Fang mit gesprochenen" in Rhythm.note(talk(same, same), "ok")); assertTrue("ohne Handlung" in Rhythm.note(talk(same, same, same), "ok")); assertFalse("Fang mit" in Rhythm.note(talk(same, "Na gut."), "ok")) }
    @Test fun whatIsWornOutRests() { val w = Rhythm.worn(listOf(same, same, same)); assertTrue("$w", "Feder" in w); assertTrue("$w", "Braue" in w); assertTrue("$w", w.none { it.startsWith("und ") })
        assertFalse("unless you ask for it", "Feder" in Rhythm.worn(listOf(same, same, same), but = "Leih mir deine Feder!")); assertEquals(emptyList<String>(), Rhythm.worn(listOf("Na gut.", "*nickt* Ja."))) }
    @Test fun aTalkThatJustBeganIsLeftAlone() = assertEquals("", Rhythm.note(talk(same), "ok"))
    @Test fun aRoundHasItsOwn() { val h = List(6) { ChatMessage("assistant", "*zupft an der Laute* Oh ja!", speaker = if (it % 2 == 0) "Juna" else "Brann") }; val n = Rhythm.round(h + ChatMessage("user", "Na?")); assertTrue(n, "Juna: Laute" in n); assertTrue("KEINE Handlungen" in n); assertFalse("Verbraucht" in Rhythm.round(emptyList())); assertTrue("EINE Figur" in Rhythm.round(emptyList())) }
}
